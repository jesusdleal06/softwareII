# Pipeline CI/CD del API

## Conclusión

El repositorio tiene integración continua en cada Pull Request y en cada _push_
a `main`, y un despliegue continuo que publica el API en la VM **Oracle Cloud
Always Free** (Ampere A1, `aarch64`, Ubuntu 24.04) solo cuando la CI de `main`
termina en verde. La misma VM ejecuta el API y PostgreSQL 16 en Docker; el
frontend sigue desplegándose en Vercel mediante su integración con Git y el
pipeline no lo toca.

Las pruebas son el requisito de entrada del despliegue: si `./gradlew check`, las
pruebas del frontend, el build con su verificación de CSP o la suite E2E fallan,
no se construye ni se despliega la imagen.

Todo el flujo está definido en dos archivos:

- `.github/workflows/ci.yml` — pruebas.
- `.github/workflows/deploy.yml` — imagen ARM64, GHCR y despliegue a la VM.

Los recursos de Oracle Cloud (cuenta, máquina virtual, red y puertos) se crean
siguiendo `Desarrollo/docs/despliegue-produccion.md`. Este documento explica cómo
se conecta el pipeline con esos recursos.

## Diagrama del flujo

```mermaid
flowchart LR
  A[Pull Request a main] --> CI1[CI: backend + frontend + E2E]
  CI1 -->|falla| X[PR bloqueado]
  CI1 -->|verde| B[Merge a main]
  B --> CI2[CI en main]
  CI2 -->|falla| Y[No se despliega]
  CI2 -->|verde| D[deploy.yml]
  D --> E[Build Dockerfile.prod<br/>linux/arm64 en runner arm]
  E --> F[Push a GHCR<br/>sha-xxxx y latest]
  F --> G[SSH a la VM Oracle]
  G --> H[deploy.sh: snapshot pg_dump<br/>pull, compose up, healthcheck]
  H -->|sano| I[Smoke test contra producción]
  H -->|no sano| R[Rollback de la etiqueta<br/>anterior del API]
  I -->|falla| R
  I -->|pasa| OK[Despliegue completado]
  H -.-> DB[(PostgreSQL 16<br/>Docker, red interna)]
  DB -.-> BK[Backup diario<br/>systemd timer]
```

## Qué prueba cada job

| Job | Comando | Qué demuestra | Suites de `CLAUDE.md` |
| --- | --- | --- | --- |
| `backend` | `./gradlew check --no-daemon` | Pruebas unitarias e de integración con Testcontainers, reglas de arquitectura (ArchUnit) y umbral JaCoCo de 70 % de ramas en agenda y recordatorios. | `./gradlew check` |
| `frontend` | `pnpm test --watch=false`, `pnpm build`, `pnpm verify:csp` | Pruebas unitarias con Vitest, compilación de producción de Angular y que los hashes CSP de `vercel.json` coincidan con el `index.html` construido. | `pnpm test --watch=false && pnpm build && pnpm verify:csp` |
| `e2e` | `./Desarrollo/e2e/run.sh` | Flujo completo con Docker Compose y Playwright: API real, PostgreSQL, Mailpit, dos clínicas y navegadores Chromium/Firefox. | `Desarrollo/e2e/run.sh` |

Los reportes de pruebas y cobertura del backend se publican como artefacto
`backend-reports` durante 7 días. Si la suite E2E falla, el reporte HTML de
Playwright y `test-results` se publican como artefacto `playwright-report`.

> No se añadió un job de seguridad opcional. `Desarrollo/security/sast/run.sh`
> ejecuta Semgrep, `pnpm audit` y OWASP Dependency-Check con actualización de la
> base NVD (hasta 60 minutos y con `NVD_API_KEY` opcional), por lo que no es una
> verificación barata para cada PR. Puede ejecutarse aparte cuando el equipo lo
> necesite.

## Secretos y variables de GitHub

El job de despliegue usa **secretos de repositorio**. Si falta uno, el job no
falla la CI: se detiene con un aviso claro que indica cuáles faltan. Eso permite
que el repositorio tenga CI verde antes de configurar la VM.

