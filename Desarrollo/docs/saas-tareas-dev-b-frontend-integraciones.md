# Tareas — Desarrollador B: frontend, integraciones (WhatsApp, reportes), infraestructura y E2E

Especificación: [`saas-multi-tenant-spec.md`](saas-multi-tenant-spec.md). Lee la especificación completa antes de empezar; cada tarea cita sus secciones (§).
Contraparte: [`saas-tareas-dev-a-backend.md`](saas-tareas-dev-a-backend.md).
Estado de este documento: reescrito el 2026-11-28 contra `main` @ `ecb3c36`, con el backend de A verificado y en verde. No es una lista de deseos: cada ruta, comando y caso que aparece aquí fue comprobado en el repositorio.

Convención de rutas: si una ruta no empieza por `Desarrollo/`, es relativa a `Desarrollo/frontend/src/app` cuando es un `.ts` de la app, a `Desarrollo/frontend` para `index.html` y `vercel.json`, y a `Desarrollo/backend` para lo demás.

## 0. Estado de partida (verificado, no supuesto)

**Backend de A — 11 cerradas, 3 parciales, 1 sin empezar. `./gradlew check` en verde (95 clases de test, cobertura JaCoCo cumplida).**

Ya están y B puede usarlas:

- `GET /api/v1/public/clinic` con 404 `clinic_not_found`, resuelto por `X-Clinic-Slug` o host (A3).
- `GET|PUT /api/v1/clinic/settings` (A12).
- `GET|POST /api/v1/platform/clinics`, `PATCH /{id}`, `PUT /{id}/whatsapp` sin devolver el token (A12).
- Login por `(clínica, correo)`, JWT con `clinicId` e issuer `agendapro`, `/api/v1/platform/**` → `PLATAFORMA` (A7).
- Clínica `demo` sembrada con personal y credenciales falsas (A13).

Huecos de A que afectan a B, con nombre y apellido:

| Hueco | Dónde | Bloquea |
|---|---|---|
| No existe el puerto `WhatsAppCredentialsProvider`; el contrato real es `GetClinicWhatsAppCredentialsService` | `modules/clinics/.../GetClinicWhatsAppCredentialsService.java:19-47` | B6, B8 |
| `PATCH /platform/clinics/{id}` y `PUT /{id}/whatsapp` no tienen ni un test | `PlatformClinicController.java:53,66` | B11 |
| El webhook no existe: cero controladores, cero `X-Hub-Signature`, cero `hub.challenge` | — | B8 |
| `Schedule.validate` tiene los horarios de Villadent incrustados en el mensaje de error | `Schedule.java:13-14` | B2 (mensaje visible) |
| `@TenantId` falta en `UserJpaEntity`; `correo` conserva `unique = true` que V11 eliminó | `UserJpaEntity.java:25,34-35` | nada de B, pero es riesgo de aislamiento |
| A14 sin empezar: `citas_codigo_seq` sigue existiendo y las filas de horario de V7 siguen en `horarios_odontologo` | `db/migration/V2__appointment_booking.sql:4`, `V13__clinic_appointment_counter.sql:8`, `V7__clinic_working_hours.sql:9-27` | nada de B; la limpieza tendrá que ser otra migración, porque V17 ya lo ocupa `clinic_domain_release` |

**Frontend — cero de B1–B4.** No hay `core/clinic/`, ni interceptor, ni `provideAppInitializer`, ni claves `agendapro-*`; `logo.ts:24,29,36` apunta a los PNG de Villadent y `index.html:4-5` tiene el título y la descripción de Villadent. El cuello de botella está de este lado.

**Nota al reincorporar `main` (29/11).** Mientras B implementaba, A integró V17 (`clinic_domain_release`), `ReservedHosts`, CORS por dominios verificados, el rechazo de rutas de logo con caracteres de control y la decisión D0: se mantiene el diseño saliente de verificación por WhatsApp, la rama local se descarta y V9 no se edita. Este trabajo se repite sobre esa base. De las peticiones de §3 siguen abiertas P2, P6 y P8–P12; P9 se comprobó contra el código nuevo al reincorporar y `TenantResolutionFilter` sigue sin eximir la ruta del webhook. P7 y P8 no se pudieron comprobar contra esa base dentro de esta sesión: quedan como están escritas, para contrastarlas en la revisión.

## 1. Reglas que no cambian

- **No creas migraciones Flyway.** La última es `V16__clinic_whatsapp.sql`. Si necesitas una columna, se la pides a A.
- **Archivos tuyos, con rutas reales:**
  - todo `Desarrollo/frontend/**` (incluye `frontend/e2e/**`) y `frontend/vercel.json`
  - `Desarrollo/e2e/**`
  - `modules/reminders/infrastructure/whatsapp/**` y `modules/verification/infrastructure/whatsapp/**`
  - el controlador del webhook de WhatsApp, **en un paquete nuevo** (`modules/webhooks/**`)
  - `backend/src/main/resources/templates/appointment-report.html` y `HtmlReportPdfRenderer.java`
