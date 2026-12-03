# Despliegue en Azure

Este documento planifica el despliegue del backend en Azure for Students y deja
el frontend en Vercel. Es un plan de trabajo y una guía operativa: no cambia
código de la aplicación, `vercel.json` ni la configuración actual.

## Decisión en una frase

El frontend sigue en Vercel; el backend pasa de la Raspberry Pi a una máquina
virtual Linux **B1s** con Docker y a **Azure Database for PostgreSQL Flexible
Server** (Burstable **B1MS**, PostgreSQL 16 o superior), ambos cubiertos por
Azure for Students.

| Componente | Antes | Después | Motivo |
| --- | --- | --- | --- |
| Frontend | Vercel Hobby | Vercel Hobby | Dominio comodín, certificados, CSP y rewrite `/api` ya funcionan (`Desarrollo/frontend/vercel.json`, `Desarrollo/docs/despliegue-dns.md`). |
| API | Raspberry Pi + Tailscale | VM Azure B1s, Docker, Caddy | Siempre encendida, sin depender de la red doméstica. |
| Base de datos | PostgreSQL local en la Pi | Azure PostgreSQL Flexible Server B1MS, PG 16+ | Permite los dos roles con y sin `BYPASSRLS` que exige la RLS. |

## Por qué Azure for Students y no otra opción

