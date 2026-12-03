# Despliegue en producción

Este documento planifica el despliegue del backend en **Oracle Cloud Always
Free** y deja el frontend en Vercel. Es un plan de trabajo y una guía operativa:
no cambia código de la aplicación, `vercel.json` ni la configuración actual.

## Decisión en una frase

El frontend sigue en Vercel; el backend pasa de la Raspberry Pi a **una instancia
Ampere A1** (ARM64, 2 OCPU y 12 GB, Ubuntu 24.04) que ejecuta la API y
**PostgreSQL 16 o superior** en Docker, con Caddy para TLS. Todo el cómputo y la
base de datos caben en **Oracle Cloud Always Free** (0 USD mientras la oferta
gratuita siga vigente).

| Componente | Antes | Después | Motivo |
| --- | --- | --- | --- |
| Frontend | Vercel Hobby | Vercel Hobby | Dominio comodín, certificados, CSP y rewrite `/api` ya funcionan (`Desarrollo/frontend/vercel.json`, `Desarrollo/docs/despliegue-dns.md`). |
| API | Raspberry Pi + Tailscale | Instancia Ampere A1, Docker, Caddy | Siempre encendida, sin depender de la red doméstica. |
| Base de datos | PostgreSQL local en la Pi | PostgreSQL 16+ en un contenedor `db` de la misma VM | Control total de roles y `BYPASSRLS`; sin costo adicional. |

## Por qué Oracle Cloud Always Free y no otra opción