- **Archivos de A:** `db/migration/**`, `modules/clinics/**`, `shared/tenancy/**`, `shared/security/**` (incluye `SecurityConfig`), `application.properties`, entidades y adaptadores de persistencia, `modules/reminders/domain/**` y `ReminderScheduler`.
- **Ramas:** una tarea, una rama `feat/saas-<tarea>` desde `origin/main` actualizado, un PR a `main`. **No apiles PRs de B**: mergea la anterior antes de abrir la siguiente; el orden de las olas ya evita que dos ramas toquen el mismo archivo.
- **Suites antes de cada PR:** `pnpm test --watch=false && pnpm build && pnpm verify:csp`; `./gradlew check` si tocaste backend; `Desarrollo/e2e/run.sh` para los casos E2E.
- **TDD:** la prueba primero, con el ID del caso en el nombre (`it('CP-RF14-14: …')`, `@DisplayName("CP-RF14-11: …")`) **y en el nivel que asigna la columna `Nivel` del plan** (U unitaria, I integración, E2E, M manual). No inventes el nivel: léelo en el plan de pruebas.

## 2. Regla de conflicto

Un archivo, un dueño, un carril. Dos ramas de B **nunca** deben estar abiertas sobre estos archivos:

| Archivo | Lo toca |
|---|---|
| `frontend/src/index.html` | B3 (script en línea), B4 (título y meta) → B3 primero, B4 rebasa sobre B3 |
| `frontend/vercel.json` | B3 (hashes del CSP); B4 no lo toca, `img-src` ya permite `res.cloudinary.com` |
| `frontend/src/app/app.config.ts` | B1 (inicializador + interceptor), B7 (guards de sesión) → B1 primero |
| `frontend/src/app/core/services/app-store.service.ts` | B3 (clave `agendapro-session:{slug}`), B7 (login y 403) → B3 primero |
| `frontend/src/app/shared/ui/public-header.ts` | B2 (WhatsApp calculado), B4 (logo) → B2 primero |
| `frontend/e2e/support/ui.ts` | B3 (clave de sesión), B12 (dos hosts) → B3 primero |
| `application.properties` / `application-e2e.properties` | **solo A**; si necesitas un valor, se lo pides |

Si una tarea necesita un archivo fuera de sus superficies, no lo edites: pide el cambio a A y sigue con la tarea siguiente.

## 3. Peticiones a A (van antes de empezar B6, B8, B11, B12)

| # | Qué se necesita | Bloquea |
|---|---|---|
| P1 | Contrato definitivo de credenciales: ¿puerto `WhatsAppCredentialsProvider` o el servicio actual? Y si la plantilla y el idioma son por clínica, dónde se guardan (columna), porque `credenciales_whatsapp` no los tiene | B6 |
| P2 | Payload y pruebas de `PATCH /platform/clinics/{id}` y `PUT /{id}/whatsapp` (campos exactos, qué devuelve) | B11 |
| P3 | Matcher del webhook en `SecurityConfig` (ruta anónima) o que A cree el controlador vacío; el archivo es de A | B8 |
| P4 | Confirmar que `app.manage-link-base` queda sin definir en producción: mientras exista, pisa el host de la clínica (`ClinicManageLinkBaseProvider.java:31-41`) y CP-RF14-14 exige enlaces por host. B quita la variable del compose (`Desarrollo/e2e/docker-compose.yml`), porque el archivo es suyo | B12 |
| P5 | Decidir si el reporte lleva color por clínica. §5.7 solo pide `clinicName` y `logoUrl`, y la plantilla tiene los colores de Villadent incrustados en `:16-33`: si no se decide, la segunda clínica sale con la marca de Villadent | B5 |
| P6 | `@TenantId` en `UserJpaEntity` y quitar el `unique = true` de `correo`; más un test que falle si una entidad con `id_clinica` no lo tiene | nada de B, es deuda de A6 |

## 4. Tareas, en orden de ejecución

### Ola 1 — base multi-clínica del frontend (secuencial, mismo carril)

Sin esto, ninguna otra tarea de frontend tiene dónde apoyarse.