Azure for Students da 100 USD de crédito por 12 meses, sin tarjeta, y 12 meses
de servicios gratuitos que incluyen **750 horas de VM B1s** y **750 horas de
PostgreSQL Flexible Server B1MS con 32 GB de almacenamiento y 32 GB de copia de
seguridad** ([azure.microsoft.com/free/students](https://azure.microsoft.com/en-us/free/students/)).
El uso para desarrollar, probar y demostrar una aplicación de curso encaja con
las condiciones del programa.

El requisito que descarta varias alternativas es la RLS de la aplicación. El
backend abre tres conexiones: el rol dueño corre Flyway, `agendapro_app` no
puede saltarse la RLS y `agendapro_platform` sí
(`Desarrollo/backend/README.md`, `Desarrollo/backend/scripts/db/create-roles.sql`).
En PostgreSQL 16 o superior se pueden crear roles con `BYPASSRLS`; en 15 o
anterior no
([seguridad y control de acceso de Azure PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/security/security-access-control)).

| Alternativa | Qué ofrece | Por qué no alcanza |
| --- | --- | --- |
| Heroku Student Pack | 13 USD/mes durante 24 meses ([heroku.com/github-students](https://www.heroku.com/github-students/)) | Postgres Essential solo tiene la credencial `owner`: no se pueden crear credenciales ni roles adicionales ([credenciales de Heroku Postgres](https://devcenter.heroku.com/articles/heroku-postgresql-credentials), [planes](https://devcenter.heroku.com/articles/heroku-postgres-plans)). Sin los dos roles no se puede montar la RLS. |
| Render gratuito | Servicio web y Postgres gratuitos | El servicio web gratis se duerme a los 15 minutos sin tráfico y tarda cerca de un minuto en despertar ([render.com/docs/free](https://render.com/docs/free), [FAQ](https://render.com/docs/faq)). El recordatorio de las 18:00 (RF05) no se ejecutaría mientras duerme. |
| DigitalOcean Student Pack | Crédito de 200 USD | El crédito dejó de ofrecerse: la salida de DigitalOcean del Student Developer Pack figura en el changelog oficial de GitHub Education ([SDP-changelog.md](https://github.com/github-education-resources/Student-Developer-Pack-Current-Partners-FAQ/blob/main/SDP-changelog.md)). Confirmar el estado en [education.github.com/pack](https://education.github.com/pack). |
| Neon / Postgres gestionado | Postgres serverless | No se evaluó a fondo en este documento; la decisión registrada es Azure. Si se reconsidera, repetir la verificación de `BYPASSRLS`. |

Vercel Hobby sirve para el curso, pero sus términos limitan el uso a fines
personales o no comerciales; una clínica que paga por el SaaS necesitaría Vercel
Pro ([términos de Vercel](https://vercel.com/legal/terms), [plan Hobby](https://vercel.com/docs/plans/hobby),
[precios](https://vercel.com/pricing)).

## Arquitectura

```mermaid
flowchart LR
  U[Paciente y personal] -->|HTTPS| V[Vercel<br/>agendapro.co + *.agendapro.co]
  V -->|rewrite /api/*| C[Caddy en la VM<br/>api.agendapro.co con TLS]
  C -->|127.0.0.1:8080| A[API Spring Boot<br/>Docker, VM B1s]
  A -->|5432 sslmode=verify-full| P[(Azure Database for PostgreSQL<br/>Flexible Server 16, B1MS)]
  M[Meta WhatsApp Cloud API] -->|webhook HTTPS| V
  A -->|recordatorios 18:00 y 08:00| M
```

El navegador siempre habla con el mismo origen (`agendapro.co` o
`{slug}.agendapro.co`); Vercel reescribe `/api` al host del proxy y la clínica
viaja en `X-Clinic-Slug`. Por eso no hace falta CORS por clínica mientras se use
el rewrite (`Desarrollo/docs/despliegue-dns.md`, sección 4).

## Costos y cobertura

| Recurso | Consumo del plan | Cubierto por Azure for Students | Fuera de la cobertura |
| --- | --- | --- | --- |
| VM Linux B1s | 1 vCPU, 1 GiB de RAM, 4 GiB de disco temporal ([tamaños Bv1](https://learn.microsoft.com/en-us/azure/virtual-machines/sizes/general-purpose/bv1-series)) | 750 h/mes durante 12 meses | Horas extra, discos e IP pública según [precios de VM](https://azure.microsoft.com/en-us/pricing/details/virtual-machines/linux/) |
| PostgreSQL Flexible B1MS | 1 vCore, 2 GiB, 32 GiB mínimos, copias de 7 a 35 días ([cómputo y almacenamiento](https://learn.microsoft.com/en-us/azure/postgresql/compute-storage/concepts-compute)) | 750 h/mes, 32 GB de datos y 32 GB de copia durante 12 meses | Almacenamiento y copias extra según [precios de PostgreSQL](https://azure.microsoft.com/en-us/pricing/details/postgresql/flexible-server/) |
| Crédito | 100 USD | 12 meses | Se consume al agotar los servicios gratuitos |

No se copian precios concretos porque las páginas de precios los publican y
cambian; la fuente es siempre la página oficial enlazada. La serie Bv1 está
anunciada como fin de vida: si Azure deja de ofrecer B1s, el plan alternativo
gratuito son las VM **B2ats v2** o **B2pts v2**, también incluidas en el plan de
estudiantes ([página de estudiantes](https://azure.microsoft.com/en-us/free/students/)).

## Requisitos previos

- Cuenta de Azure for Students activa y `az` instalado en la máquina del
  operador. En este repositorio **no se ejecutaron** los comandos: el entorno de
  trabajo no tiene `az` instalado, así que hay que validar cada comando con
  `az <grupo> --help` antes de usarlo.
- Un host para el proxy, por ejemplo `api.agendapro.co`, con registro DNS `A`
  hacia la IP pública de la VM.
- `psql` para ejecutar el script de roles.
- Docker para construir la imagen de producción.

## Paso a paso

### 1. Grupo de recursos y VM

```bash
az group create --name agendapro --location eastus2

az vm create \
  --resource-group agendapro \
  --name agendapro-api \
  --image Ubuntu2204 \
  --size Standard_B1s \
  --admin-username azureuser \
  --generate-ssh-keys \
  --public-ip-sku Standard

az vm open-port --resource-group agendapro --name agendapro-api --port 80 --priority 1001
az vm open-port --resource-group agendapro --name agendapro-api --port 443 --priority 1002
```

Referencia de los comandos: [az postgres flexible-server](https://learn.microsoft.com/en-us/cli/azure/postgres/flexible-server?view=azure-cli-latest)
y [az vm create](https://learn.microsoft.com/en-us/cli/azure/vm?view=azure-cli-latest).

La IP pública debe ser estática (Standard lo es por defecto); anótela porque la
regla de firewall de PostgreSQL y el DNS la usan.

### 2. PostgreSQL Flexible Server

Crear el servidor con acceso público restringido a la IP de la VM, no con
«permitir cualquier servicio de Azure». Esa última opción abre el servidor a
todos los clientes de Azure
([reglas de firewall](https://learn.microsoft.com/en-us/azure/postgresql/security/security-firewall-rules)).

```bash
VM_IP=$(az vm show -g agendapro -n agendapro-api -d --query publicIps -o tsv)

az postgres flexible-server create \
  --resource-group agendapro \
  --name agendapro-pg \
  --location eastus2 \
  --tier Burstable \
  --sku-name Standard_B1ms \
  --version 16 \
  --storage-size 32 \
  --admin-user agendapro_owner \
  --admin-password "$PG_ADMIN_PASSWORD" \
  --public-access "$VM_IP"

az postgres flexible-server db create \
  --resource-group agendapro \
  --server-name agendapro-pg \
  --database-name villadent
```

Alternativa más estricta: acceso privado por VNet, sin punto de conexión
público ([redes públicas y privadas](https://learn.microsoft.com/en-us/azure/postgresql/network/concepts-networking-public),
[conceptos de red privada](https://learn.microsoft.com/en-us/azure/postgresql/network/concepts-networking-private)).
Cualquiera de las dos opciones exige credenciales y cifra la conexión; el cliente
debe usar el FQDN del servidor.

### 3. Roles y RLS

Conectarse como administrador del servidor y ejecutar el script del repositorio,
que crea `agendapro_app` (sin `BYPASSRLS`) y `agendapro_platform` (con
`BYPASSRLS`), concede permisos y retira al rol de aplicación la escritura sobre
`flyway_schema_history` y `roles`:

```bash
psql "host=agendapro-pg.postgres.database.azure.com port=5432 dbname=villadent \
      user=agendapro_owner password=$PG_ADMIN_PASSWORD sslmode=verify-full" \
  -v app_password="$APP_DB_PASSWORD" \
  -v platform_password="$PLATFORM_DB_PASSWORD" \
  -f Desarrollo/backend/scripts/db/create-roles.sql
```

Antes de seguir, comprobar los atributos:

```sql
SELECT rolname, rolbypassrls, rolsuper FROM pg_roles
WHERE rolname IN ('agendapro_app', 'agendapro_platform');
```

El script se detiene si el usuario actual no es superusuario y no tiene
`BYPASSRLS`. En Azure el administrador es miembro de `azure_pg_admin`, un
pseudo-superusuario restringido; si el script se detiene, revisar el atributo y
ejecutar la creación de roles con el administrador del servidor. El arranque de
la API vuelve a comprobar los roles (`app.datasource.require-rls-roles`).

### 4. Imagen de producción

`Desarrollo/backend/Dockerfile` es de desarrollo: monta el proyecto y arranca
`bootRun`; su propio comentario dice que no construye un artefacto desplegable.
Antes de desplegar hay que añadir un `Desarrollo/backend/Dockerfile.prod` de dos
etapas (este archivo **no se crea en este cambio**, es trabajo de despliegue):

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN ./gradlew --no-daemon dependencies
COPY src ./src
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/build/libs/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-jar", "/app/app.jar"]
```

Construir y transferir la imagen (o publicarla en un registro; GitHub Actions es
gratuito para repositorios públicos, [facturación de Actions](https://docs.github.com/en/actions/concepts/billing-and-usage)):

```bash
docker build -f Desarrollo/backend/Dockerfile.prod -t agendapro/api:latest Desarrollo/backend
docker save agendapro/api:latest | gzip | ssh azureuser@"$VM_IP" 'gunzip | docker load'
```

### 5. Variables de entorno

Guardar los valores en `/etc/agendapro/api.env` con permisos `600` y dueño
`root`. Nunca se escriben valores en el repositorio. Nombres tomados de
`Desarrollo/backend/README.md`:

| Variable | Uso |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `production` (nunca `demo` ni `e2e`). |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión del rol `agendapro_app`. |
| `DB_OWNER_USER`, `DB_OWNER_PASSWORD` | Flyway. |
| `PLATFORM_DB_URL`, `PLATFORM_DB_USER`, `PLATFORM_DB_PASSWORD` | Rol `agendapro_platform`. |
| `JWT_SECRET` | Firma de sesiones, mínimo 32 bytes. |
| `APP_CREDENTIALS_KEY` | Cifrado de credenciales almacenadas. |
| `APP_PLATFORM_DOMAIN`, `APP_PLATFORM_ADMIN_DOMAIN` | Dominio de la plataforma. |
| `APP_PLATFORM_RESERVED_HOSTS` | Host que ve la API detrás del proxy; ver paso 7. |
| `APP_DEFAULT_CLINIC_SLUG` | Vacío en producción. |
| `APP_MANAGE_LINK_BASE` | Vacío en producción; el enlace usa el host de la clínica. |
| `APP_EMAIL_*` | SMTP de verificación y recuperación. |
| `APP_WHATSAPP_API_URL`, `APP_WHATSAPP_APP_SECRET`, `APP_WHATSAPP_WEBHOOK_VERIFY_TOKEN` | WhatsApp Cloud API. |
| `META_APP_ID`, `META_CONFIG_ID`, `META_GRAPH_VERSION` | Embedded Signup. |

La URL de JDBC debe incluir `sslmode=verify-full`
([documentación del driver](https://jdbc.postgresql.org/documentation/use/)).

### 6. Arranque con Docker y TLS

`/opt/agendapro/docker-compose.yml`:

```yaml
services:
  api:
    image: agendapro/api:latest
    restart: unless-stopped
    env_file: /etc/agendapro/api.env
    ports:
      - "127.0.0.1:8080:8080"
    mem_limit: 700m
```

Caddy delante, para TLS automático de `api.agendapro.co`:

```caddyfile
api.agendapro.co {
    reverse_proxy 127.0.0.1:8080
}
```

Con 1 GiB de RAM conviene añadir 2 GiB de swap y limitar la JVM
(`-XX:MaxRAMPercentage=70`). Es una estimación: hay que medir el consumo real
del API antes de dar la VM por suficiente.

### 7. Cortar Vercel y Meta hacia el nuevo backend

1. Cambiar el destino del rewrite `/api/:path*` de
   `https://rpi-edge-node.taile6a422.ts.net/api/:path*` a
   `https://api.agendapro.co/api/:path*` en `Desarrollo/frontend/vercel.json` y
   desplegar. **Este cambio no se aplica en este documento.**
2. Definir `APP_PLATFORM_RESERVED_HOSTS=api.agendapro.co` para que la API trate
   ese host como plataforma y no resuelva una clínica. Si se sigue usando el
   host de Tailscale, conservar también ese valor; la variable vacía mantiene el
   valor por defecto (`rpi-edge-node.taile6a422.ts.net`).
3. Repuntar la URL del webhook de Meta a `https://agendapro.co/api/v1/public/whatsapp/webhook`
   y volver a verificar con el token configurado.
4. Mantener la Pi encendida hasta que el smoke test pase en Azure.

`server.forward-headers-strategy` sigue sin configurarse: hoy la clínica viaja
en `X-Clinic-Slug` y `X-Forwarded-Host` no se usa
(`Desarrollo/docs/despliegue-dns.md`, sección 7). Este plan no cambia ese
comportamiento.

## Rollback

- La Pi no se apaga hasta que el smoke test pase contra Azure.
- Para volver atrás: restaurar el rewrite de Vercel y `APP_PLATFORM_RESERVED_HOSTS`
  anteriores, y repuntar el webhook de Meta a la URL previa.
- La base de datos de la Pi se conserva como respaldo hasta validar las copias
  automáticas de Azure.

## Pruebas de despliegue

El script `Desarrollo/deploy/smoke-test.sh` comprueba solo endpoints públicos de
lectura y rutas de rechazo; no inicia sesión, no escribe datos y no imprime
secretos. Cada verificación se mapea a un caso del plan de pruebas.

| Verificación | Caso o requisito | Qué espera |
| --- | --- | --- |
| API viva | Despliegue | `GET /api/v1/public/platform` → 200 |
| Clínica por slug | CP-RF14-01 | `GET /api/v1/public/clinic` con `X-Clinic-Slug` → 200 y nombre |
| Clínica desconocida | CP-RF14-02 | 404 con `clinic_not_found` |
| Host de plataforma sin clínica | CP-RF14-21 | 404 con `clinic_not_found` |
| Endpoint protegido sin sesión | CP-RF09-04 | 401 |
| Webhook con token incorrecto | CP-RF02-11 | 403 |
| CORS de origen desconocido | CP-RNF03-03 | 403 |
| Cabeceras del frontend | CP-RNF03-03 | CSP, `X-Frame-Options`, `nosniff`, `Referrer-Policy` |
| Redirección HTTPS | CP-RNF03-03 (A02) | 3xx al pedir `http://` |

```bash
Desarrollo/deploy/smoke-test.sh \
  --profile deployed \
  --api https://api.agendapro.co \
  --web https://agendapro.co \
  --clinic-slug villadent \
  --platform-host agendapro.co \
  --report "/tmp/smoke-$(date +%Y%m%dT%H%M%S).txt"
```

En local se usa `--profile local`, que omite las comprobaciones que dependen del
build de producción (cabeceras, HTTPS y host de plataforma sin clínica).

### Lo que el script no puede probar

- Inicio de sesión real con MFA de un usuario del equipo.
- Reserva completa con un teléfono del equipo y el mensaje de WhatsApp real.
- Recordatorio de las 18:00 con la API real de Meta.
- Embedded Signup (fuera del alcance de esta evidencia).

### Plantilla de resultados

| Fecha | Ambiente | Commit | Resultado | Evidencia |
| --- | --- | --- | --- | --- |
| | | | | |

## Puntos abiertos

- Confirmar al crear la cuenta que el crédito de 100 USD vale 12 meses; las
  páginas de estudiantes y de la oferta MS-AZR-0144P deben leerse juntas.
- Medir si el API cabe en 1 GiB con las banderas de JVM y el swap propuestos.
- Verificar la disponibilidad de B1s/B1MS en la región elegida; Bv1 está en fin
  de vida.
- Validar los comandos `az` en una suscripción real: no se ejecutaron aquí.
- Confirmar el comportamiento de `create-roles.sql` con el administrador de
  Azure (miembro de `azure_pg_admin`).
- Revisar el precio vigente de Vercel Pro y de los recursos fuera de la
  cobertura gratuita en las páginas oficiales.