Azure for Students no se pudo activar en este proyecto, así que el destino de
producción pasó a Oracle Cloud. Para una aplicación de curso, Always Free cubre
de sobra el cómputo y la base: una instancia Ampere A1 de hasta 2 OCPU y 12 GB
durante todo el mes, 200 GB de almacenamiento en bloque y 10 TB de salida
mensual, sin límite de tiempo ([Always Free Resources](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm),
[Free Tier](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier.htm)).
La tarjeta solo se usa para verificar la identidad; los recursos Always Free no
generan cargos ([alta gratuita](https://www.oracle.com/cloud/free/)).

El requisito que descarta varias alternativas es la RLS de la aplicación. El
backend abre tres conexiones: el rol dueño corre Flyway, `agendapro_app` no
puede saltarse la RLS y `agendapro_platform` sí
(`Desarrollo/backend/README.md`, `Desarrollo/backend/scripts/db/create-roles.sql`).
PostgreSQL 16 o superior permite crear roles con `BYPASSRLS`, y al correr
nuestro propio PostgreSQL podemos hacerlo sin restricciones del proveedor.

| Alternativa | Qué ofrece | Por qué se eligió o no |
| --- | --- | --- |
| Oracle Cloud Always Free | 2 OCPU / 12 GB Ampere A1, 200 GB de bloque, 10 TB de salida, PostgreSQL propio en Docker | **Elegida.** Cabe en 0 USD, no duerme y permite los tres roles de la RLS. |
| Azure for Students | 100 USD por 12 meses y servicios gratuitos | No se pudo activar la suscripción. Queda como alternativa evaluada en el anexo. |
| Heroku Student Pack + Neon | 13 USD/mes durante 24 meses | Postgres Essential solo entrega la credencial `owner`: no se pueden crear credenciales ni roles adicionales ([credenciales](https://devcenter.heroku.com/articles/heroku-postgresql-credentials), [planes](https://devcenter.heroku.com/articles/heroku-postgres-plans)). Sin los dos roles no se puede montar la RLS. |
| Render gratuito | Servicio web y Postgres gratuitos | El servicio web se duerme a los 15 minutos sin tráfico y tarda cerca de un minuto en despertar ([render.com/docs/free](https://render.com/docs/free), [FAQ](https://render.com/docs/faq)). El recordatorio de las 18:00 (RF05) no se ejecutaría mientras duerme. |
| Google Compute Engine e2-micro | Instancia gratuita en regiones limitadas | 1 GB de RAM compartida: Justo para la JVM, PostgreSQL y Caddy a la vez; además la cuota gratuita depende de la región y del disco. No se evaluó a fondo. |
| Raspberry Pi + Tailscale | Hardware propio ya disponible | Es la situación actual. Depende de la red doméstica y de un túnel; el objetivo es dejar de depender de ella. |

Vercel Hobby sirve para el curso, pero sus términos limitan el uso a fines
personales o no comerciales; una clínica que paga por el SaaS necesitaría Vercel
Pro ([términos de Vercel](https://vercel.com/legal/terms), [plan Hobby](https://vercel.com/docs/plans/hobby),
[precios](https://vercel.com/pricing)).

## Arquitectura

```mermaid
flowchart LR
  U[Paciente y personal] -->|HTTPS| V[Vercel<br/>agendapro.co + *.agendapro.co]
  V -->|rewrite /api/*| C[Caddy en la VM A1<br/>api.agendapro.co con TLS]
  C -->|api:8080| A[API Spring Boot<br/>Docker, ARM64]
  A -->|db:5432| P[(PostgreSQL 16+<br/>contenedor db, Docker)]
  M[Meta WhatsApp Cloud API] -->|webhook HTTPS| V
  A -->|recordatorios 18:00 y 08:00| M
```

El navegador siempre habla con el mismo origen (`agendapro.co` o
`{slug}.agendapro.co`); Vercel reescribe `/api` al host del proxy y la clínica
viaja en `X-Clinic-Slug`. Por eso no hace falta CORS por clínica mientras se use
el rewrite (`Desarrollo/docs/despliegue-dns.md`, sección 4).

## Costos y cobertura

| Recurso | Límite Always Free | Cobertura | Fuera de la cobertura |
| --- | --- | --- | --- |
| Instancia Ampere A1 | 1500 horas-OCPU y 9000 GB-hora al mes: una instancia de 2 OCPU / 12 GB, o dos de 1 OCPU / 6 GB | Todo el mes, sin límite de tiempo | Formas pagas, más de 2 OCPU o 12 GB |
| Almacenamiento en bloque | 200 GB en total, incluido el volumen de arranque | Disco de arranque de 50 GB y volumen de datos para PostgreSQL | Más de 200 GB o copias de volumen extra |
| Salida de red | 10 TB/mes | Tráfico de la API, WhatsApp y descargas | Exceso de salida |
| PostgreSQL | Lo corre la propia VM | Sin costo adicional | — |
| Frontend | Vercel Hobby | Plan gratuito del curso | Vercel Pro si el uso pasa a comercial |

No se copian precios concretos porque las páginas oficiales los publican y
cambian; la fuente es siempre la página de precios enlazada
([precios de Oracle Cloud](https://www.oracle.com/cloud/price-list/)). Durante la
vigencia de Always Free el costo mensual del backend es **0 USD**; la tarjeta
solo verifica la identidad.

## Requisitos previos

- Cuenta de Oracle Cloud creada y con la suscripción Always Free activa. La
  región inicial (home region) no se puede cambiar después.
- Un par de claves SSH para entrar a la instancia.
- Un host para el proxy, por ejemplo `api.agendapro.co`, con registro DNS `A`
  hacia la IP pública de la VM.
- Docker para construir la imagen de producción (o `docker buildx` para ARM64).
- `psql` opcional; los roles también se pueden crear dentro del contenedor `db`.

## Paso a paso

### 1. Crear la cuenta y elegir la región

1. Entrar a [oracle.com/cloud/free](https://www.oracle.com/cloud/free/) y crear
   la cuenta. La verificación de identidad pide una tarjeta, pero Always Free no
   cobra mientras no se suba de categoría.
2. Elegir la **home region**. No se puede cambiar y los recursos Always Free solo
   se crean allí ([regiones](https://docs.oracle.com/en-us/iaas/Content/General/Concepts/regions.htm)).
   Preferir **Colombia Central (Bogotá) `sa-bogota-1`** si hay capacidad Ampere;
   si no, elegir una región cercana con disponibilidad A1. Confirmar la capacidad
   antes de crear la cuenta.
   *Supuesto:* se asume que `sa-bogota-1` ofrece capacidad para la forma A1; si
   no, el plan funciona igual en otra región Always Free.

### 2. Crear la instancia Ampere A1

En la consola: **Compute → Instances → Create instance**.

| Campo | Valor |
| --- | --- |
| Image | Ubuntu 24.04 LTS (no «Minimal»; las imágenes de plataforma solo abren SSH por defecto) |
| Shape | `VM.Standard.A1.Flex` (Ampere ARM64) |
| OCPUs | 2 |
| Memory | 12 GB |
| Boot volume | 50 GB (el mínimo es 47 GB) |
| Public IPv4 | Asignar una IP pública |
| SSH key | La clave pública del operador |

Referencia de imágenes: [platform images](https://docs.oracle.com/en-us/iaas/Content/Compute/References/images.htm).
Las formas gratuitas pueden responder «Out of host capacity» aunque haya cuota:
probar otro dominio de disponibilidad, esperar o pasar a pago por uso (Always
Free sigue siendo gratis tras la conversión), según la
[página de Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm).

### 3. Abrir los puertos 80 y 443

Hay dos cortafuegos y hay que abrir ambos.

**a. Security List de Oracle.** En la consola: **Networking → Virtual Cloud
Networks → la VCN → Default Security List → Add Ingress Rules**. Añadir dos
reglas TCP desde `0.0.0.0/0` a los puertos de destino `80` y `443`
([reglas de seguridad](https://docs.oracle.com/en-us/iaas/Content/Network/Concepts/securityrules.htm)).

**b. iptables de Ubuntu.** Las imágenes de Oracle traen reglas propias; UFW no
se usa. Añadir las reglas antes del `REJECT` y guardarlas:

```bash
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
sudo netfilter-persistent save
```

Si `netfilter-persistent` no está instalado, guardar con
`sudo iptables-save | sudo tee /etc/iptables/rules.v4`. Referencias:
[habilitar tráfico en Ubuntu](https://blogs.oracle.com/developers/enabling-network-traffic-to-ubuntu-images-in-oracle-cloud-infrastructure)
y [tutorial de Apache en Ubuntu](https://docs.oracle.com/en-us/iaas/Content/developer/apache-on-ubuntu/01oci-ubuntu-apache-summary.htm).

### 4. DNS

Crear un registro `A` para `api.agendapro.co` apuntando a la IP pública de la
instancia. Caddy pedirá el certificado TLS automáticamente cuando el DNS ya
resuelva. El dominio principal y los comodines siguen en Vercel.

### 5. Docker y la base de datos

Instalar Docker y el plugin de Compose en Ubuntu 24.04 (paquetes de la
distribución o el repositorio oficial de Docker). Luego crear
`/opt/agendapro/docker-compose.yml`:

```yaml
services:
  db:
    image: postgres:16
    restart: unless-stopped
    environment:
      POSTGRES_DB: villadent
      POSTGRES_USER: agendapro_owner
      POSTGRES_PASSWORD: ${PG_OWNER_PASSWORD}
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U agendapro_owner -d villadent"]
      interval: 10s
      timeout: 5s
      retries: 5

  api:
    image: agendapro/api:latest
    restart: unless-stopped
    env_file: /etc/agendapro/api.env
    depends_on:
      db:
        condition: service_healthy
    ports:
      - "127.0.0.1:8080:8080"
    mem_limit: 900m

  caddy:
    image: caddy:2
    restart: unless-stopped
    ports:
      - "80:80"
      - "443:443"
    volumes:
      - ./Caddyfile:/etc/caddy/Caddyfile:ro
      - caddy_data:/data
      - caddy_config:/config
    depends_on:
      - api

volumes:
  pgdata:
  caddy_data:
  caddy_config:
```

Los secretos se leen de un `.env` junto al compose o del entorno; no se escriben
en el repositorio. El contenedor `db` no publica el puerto 5432 al exterior: la
API lo alcanza por la red interna de Docker como `db:5432`.

**Roles y RLS.** Copiar `Desarrollo/backend/scripts/db/create-roles.sql` a la VM y
ejecutarlo como el usuario dueño dentro del contenedor:

```bash
docker compose exec -T db psql -U agendapro_owner -d villadent \
  -v app_password="$APP_DB_PASSWORD" \
  -v platform_password="$PLATFORM_DB_PASSWORD" \
  -f - < create-roles.sql
```

Como el dueño es superusuario del contenedor, el script crea `agendapro_app`
(sin `BYPASSRLS`) y `agendapro_platform` (con `BYPASSRLS`). Comprobar:

```sql
SELECT rolname, rolbypassrls, rolsuper FROM pg_roles
WHERE rolname IN ('agendapro_app', 'agendapro_platform');
```

### 6. Imagen de producción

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

Construir para ARM64 y transferir la imagen (o publicarla en un registro;
GitHub Actions es gratuito para repositorios públicos,
[facturación de Actions](https://docs.github.com/en/actions/concepts/billing-and-usage)):

```bash
docker buildx build --platform linux/arm64 \
  -f Desarrollo/backend/Dockerfile.prod \
  -t agendapro/api:latest --load Desarrollo/backend

docker save agendapro/api:latest | gzip | \
  ssh ubuntu@"$VM_IP" 'gunzip | docker load'
```

### 7. Variables de entorno

Guardar los valores en `/etc/agendapro/api.env` con permisos `600` y dueño
`root`. Nunca se escriben valores en el repositorio. Nombres tomados de
`Desarrollo/backend/README.md`:

| Variable | Uso |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `production` (nunca `demo` ni `e2e`). |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión del rol `agendapro_app`; host `db`, puerto `5432`. |
| `DB_OWNER_USER`, `DB_OWNER_PASSWORD` | Flyway. |
| `PLATFORM_DB_URL`, `PLATFORM_DB_USER`, `PLATFORM_DB_PASSWORD` | Rol `agendapro_platform`. |
| `JWT_SECRET` | Firma de sesiones, mínimo 32 bytes. |
| `APP_CREDENTIALS_KEY` | Cifrado de credenciales almacenadas. |
| `APP_PLATFORM_DOMAIN`, `APP_PLATFORM_ADMIN_DOMAIN` | Dominio de la plataforma. |
| `APP_PLATFORM_RESERVED_HOSTS` | Host que ve la API detrás del proxy; ver paso 10. |
| `APP_DEFAULT_CLINIC_SLUG` | Vacío en producción. |
| `APP_MANAGE_LINK_BASE` | Vacío en producción; el enlace usa el host de la clínica. |
| `APP_EMAIL_*` | SMTP de verificación y recuperación. |
| `APP_WHATSAPP_API_URL`, `APP_WHATSAPP_APP_SECRET`, `APP_WHATSAPP_WEBHOOK_VERIFY_TOKEN` | WhatsApp Cloud API. |
| `META_APP_ID`, `META_CONFIG_ID`, `META_GRAPH_VERSION` | Embedded Signup. |

Dentro de la red de Docker no hace falta TLS entre la API y PostgreSQL; la
conexión usa `jdbc:postgresql://db:5432/villadent`. El puerto 5432 nunca se
publica fuera de la VM.

### 8. Arranque con Docker Compose y Caddy

`/opt/agendapro/Caddyfile`:

```caddyfile
api.agendapro.co {
    reverse_proxy api:8080
}
```

Levantar todo:

```bash
docker compose up -d
docker compose ps
docker compose logs -f api
```

Con 12 GB de RAM hay margen para la JVM, PostgreSQL y Caddy. Aun así conviene
medir el consumo real (`docker stats`) antes de dar la VM por suficiente.

### 9. Respaldos y restauración

Un `pg_dump` diario, guardado fuera del volumen de Docker y conservado 7 días:

```bash
#!/usr/bin/env bash
set -euo pipefail
mkdir -p /opt/agendapro/backups
docker compose exec -T db pg_dump -U agendapro_owner -d villadent \
  | gzip > "/opt/agendapro/backups/villadent-$(date +%F).sql.gz"
find /opt/agendapro/backups -name 'villadent-*.sql.gz' -mtime +7 -delete
```

Programarlo con `cron` (por ejemplo a las 02:00) y copiar los archivos a un
almacenamiento externo si se quiere proteger contra la pérdida de la VM.
Restaurar:

```bash
gunzip -c /opt/agendapro/backups/villadent-2026-12-03.sql.gz \
  | docker compose exec -T db psql -U agendapro_owner -d villadent
```

### 10. Cortar Vercel y Meta hacia el nuevo backend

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
4. Mantener la Pi encendida hasta que el smoke test pase en Oracle.

`server.forward-headers-strategy` sigue sin configurarse: hoy la clínica viaja
en `X-Clinic-Slug` y `X-Forwarded-Host` no se usa
(`Desarrollo/docs/despliegue-dns.md`, sección 7). Este plan no cambia ese
comportamiento.

### 11. Despliegue desde la rama `ci/pipeline`

La rama `ci/pipeline` añade el flujo de integración y despliegue. Para que
publique en la VM de Oracle, configurar en GitHub los secretos:

| Secreto | Contenido |
| --- | --- |
| `DEPLOY_HOST` | IP pública o `api.agendapro.co`. |
| `DEPLOY_USER` | Usuario SSH (`ubuntu`). |
| `DEPLOY_SSH_KEY` | Clave privada de despliegue. |
| `DEPLOY_KNOWN_HOSTS` | Salida de `ssh-keyscan` del host, para `StrictHostKeyChecking`. |
| `API_BASE_URL` | `https://api.agendapro.co`, para el smoke test. |
| `FRONT_BASE_URL` | `https://agendapro.co`, para el smoke test. |

El flujo construye la imagen ARM64, la copia por SSH, reinicia el compose y
ejecuta `Desarrollo/deploy/smoke-test.sh` contra los dos hosts antes de dar el
despliegue por bueno.

### 12. Riesgos de Always Free

- **Recuperación de instancias inactivas.** Oracle puede reclamar una instancia
  Always Free si durante 7 días su CPU p95, su red p95 y (en A1) su memoria p95
  bajan del 20 % ([Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm),
  sección «Idle Compute Instances»). Una API con tráfico real de curso no debería
  caer ahí, pero conviene saberlo.
- **«Out of host capacity».** La forma A1 gratuita se agota por temporadas. Se
  puede reintentar en otro dominio de disponibilidad, esperar o subir a pago por
  uso sin perder Always Free.
- **Reducción de la cuota A1.** En junio de 2026 Oracle recortó la asignación
  gratuita de Ampere A1 a la mitad (de 4 OCPU / 24 GB a 2 OCPU / 12 GB)
  ([anuncio](https://community.oracle.com/customerconnect/discussion/970310/oci-free-tier-allocation-update-ampere-a1-compute)).
  Este plan ya asume la cuota nueva.

## Rollback

- La Pi no se apaga hasta que el smoke test pase contra Oracle.
- Para volver atrás: restaurar el rewrite de Vercel y `APP_PLATFORM_RESERVED_HOSTS`
  anteriores, y repuntar el webhook de Meta a la URL previa.
- La base de datos de la Pi se conserva como respaldo hasta validar los
  `pg_dump` diarios de Oracle.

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

Interfaz posicional:

```bash
Desarrollo/deploy/smoke-test.sh \
  https://api.agendapro.co \
  https://agendapro.co \
  "/tmp/smoke-$(date +%Y%m%dT%H%M%S).txt"
```

También se aceptan las banderas `--profile`, `--api`, `--web`, `--clinic-slug`,
`--platform-host` y `--report`. En local se usa `--profile local`, que omite las
comprobaciones que dependen del build de producción (cabeceras, HTTPS y host de
plataforma sin clínica).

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

- Confirmar la capacidad Ampere A1 en `sa-bogota-1` al crear la cuenta; si no
  hay, elegir otra región Always Free cercana. Es un supuesto de este plan.
- Medir el consumo real de la VM con `docker stats` antes de darla por
  suficiente.
- Validar los pasos de la consola de Oracle en una cuenta real: no se
  ejecutaron aquí.
- Confirmar que `create-roles.sql` corre sin ajustes dentro del contenedor `db`.
- Revisar el precio vigente de Vercel Pro y de los recursos fuera de Always Free
  en las páginas oficiales.

## Anexo — Alternativa evaluada: Azure for Students

Azure for Students fue la primera opción, pero **no fue posible activar la
suscripción**, así que el plan se movió a Oracle Cloud. El diseño de Azure era
equivalente: una VM Linux **B1s** con Docker y **Azure Database for PostgreSQL
Flexible Server** (Burstable **B1MS**, PostgreSQL 16 o superior), ambos cubiertos
por el plan de estudiantes (100 USD por 12 meses, 750 horas de VM B1s y 750 horas
de PostgreSQL B1MS con 32 GB de datos y 32 GB de copia;
[azure.microsoft.com/free/students](https://azure.microsoft.com/en-us/free/students/)).

Pasos que se conservan como referencia por si la suscripción se activa más
adelante:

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
```

En Azure, el administrador es miembro de `azure_pg_admin`, un pseudo-superusuario
restringido; por eso había que comprobar que `create-roles.sql` pudiera crear los
roles con y sin `BYPASSRLS`
([seguridad de Azure PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/security/security-access-control)).
Ese es justamente el tipo de restricción que Oracle evita al correr PostgreSQL en
nuestro propio contenedor. Los pasos de imagen, variables, compose, Caddy,
backups y corte de Vercel/Meta son los mismos que en la sección principal, con
`db` sustituido por el FQDN de Azure y `sslmode=verify-full` en la URL JDBC.