| ID | Tarea y alcance | Superficies | Hecho cuando | Pruebas |
|---|---|---|---|---|
| **B1** | `core/clinic/clinic-config.service.ts` con `provideAppInitializer`, señal `clinic()`, ruta y página «Clínica no encontrada» para el 404, e interceptor `X-Clinic-Slug` derivado de `location.hostname` | `core/clinic/**`, `app.config.ts`, `app.routes.ts`, `core/api/clinic-api.ts` | la app arranca con `clinic()` cargada; un 404 muestra la página; toda llamada sale con `X-Clinic-Slug` | unitarias del servicio y del interceptor, más una de la ruta 404 |
| **B2** | Sustituir `CLINIC` y `shiftsForDay`/`shiftsForDate` de `core/config/clinic.ts:5,41,46` por lo cargado | `core/config/clinic.ts`, `core/domain/availability.ts`, `shared/ui/whatsapp-bubble.ts`, `shared/ui/public-header.ts`, `features/public/components/booking-flow.ts`, `features/staff/components/day-agenda.ts`, `features/public/pages/landing-page.ts` | las specs actuales siguen verdes con los datos de Villadent | specs nuevas de `public-header` y del horario: **hoy no tienen ninguna** |
| **B3** | Claves `agendapro-theme` y `agendapro-session:{slug}`, lectura única de las antiguas y borrado | `src/index.html:16-28`, `shared/browser/theme.ts:13`, `core/services/app-store.service.ts:19`, `shared/testing/session.ts:4`, `frontend/e2e/support/ui.ts:36`, `vercel.json` (hashes) | la sesión de una clínica no se mezcla con la de otra pestaña en otra clínica | specs de `theme` y `app-store`; la clave nueva aparece en el soporte E2E |
| **B4** | Marca: color primario como variable CSS respaldada por los tokens de Tailwind 4, `logoUrl`/`logoDarkUrl` con respaldo neutro, título y meta neutros | `styles.css` (`@theme inline` en `:59`), `shared/ui/logo.ts:21,24,29,36`, `src/index.html:4-5`, servicios `Title`/`Meta` | ningún texto ni imagen de Villadent queda incrustado en el código | `logo.spec.ts`, `design-tokens.spec.ts`, CP-RNF02-02 (`e2e/rnf02-accessibility.spec.ts`) y CP-RNF01-02 (`rnf01-compatibility.spec.ts`, `webkit.sh`) |

Trampas de la ola 1:

- `pnpm verify:csp --update` hashea los `<script>` en línea del **build** (`scripts/check-csp-hash.mjs:19-22`): corre `pnpm build` antes o el hash sale del `dist` viejo. El `--update` reescribe `vercel.json`.
- `img-src` **ya** permite `https://res.cloudinary.com` (`vercel.json:8`): no reabras ese punto.
- `privacy-page.ts` **no existe** en el repositorio (cero coincidencias de `privac` en `frontend/src`). El §6.1 lo menciona porque asume una página que hay que crear; si la creas, es tarea propia dentro de B2 y no un reemplazo de constantes.
- `app.routes.ts` no tiene ruta comodín: la página «Clínica no encontrada» necesita su ruta explícita.
- No hay `environment.ts`: las URLs son relativas y las resuelve `proxy.conf.mjs` (dev) y `vercel.json` (producción). No introduzcas un archivo de entorno solo para el slug.

### Ola 2 — funciones por clínica (superficies disjuntas, el orden es por valor)

| ID | Tarea y alcance | Superficies | Hecho cuando | Pruebas |
|---|---|---|---|---|
| **B7** | Login y sesión por clínica: el login va al host de la clínica, la sesión vive bajo `agendapro-session:{slug}` y un 403 por clínica distinta cierra la sesión | `core/services/app-store.service.ts`, `features/staff/pages/login-page.ts`, `features/staff/components/login-form.ts`, `core/guards/staff-access.ts` | entrar en el host A no da sesión en el host B; el 403 deja de dar acceso | spec de `app-store` y de `staff-access` |
| **B10** | Pantalla «Configuración de la clínica» (AUXILIAR) contra `GET|PUT /api/v1/clinic/settings` | `features/staff/**` (ruta propia) | un auxiliar edita identidad, contacto, horario, recordatorios, marca y texto de privacidad y se guarda | specs de componente |
| **B11** | Pantallas de plataforma: lista, alta con su primer auxiliar, activar/desactivar, dominio propio y credenciales de WhatsApp (el token nunca se vuelve a mostrar) | `features/platform/**` (ruta nueva, rol `PLATAFORMA`) | crear una clínica y entrar con su auxiliar; el token no reaparece tras guardar | specs de componente, **y P2 resuelto antes** |
| **B5** | Reporte: `clinicName` y `logoUrl` en la plantilla y en el renderer | `backend/src/main/resources/templates/appointment-report.html`, `HtmlReportPdfRenderer.java` | el PDF de la clínica B lleva su nombre y su logo | prueba del renderer; **P5 resuelto antes** |

Trampas de la ola 2:

