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
default clinic; only `e2e/rf14-multitenant.spec.ts` (CP-RF14-14) navigates by
clinic host.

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
**Never enable the `e2e` profile in production or against a real database.**

## Run a second stack without touching Playwright

From the repository root, start the performance stack in a separate Compose
project. The host port overrides also update the generated manage-link URL.

```bash
export E2E_API_PORT=8092 E2E_DB_PORT=5447 E2E_WEB_PORT=4292
docker compose -f Desarrollo/e2e/docker-compose.yml -p villadent-perf up -d --build --wait
# Run the checks in ../perf or ../security/zap from the repository root.
docker compose -f Desarrollo/e2e/docker-compose.yml -p villadent-perf down -v
```

Use these overrides for manual Compose invocations, not the Playwright runner,
which continues to target the default ports. See the [performance runner](../perf/README.md).