| Nombre | Tipo | Uso |
| --- | --- | --- |
| `DEPLOY_HOST` | secreto | IP o DNS público de la VM Oracle. |
| `DEPLOY_USER` | secreto | Usuario SSH de despliegue (por ejemplo `ubuntu`). |
| `DEPLOY_SSH_KEY` | secreto | Clave privada SSH (PEM) de ese usuario. |
| `DEPLOY_KNOWN_HOSTS` | secreto | Línea(s) de `known_hosts` de la VM; el pipeline usa `StrictHostKeyChecking=yes`. Genera la entrada con `ssh-keyscan -t ed25519 <ip>`, usando exactamente el host de `DEPLOY_HOST`; verifica la huella por un canal de confianza antes de guardarla. |
| `API_BASE_URL` | secreto | URL pública del API, por ejemplo `https://api.example.com`. |
| `FRONT_BASE_URL` | secreto | URL pública del frontend en Vercel. |

| `VERCEL_TOKEN` | secreto | Token de Vercel (Account Settings → Tokens) con acceso al proyecto del frontend. |
| `VERCEL_ORG_ID` | secreto | ID del equipo de Vercel dueño del proyecto (`orgId` en `.vercel/project.json` tras `vercel link`). |
| `VERCEL_PROJECT_ID` | secreto | ID del proyecto de Vercel del frontend (`projectId` en el mismo archivo). |

`GITHUB_TOKEN` lo provee GitHub; no se configura a mano.

### Frontend en Vercel

El proyecto de Vercel **no** está conectado por Git a este repositorio, así que
el job `frontend` del workflow `Deploy API` lo publica después de que la CI pasa
en `main`: sube `Desarrollo/frontend` con `vercel deploy --prod` y Vercel lo
construye con la configuración del propio proyecto (framework, versión de Node,
cabeceras y reescrituras de `vercel.json`). Luego comprueba que
`FRONT_BASE_URL` (o la URL del despliegue, si ese secreto falta) responde 200.
Si faltan los tres secretos de Vercel, el job se omite con un aviso y la CI
sigue verde. Un rollback manual del API (con `image_tag`) no vuelve a publicar
el frontend; para volver a una versión anterior del frontend se usa
«Promote to Production» sobre un despliegue previo en el panel de Vercel.

Los secretos propios de la aplicación (base de datos, `JWT_SECRET`,
`APP_CREDENTIALS_KEY`, WhatsApp, correo, Cloudinary…) **no** viven en GitHub.
En la VM se reparten en dos archivos con permisos `600`:

- `/opt/agendapro/api.env` — variables de la aplicación; plantilla completa de
  nombres en `Desarrollo/deploy/api.env.example`.
- `/opt/agendapro/db.env` — contraseñas de PostgreSQL y de los dos roles de
  ejecución; plantilla en `Desarrollo/deploy/db.env.example`.

`docker-compose.prod.yml` inyecta las contraseñas de `db.env` en el contenedor
`api`, de modo que `api.env` solo lleva URLs y nombres de rol. Ambos archivos se
leen con `--env-file` y `env_file`; nunca se copian al repositorio.

### Visibilidad del paquete en GHCR

La imagen se publica en `ghcr.io/<owner>/<repo>/api`. Con un repositorio
público, la opción más simple es hacer el paquete **público** para que la VM lo
descargue sin credenciales. Si se prefiere mantenerlo privado, hay que crear un
token de solo lectura (`read:packages`) y hacer `docker login` en la VM; el
pipeline no lo hace por usted.

### Runner ARM64