- B5 es la única tarea de backend de la ola: puede ir mientras el frontend espera una decisión, porque no comparte archivo con nadie.
- B11 se construye sobre dos endpoints que **nadie probó todavía** (`PATCH /{id}`, `PUT /{id}/whatsapp`). Si P2 no llega, escribe la prueba del endpoint con A y no adivines el payload.
- El §6.3 pide la ruta de plataforma con rol `PLATAFORMA`: usa el `roleGuard` existente, no crees un segundo mecanismo de autorización en el cliente.

### Ola 3 — integraciones externas y entrega

| ID | Tarea y alcance | Superficies | Hecho cuando | Pruebas |
|---|---|---|---|---|
| **B6** | Emisores de WhatsApp que lean las credenciales **en cada llamada** y usen la plantilla y el idioma de la clínica; incluye el emisor de verificación según D0 | `modules/reminders/infrastructure/whatsapp/**`, `modules/verification/infrastructure/whatsapp/**` | el recordatorio de la clínica B sale con su `phone_number_id` y su plantilla | CP-RF14-10, nivel **I**; A ya cubre el scheduler en `ReminderSchedulerClinicIntegrationTest:73`, tú cubres el envío |
| **B8** | Webhook: firma con el app secret de la plataforma, clínica por `metadata.phone_number_id`, 200 sin efecto si el id es desconocido | `modules/webhooks/**` (nuevo) | el número desconocido devuelve 200 y no toca nada | CP-RF14-11, nivel **I** (hoy no existe) |
| **B9** | Infraestructura: dominio comodín y dominios propios en Vercel, `X-Forwarded-Host` confiable solo desde el proxy y configuración DNS documentada en `Desarrollo/docs/despliegue-dns.md` | `frontend/vercel.json`, documentación nueva | un dominio propio sirve la clínica correcta y el documento existe | sin caso en el plan: verificación manual registrada en el documento |
| **B12** | E2E de dos clínicas con nombre, logo y color propios, y citas aisladas | `Desarrollo/e2e/**` (incluye `docker-compose.yml`), `frontend/e2e/**` | el caso pasa con dos hosts distintos | CP-RF14-14, nivel **E2E** |
| **B13** | Embedded Signup de Meta (fase 4 por D3) | `features/platform/**` | solo cuando plataforma esté en producción | — |

Trampas de la ola 3:

- **El arnés E2E no puede hacer CP-RF14-14 hoy**: `e2e/run.sh:29-30` levanta un compose de un solo origen (`localhost:4291`) y `playwright.config.ts:6` tiene un único `baseURL`. `e2e/README.md:22-31` solo documenta overrides de **puertos** para la pila de rendimiento, y avisa que el runner de Playwright sigue usando los puertos por defecto: hoy no hay forma documentada de servir dos hosts. Como el slug sale de `location.hostname`, B12 incluye montar el enrutamiento por host.
- `docker-compose.yml` fija `APP_MANAGE_LINK_BASE`, que **pisa** el host de la clínica: sin quitarlo, el caso pasaría mostrando enlaces a `localhost`.
- `core/guards/staff-access.ts` concentra los guards existentes (`authGuard`, `roleGuard`): la lógica nueva va ahí, no en un segundo guard paralelo.
- B8 necesita P3: `SecurityConfig` es de A y la ruta debe ser anónima.
- B9 va después de B3/B4 porque `vercel.json` es el mismo archivo.

## 5. Orden recomendado

B1 → B2 → B3 → B4 → B7 → B10 → B11 → (B5 cuando llegue P5) → B6 → B8 → B9 → B12 → B13.

Regla: si una tarea espera una respuesta de A, no abras su rama; sigue con la siguiente de la misma ola que tenga superficies libres (B5 y B10 nunca chocan con nada).

## 6. Puntos de sincronización con A

1. **Al terminar A3** — ya ocurrió: no hay mock, B1 se escribe contra el endpoint real.
2. **Al terminar A7** — ya ocurrió: B7 puede empezar después de B3.
3. **Al responder P1 y P3** — B6 y B8.
4. **Al responder P2** — B11.
5. **Al responder P4** — B12.
6. **Al responder P5** — B5.

## 7. Trazabilidad de los casos de RF14

- **Cubiertos por A:** 01, 02, 03, 04, 05, 06, 07, 08, 09, 10 (parte del scheduler), 12, 13, 15, 16, 17.
- **Tuyos:** **CP-RF14-11** (B8, hoy sin prueba) y **CP-RF14-14** (B12, nivel E2E). **CP-RF14-10 se cierra entre los dos**: A puso el scheduler, tú el envío con el número y la plantilla de la clínica.
- **Pendiente de QA:** `ExplicitPoolsIntegrationTest.java:130` cita `CP-RF14-18`, que no existe en el plan (el plan llega a CP-RF14-17). No lo copies; repórtalo.
