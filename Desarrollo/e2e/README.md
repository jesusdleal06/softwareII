# Run Villadent end-to-end tests

From the repository root, run `./Desarrollo/e2e/run.sh` with Docker Compose,
pnpm, and the frontend's Playwright dependencies and Chromium installed.
The script waits for the isolated stack, runs the frontend's `e2e` script,
and tears down the stack even when tests fail.

| Service | Local port |
| --- | --- |
| Frontend (proxies `/api` to the E2E API) | 4291 |
| API | 8091 |
| PostgreSQL 17 (in-memory filesystem) | 5446 |
| Mailpit web UI and HTTP API (loopback only) | 8025 |

The API sends E2E mail via authenticated STARTTLS to `mailpit:1025` inside Compose.
A one-shot `smtp-certs` service generates a test certificate and a Java truststore
for this stack. The SMTP port is not published on the host. The `demo-mail`
service confirms the demo accounts through the real email verification endpoint
so existing login fixtures remain usable when a mailbox is present.

The stack is one Compose project but two clinic sites. The frontend derives the
clinic slug from `location.hostname` and sends it as `X-Clinic-Slug`, and every
`*.localhost` name resolves to `127.0.0.1` in the browsers Playwright drives, so
the same port serves both hosts:

| Site | Host | Clinic |
| --- | --- | --- |
| A | `villadent.localhost:4291` | `villadent`, clinic 1 |
| B | `demo.localhost:4291` | `demo`, created by `DemoClinicSeeder` |

The hosts are defaults of `E2E_CLINIC_A_HOST` and `E2E_CLINIC_B_HOST`, which the
runner exports to Playwright. The rest of the suite keeps using `E2E_BASE_URL`
(`http://localhost:4291`), whose host names no clinic and therefore gets the
default clinic. The multi-tenant case (CP-RF14-14) uses both hosts; the password
recovery case (CP-RF15-12) uses clinic A.

Because a page on a clinic host sends its own `Origin`, the API would answer
`403 Invalid CORS request`: its CORS list names `localhost`, `127.0.0.1` and,
when the platform domain is a loopback domain, `*.localhost`. The Compose file
therefore declares `APP_PLATFORM_DOMAIN: localhost` for this stack only; the
application properties keep their value. The manage link is still not per
clinic here: the Compose file sets `APP_MANAGE_LINK_BASE`, so the link in a
reminder always points at clinic A's host, which no case exercises with two
clinics.

The stack starts with the `demo,e2e` Spring profiles. The `e2e` profile
replaces WhatsApp delivery with an in-memory sender and enables unauthenticated
`POST /api/v1/e2e/appointments/{id}/manage-link` for active, future appointments.
`application-e2e.properties` sets `app.demo.clinic-slugs=villadent,demo`, so the
demo seeders fill both clinic sites this stack uses.
**Never enable the `e2e` profile in production or against a real database.**

## Password recovery (CP-RF15-12)

From the repository root:

```sh
./Desarrollo/e2e/run.sh --grep CP-RF15-12 --project=chromium-desktop
```

The test creates a fictitious staff account and reads its reset link through
Mailpit's HTTP API. The Compose stack points `APP_EMAIL_PASSWORD_RESET_URL` to
`/restablecer-contrasena` on the E2E frontend's clinic A origin. The runner
derives `E2E_MAILPIT_URL` from `E2E_MAILPIT_PORT` (default `8025`), and likewise
uses `E2E_WEB_PORT` and `E2E_API_PORT` for the frontend and API.

## Run a second stack without touching Playwright

From the repository root, start the performance stack in a separate Compose
project. The host port overrides also update the generated manage-link URL.

```bash
export E2E_API_PORT=8092 E2E_DB_PORT=5447 E2E_WEB_PORT=4292 E2E_MAILPIT_PORT=8026
docker compose -f Desarrollo/e2e/docker-compose.yml -p villadent-perf up -d --build --wait
# Run the checks in ../perf or ../security/zap from the repository root.
docker compose -f Desarrollo/e2e/docker-compose.yml -p villadent-perf down -v
```

The Playwright runner also accepts these port overrides. Set `COMPOSE_PROJECT_NAME`
too when running it alongside another checkout so setup and cleanup target only
its own Compose project. See the [performance runner](../perf/README.md).
