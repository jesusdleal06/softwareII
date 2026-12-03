# Pruebas de extremo a extremo de AgendaPro

Desde la raíz, ejecuta [`./Desarrollo/e2e/run.sh`](run.sh) con Docker Compose,
pnpm y las dependencias de Playwright y Chromium instaladas. El script espera
el stack aislado, ejecuta `pnpm e2e` del [frontend](../frontend/package.json)
y desmonta el stack incluso si la prueba falla.

| Servicio | Puerto local |
| --- | --- |
| Frontend, con proxy a la API | 4291 |
| API | 8091 |
| PostgreSQL 17 en memoria | 5446 |
| Mailpit, interfaz y API local | 8025 |

El [Compose](docker-compose.yml) usa los perfiles `demo,e2e`, un emisor de
WhatsApp en memoria y Mailpit para los correos. **No actives el perfil
`e2e` en producción ni contra una base real.**

Los hosts `villadent.localhost:4291` y `demo.localhost:4291` sirven dos clínicas
distintas. Se pueden cambiar con `E2E_CLINIC_A_HOST` y `E2E_CLINIC_B_HOST`.
`APP_PLATFORM_DOMAIN=localhost` permite los orígenes locales; el enlace de
gestión se resuelve según la clínica en lugar de usar una base fija.

## Recuperación de contraseña (CP-RF15-12)

```sh
./Desarrollo/e2e/run.sh --grep CP-RF15-12 --project=chromium-desktop
```

La prueba lee el enlace de recuperación de una cuenta ficticia mediante la
API de Mailpit y lo abre en el host de la clínica A.

## Segundo stack sin Playwright

Desde la raíz, usa otro proyecto de Compose y puertos distintos para las
[pruebas de rendimiento](../perf/README.md) o [seguridad](../security/README.md):

```bash
export E2E_API_PORT=8092 E2E_DB_PORT=5447 E2E_WEB_PORT=4292 E2E_MAILPIT_PORT=8026
docker compose -f Desarrollo/e2e/docker-compose.yml -p villadent-perf up -d --build --wait
# Al terminar, elimina solo el stack de pruebas y sus volúmenes:
docker compose -f Desarrollo/e2e/docker-compose.yml -p villadent-perf down -v
```

El ejecutor de Playwright también admite estos puertos. Usa un
`COMPOSE_PROJECT_NAME` distinto si ejecutas suites en varios worktrees.