La imagen se construye con `platforms: linux/arm64` en el runner gratuito
`ubuntu-24.04-arm`, disponible para repositorios públicos. Si ese runner no
estuviera disponible en la cuenta, se cambia a `ubuntu-latest` y se añade
`docker/setup-qemu-action` antes de Buildx; el build pasa a ser emulado y mucho
más lento, pero produce la misma imagen `linux/arm64`. Referencia: [GitHub
hosted runners](https://docs.github.com/en/actions/using-github-hosted-runners/about-github-hosted-runners).

## Configuración única del propietario

El propietario del repositorio (`jesusdleal06`) tiene permisos de escritura pero
no de administración, así que estas acciones deben hacerse con una cuenta con
permisos de administrador:

1. **Habilitar Actions** si está deshabilitado: Settings → Actions → General.
2. **Crear los seis secretos** de la tabla anterior: Settings → Secrets and
   variables → Actions → New repository secret.
3. **Crear el entorno `production`**: Settings → Environments → New environment.
   Opcionalmente agregar *required reviewers* para aprobar cada despliegue.
4. **Proteger `main`** con una regla de rama que exija los checks de CI
   (`Backend (Gradle check)`, `Frontend (unit, build, CSP)` y
   `End-to-end (Docker Compose + Playwright)`) antes de fusionar.
5. **Visibilidad del paquete** en GHCR (público, o token de lectura en la VM).
6. **Abrir 22, 80 y 443** en la *security list* de la VCN de Oracle Cloud y en
   el firewall del huésped (el bootstrap añade las reglas de `iptables`; la VCN
   se configura en la consola).
7. **DNS**: apuntar el dominio de `API_DOMAIN` a la IP pública de la VM para que
   Caddy obtenga el certificado TLS.
8. **Opcional**: actualizar el rewrite de `Desarrollo/frontend/vercel.json`
   (`/api/:path*`) para que el frontend llame al API de la VM en lugar del proxy
   actual, cuando el equipo decida el corte.
9. **Opcional**: cuando el equipo decida publicar la imagen, verificar que el
   workflow `Deploy API` tenga permiso de escritura de paquetes (ya declarado en
   el YAML) y que el repositorio permita crear paquetes.

> **Riesgo de Oracle Always Free.** Oracle puede reclamar instancias Always Free
> que considere inactivas; es una política del proveedor, no del pipeline. Los
> jobs de recordatorios y el tráfico del API mantienen la VM en uso. Confirmar
> la política vigente en [Oracle Always Free
> Resources](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)
> antes de la entrega (supuesto a verificar en esa página).

## Configuración única de la VM

1. Crear una instancia **Always Free Ampere A1** (`VM.Standard.A1.Flex`, hasta
   2 OCPU y 12 GB de RAM) con **Ubuntu 24.04** en la consola de Oracle Cloud.
   Referencia: [Oracle Always Free
   Resources](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm).
   Añadir reglas de entrada TCP 22, 80 y 443 en la *security list* de la VCN.
2. Copiar `Desarrollo/deploy/bootstrap-vm.sh` a la VM y ejecutarlo una vez con
   `sudo`. Es idempotente: instala Docker y Compose, crea `/opt/agendapro` con
   `state/`, `backups/`, `api.env` y `db.env`, añade swap de 2 GB, abre
   22/80/443 en `iptables` y las persiste con `netfilter-persistent`, activa
   actualizaciones de seguridad e instala el timer diario de backup.
3. Completar `/opt/agendapro/db.env` (contraseñas de PostgreSQL y de los roles
   `agendapro_app` y `agendapro_platform`), `/opt/agendapro/api.env` (secretos de
   la aplicación) y `/opt/agendapro/.env` (`API_IMAGE` y `API_DOMAIN`).
4. El primer despliegue puede hacerse con el workflow manual o con
   `./deploy.sh <tag>` una vez que exista una imagen en GHCR.

El pipeline copia `deploy.sh`, `backup-db.sh`, `init-db.sh`,
`docker-compose.prod.yml` y `Caddyfile` a `/opt/agendapro/` en cada ejecución;
no es necesario editarlos a mano en la VM.

### Base de datos en la VM

El servicio `db` usa la imagen oficial `postgres:16`, guarda los datos en el
volumen `db_data` y **no publica puertos**: solo es accesible desde la red
interna de Compose. En el primer arranque, `init-db.sh` crea los dos roles que
espera el backend, igual que `Desarrollo/backend/scripts/db/dev-roles.sql`:

| Rol | Atributos | Uso |
| --- | --- | --- |
| `agendapro_app` | `NOBYPASSRLS` | Conexión de la aplicación; RLS filtra por clínica. |
| `agendapro_platform` | `BYPASSRLS` | Administración de plataforma; ve todas las clínicas. |
| `POSTGRES_USER` (por defecto `agendapro`) | Dueño del esquema | Solo Flyway, que migra al arrancar. |

Los scripts de inicialización solo se ejecutan con el volumen vacío. Las
migraciones de Flyway son de solo avance: no se editan ni se renumeran.

### Backups y restauración

`bootstrap-vm.sh` instala `agendapro-backup.timer`, que ejecuta
`backup-db.sh` todos los días a las 03:15 UTC. Cada ejecución escribe un
`pg_dump -Fc` en `/opt/agendapro/backups/db-*.dump` y borra los archivos de más
de 7 días. La copia fuera de la VM es un paso **manual** documentado aquí, no
automatizado.

Restauración manual (destructiva: reemplaza los objetos de la base actual;
detener antes el API para que no escriba):

```bash
cd /opt/agendapro
docker compose -f docker-compose.prod.yml --env-file .env --env-file db.env stop api
docker compose -f docker-compose.prod.yml --env-file .env --env-file db.env \
  exec -T db sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' \
  < backups/db-YYYYMMDDTHHMMSSZ.dump
docker compose -f docker-compose.prod.yml --env-file .env --env-file db.env start api
```

Antes de cada cambio de etiqueta, `deploy.sh` intenta un `pg_dump` adicional en
`backups/` (se omite en el primer despliegue, cuando la base aún no existe).

## Despliegue y rollback

- **Automático**: al fusionar a `main`, la CI corre y, si termina en verde, el
  workflow `Deploy API` construye `Desarrollo/backend/Dockerfile.prod` para
  `linux/arm64`, publica `sha-<corto>` y `latest` en GHCR, copia los archivos de
  despliegue, ejecuta `deploy.sh <tag>` y luego el smoke test.
- **Manual / rollback**: Actions → `Deploy API` → Run workflow, con
  `image_tag` igual a una etiqueta existente (por ejemplo una `sha-` anterior).
  Un `image_tag` vacío vuelve a construir desde el commit actual.
- **Rollback automático**: si el healthcheck tras el despliegue o el smoke test
  falla, la VM vuelve a la etiqueta anterior **del API** y el workflow termina
  en error. La base de datos no se toca: el rollback no la borra ni la restaura.
- **Rollback manual en la VM**: `cd /opt/agendapro && ./deploy.sh --rollback`.

`deploy.sh` guarda la etiqueta sana actual en `state/current_tag` y la anterior
en `state/previous_tag`, y solo cambia `API_TAG` en `.env`.

## Evidencia para el curso («pruebas de despliegue»)

- Enlaces a las ejecuciones de CI y Deploy en la pestaña **Actions**.
- Artefactos `backend-reports` (pruebas + JaCoCo) y `playwright-report`.
- `smoke-report.txt`, publicado como artefacto si el smoke test generó un informe.
- Historial de etiquetas en GHCR (`sha-…` por commit desplegado).
- Imagen construida para `linux/arm64` y contenedores `api`, `db` y `caddy`
  sanos en la VM.

## Supuestos y límites

- La versión de Node del frontend no está fijada en el repositorio (no hay
  `.nvmrc` ni `engines`); el pipeline usa Node 24, compatible con Angular 22 y
  pnpm 11.
- El smoke test es `Desarrollo/deploy/smoke-test.sh` y pertenece a la guía de
  despliegue en otra rama. El pipeline lo invoca una sola vez con la firma
  `<api-base-url> <front-base-url> <report-path>`.
- Los workflows no pueden ejecutarse desde este entorno porque no se hace push;
  la validación local se limita a `actionlint`, `shellcheck`, `docker compose
  config` con un entorno de prueba y la construcción/ejecución local de la
  imagen `amd64`. La variante `linux/arm64` se construye en el runner ARM64 de
  GitHub; localmente solo se verifica si hay QEMU/binfmt disponible.
- Caddy no reescribe `Host` ni `X-Forwarded-Host`, en línea con
  `Desarrollo/docs/despliegue-dns.md` §4: la clínica viaja en `X-Clinic-Slug` y
  `Host` es el del proxy.
