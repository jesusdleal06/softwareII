# Pipeline CI/CD del API

## Conclusión

El repositorio ahora tiene integración continua en cada Pull Request y en cada
_push_ a `main`, y un despliegue continuo que publica el API en la VM de Azure
solo cuando la CI de `main` termina en verde. Las pruebas son el requisito de
entrada del despliegue: si `./gradlew check`, las pruebas del frontend, el build
con su verificación de CSP o la suite E2E fallan, no se construye ni se despliega
la imagen. El frontend sigue desplegándose en Vercel mediante su integración con
Git; el pipeline no lo toca.

Todo el flujo está definido en dos archivos:

- `.github/workflows/ci.yml` — pruebas.
- `.github/workflows/deploy.yml` — imagen, GHCR y despliegue a Azure.

La guía de creación de los recursos de Azure es `Desarrollo/docs/despliegue-azure.md`.
Este documento explica cómo se conecta el pipeline con esos recursos.

## Diagrama del flujo

```mermaid
flowchart LR
  A[Pull Request a main] --> CI1[CI: backend + frontend + E2E]
  CI1 -->|falla| X[PR bloqueado]
  CI1 -->|verde| B[Merge a main]
  B --> CI2[CI en main]
  CI2 -->|falla| Y[No se despliega]
  CI2 -->|verde| D[deploy.yml]
  D --> E[Build Dockerfile.prod]
  E --> F[Push a GHCR<br/>sha-xxxx y latest]
  F --> G[SSH a la VM]
  G --> H[deploy.sh: pull, compose up, healthcheck]
  H -->|sano| I[Smoke test contra producción]
  H -->|no sano| R[Rollback a la etiqueta anterior]
  I -->|falla| R
  I -->|pasa| OK[Despliegue completado]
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
que el repositorio tenga CI verde antes de configurar Azure.

| Nombre | Tipo | Uso |
| --- | --- | --- |
| `AZURE_VM_HOST` | secreto | IP o DNS público de la VM. |
| `AZURE_VM_USER` | secreto | Usuario SSH de despliegue. |
| `AZURE_VM_SSH_KEY` | secreto | Clave privada SSH (PEM) de ese usuario. |
| `AZURE_VM_KNOWN_HOSTS` | secreto | Línea(s) de `known_hosts` de la VM; el pipeline usa `StrictHostKeyChecking=yes`. |
| `API_BASE_URL` | secreto | URL pública del API, por ejemplo `https://api.example.com`. |
| `FRONT_BASE_URL` | secreto | URL pública del frontend en Vercel. |

`GITHUB_TOKEN` lo provee GitHub; no se configura a mano.

Los secretos propios de la aplicación (base de datos, `JWT_SECRET`,
`APP_CREDENTIALS_KEY`, WhatsApp, correo, Cloudinary…) **no** viven en GitHub.
Están únicamente en `/opt/agendapro/api.env` dentro de la VM, con permisos
`600`, y el contenedor los lee con `env_file`. La plantilla completa de nombres
es `Desarrollo/deploy/api.env.example`.

### Visibilidad del paquete en GHCR

La imagen se publica en `ghcr.io/<owner>/<repo>/api`. Con un repositorio
público, la opción más simple es hacer el paquete **público** para que la VM lo
descargue sin credenciales. Si se prefiere mantenerlo privado, hay que crear un
token de solo lectura (`read:packages`) y hacer `docker login` en la VM; el
pipeline no lo hace por usted.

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
6. **Abrir 22, 80 y 443** en el NSG de Azure y en `ufw` (el bootstrap ya abre
   `ufw`; el NSG se configura en Azure).
7. **DNS**: apuntar el dominio de `API_DOMAIN` a la IP pública de la VM para que
   Caddy obtenga el certificado TLS.
8. **Opcional**: actualizar el rewrite de `Desarrollo/frontend/vercel.json`
   (`/api/:path*`) para que el frontend llame al nuevo API en lugar del proxy
   actual, cuando el equipo decida el corte.
9. **Opcional**: cuando el equipo decida publicar la imagen, verificar que el
   workflow `Deploy API` tenga permiso de escritura de paquetes (ya declarado en
   el YAML) y que el repositorio permita crear paquetes.

## Configuración única de la VM

1. Crear la VM y la base de datos siguiendo `Desarrollo/docs/despliegue-azure.md`.
2. Copiar `Desarrollo/deploy/bootstrap-vm.sh` a la VM y ejecutarlo una vez como
   root. Es idempotente: instala Docker y Compose, crea `/opt/agendapro`, añade
   swap de 1 GB, limita `ufw` a 22/80/443 y activa actualizaciones de seguridad.
3. Completar `/opt/agendapro/api.env` a partir de `api.env.example` y
   `/opt/agendapro/.env` con `API_IMAGE` y `API_DOMAIN`.
4. El primer despliegue puede hacerse con el workflow manual o con
   `./deploy.sh <tag>` una vez que exista una imagen en GHCR.

El pipeline copia `deploy.sh`, `docker-compose.prod.yml` y `Caddyfile` a
`/opt/agendapro/` en cada ejecución; no es necesario editarlos a mano en la VM.

## Despliegue y rollback

- **Automático**: al fusionar a `main`, la CI corre y, si termina en verde, el
  workflow `Deploy API` construye `Desarrollo/backend/Dockerfile.prod`, publica
  `sha-<corto>` y `latest` en GHCR, copia los archivos de despliegue, ejecuta
  `deploy.sh <tag>` y luego el smoke test.
- **Manual / rollback**: Actions → `Deploy API` → Run workflow, con
  `image_tag` igual a una etiqueta existente (por ejemplo una `sha-` anterior).
  Un `image_tag` vacío vuelve a construir desde el commit actual.
- **Rollback automático**: si el healthcheck tras el despliegue o el smoke test
  falla, la VM vuelve a la etiqueta anterior y el workflow termina en error.
- **Rollback manual en la VM**: `cd /opt/agendapro && ./deploy.sh --rollback`.

`deploy.sh` guarda la etiqueta sana actual en `state/current_tag` y la anterior
en `state/previous_tag`, y solo cambia `API_TAG` en `.env`.

## Evidencia para el curso («pruebas de despliegue»)

- Enlaces a las ejecuciones de CI y Deploy en la pestaña **Actions**.
- Artefactos `backend-reports` (pruebas + JaCoCo) y `playwright-report`.
- `smoke-report.json`, publicado como artefacto cuando el smoke test falla.
- Historial de etiquetas en GHCR (`sha-…` por commit desplegado).

## Supuestos y límites

- La versión de Node del frontend no está fijada en el repositorio (no hay
  `.nvmrc` ni `engines`); el pipeline usa Node 24, compatible con Angular 22 y
  pnpm 11.
- El smoke test es `Desarrollo/deploy/smoke-test.sh` y pertenece a la guía de
  despliegue en Azure. El pipeline lo invoca una sola vez con la firma
  `<api-base-url> <front-base-url> <report-path>`.
- Los workflows no pueden ejecutarse desde este entorno porque no se hace push;
  la validación local se limita a `actionlint`, `shellcheck`, `docker compose
  config` y la construcción/ejecución local de la imagen.
- Caddy no reescribe `Host` ni `X-Forwarded-Host`, en línea con
  `Desarrollo/docs/despliegue-dns.md` §4: la clínica viaja en `X-Clinic-Slug` y
  `Host` es el del proxy.
