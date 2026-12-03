# Tareas restantes — especificación para implementar una por una

> **Estado al 2026-12-03: documento histórico.** Las tareas que lista ya están en `main`: A11 (cada envío lee las credenciales de WhatsApp de su clínica con `GetClinicWhatsAppCredentialsUseCase#forClinic`), A14 (`V18__cleanup_legacy_clinic_hours.sql`) y A15 (en `application.properties` solo quedan los ajustes de plataforma `app.whatsapp.*`; el número, el token, las plantillas y el idioma viven cifrados en `credenciales_whatsapp`). Se conserva como registro de cómo se especificaron; no describe trabajo pendiente.

Complemento de [`saas-tareas-dev-a-backend.md`](saas-tareas-dev-a-backend.md) y [`saas-tareas-dev-b-frontend-integraciones.md`](saas-tareas-dev-b-frontend-integraciones.md). Aquellas listan las tareas A y B completas; este documento describe **solo lo que falta**: A11, A14, A15 y el ítem pendiente de la Tarea 0.

Estado de partida verificado el 2026-11-28 sobre `main` en `ecea8c6`: A1–A10, A12 y A13 están terminadas; A11 y A15 están a medias; A14 no existe; la Tarea 0 tiene D0 decidida y el contrato §6.0 sin acordar.

Reglas que valen para las cuatro:

- Cada tarea sale en su propia rama desde `origin/main` actualizado, con PR a `main`.
- Antes de crear una migración, toma la versión libre en `origin/main` (`ls Desarrollo/backend/src/main/resources/db/migration`). Hoy la última es `V17`.
- Prueba con el identificador del caso en `@DisplayName` antes del código (RED → GREEN).
- `./gradlew --offline check` en verde antes del PR, y la fila de control de cambios en el commit que cierra el alcance.
- Si el comportamiento que se pide no tiene caso en el plan, detente y avísalo en vez de elegir en silencio.

---

## 1. A11 — Puerto `WhatsAppCredentialsProvider` (§5.6)

### Qué falta exactamente

El caso de uso ya existe: `GetClinicWhatsAppCredentialsUseCase` con su servicio y caché en `modules/clinics/application/`, más `LegacyWhatsAppCredentialsMigrator`. Lo que no existe es el **puerto que la especificación nombra**, y ningún emisor consume credenciales por llamada: `modules/reminders/infrastructure/config/ReminderConfig.java:47-53` sigue inyectando `app.whatsapp.token`, `phone-number-id` y `template-name` fijos, y el emisor de verificación lee `app.whatsapp.verification-template-name`.

### Objetivo

Que cada envío de WhatsApp use las credenciales de **su** clínica, leídas por llamada, sin variables globales de por medio.

### Alcance por dueño

| Parte | Dueño | Archivos |
|---|---|---|
| Puerto y adaptador con caché | A | `modules/clinics/domain/ports/drivens/WhatsAppCredentialsProvider.java`, adaptador sobre la tabla de credenciales, invalidación al guardar (`UpdateClinicWhatsAppService`) |
| Contrato de paso de credenciales al emisor | A | record en `modules/clinics/domain` con `phoneNumberId`, `token`, `reminderTemplate`, `verificationTemplate`, `templateLanguage` |
| Emisores: recordatorio y verificación | B | `modules/reminders/infrastructure/whatsapp/**`, `modules/verification/infrastructure/whatsapp/**` |
| Cableado | A envía el PR del contrato; B lo consume | `ReminderConfig`, configuración de verificación |

### Pasos

1. Crear el puerto `WhatsAppCredentialsProvider` con un método `credentialsFor(clinicId)` que devuelva el record del contrato.
2. Implementar el adaptador sobre el repositorio de credenciales ya existente, reutilizando la caché de `GetClinicWhatsAppCredentialsService` y su invalidación.
3. Sustituir el uso de `app.whatsapp.*` en el cableado del emisor de recordatorios por una llamada al puerto con el `clinicId` del recordatorio.
4. Escribir la prueba unitaria del puerto (credenciales por clínica, caché e invalidación) y la de integración del envío con dos clínicas.
5. Acordar con B la adaptación del emisor de verificación; si no se acuerda, A11 queda cerrada solo en la mitad del recordatorio y así se registra.

### Criterios de aceptación

- `CP-RF14-10` en verde junto con B6: un recordatorio de la clínica B sale con el `phone-number-id` y la plantilla de B.
- Existe el puerto nombrado y ningún emisor de recordatorios lee `app.whatsapp.*`.
- El token nunca aparece en logs, respuestas ni mensajes de error.
- Si la clínica no tiene credenciales, el envío falla con un error de dominio claro y registra el fallo en el recordatorio, sin reintentar en bucle.

### Riesgo

`Risk: item 3`: cambia el contrato que consumen los emisores de B. Hasta que B adapte su emisor, la verificación sigue con variables globales; eso debe quedar escrito en el PR.

---

## 2. A14 — Migración de limpieza (§4.4)

### Dependencia bloqueante

**Solo cuando A4 y A9 estén desplegadas en producción**, no cuando estén en `main`. Antes de escribir la migración, confirma en el historial de despliegue del backend que la versión que contiene A4 y A9 se aplicó, y que la base de producción tiene la tabla `configuracion_clinica` con su horario.

### Qué falta exactamente

- `V7__clinic_working_hours.sql` metió la jornada de la clínica en `horarios_odontologo`: desactivó los sábados y añadió domingo 08:00–13:00 a cada odontólogo. Esa semántica ya no corresponde: la jornada vive en `horarios_clinica`.
- `citas_codigo_seq` sigue creándose en `V2` y leyéndose en `V10:99` y `V13:8`, aunque el código ya usa el contador por clínica.
- `shared/migration/ClinicWorkingHoursMigrationTest` sigue ejercitando la semántica vieja como comportamiento vivo.

### Objetivo

Dejar un esquema donde la jornada de la clínica se define **solo** por `configuracion_clinica`/`horarios_clinica`, y donde el código de cita se genera **solo** por clínica.

### Pasos

1. Crear `V18__cleanup_legacy_clinic_hours.sql` con la versión libre confirmada ese día.
2. Revisar las filas heredadas de `horarios_odontologo`. No se borran: se corrigen o se dejan tal cual, y la migración documenta en un comentario qué hizo y por qué. Si una fila contradice el horario de la clínica, la decisión de negocio es de ustedes; por defecto, no mover datos de odontólogos en una limpieza.
3. `DROP SEQUENCE IF EXISTS citas_codigo_seq;` solo después de confirmar con `grep` que ninguna migración posterior ni código la usa.
4. Reemplazar `ClinicWorkingHoursMigrationTest` por una prueba de la migración nueva: aplicarla sobre una base que ya tiene V7 y comprobar que el esquema queda coherente y que la secuencia desapareció.
5. Actualizar los comentarios de `V7` en la documentación (nunca editando la migración ya aplicada) y el README si menciona la secuencia.

### Criterios de aceptación

- `./gradlew --offline check` en verde, con la regresión completa que nombra el documento de tareas.
- `citas_codigo_seq` no existe tras la migración y ninguna consulta la referencia.
- La suite de horarios pasa usando solo `horarios_clinica`.
- La migración es idempotente en lo posible (`IF EXISTS`) y no borra filas de catálogo.

### Riesgo

`Risk: item 1`: altera datos persistidos y elimina un objeto de base. No es reversible sin respaldo: toma un respaldo verificado de la base antes de aplicarla en producción y deja el procedimiento de reversa en el PR.

---

## 3. A15 — Quitar las propiedades reemplazadas (§5.8)

### Qué falta exactamente

El README ya documenta roles, RLS, `APP_CREDENTIALS_KEY`, `app.platform.domain` y `spring.datasource.platform.*`. Faltan las eliminaciones:

| Propiedad | Dónde se lee hoy |
|---|---|
| `app.whatsapp.token`, `app.whatsapp.phone-number-id`, `app.whatsapp.template-name` | `ReminderConfig:47-53` |
| `app.whatsapp.verification-template-name` | emisor de verificación (archivo de B) |
| `app.cors.allowed-origin` | `shared/security/SecurityConfig:118` |
| `app.manage-link-base` | `ClinicManageLinkBaseProvider:33` |

### Objetivo

Que la configuración por clínica sea la única fuente de WhatsApp y CORS, sin propiedades globales que la contradigan.

### Pasos

1. Esperar a que A11 y B6 estén en `main`: mientras los emisores lean las variables globales, quitarlas rompe el envío.
2. Eliminar cada propiedad de `application.properties` y de los `@Value` que la leen.
3. `app.manage-link-base` merece decisión explícita: el README la mantiene para desarrollo y e2e. Si se conserva, se documenta como solo-desarrollo en la tabla de variables; si se elimina, el e2e debe tomar el host de la clínica.
4. Actualizar la tabla de variables del README y el `.env.example` si existe.
5. Comprobar arranque con la configuración mínima y que el contexto falla con un mensaje claro si falta algo obligatorio.

### Criterios de aceptación

- `grep` no encuentra ninguna de las propiedades eliminadas en `src/main`, `src/test`, `docker-compose`, despliegue ni e2e.
- El backend arranca y `./gradlew --offline check` pasa.
- `./run.sh` de e2e pasa con la configuración nueva.
- El README lista exactamente las variables que el código lee, ni una más.

### Riesgo

`Risk: item 5`: toca configuración de despliegue. Un valor faltante en el servidor de la API detiene el arranque. Coordina el cambio con el despliegue y ten a mano el valor anterior de cada variable.

---

## 4. Tarea 0 — Contrato §6.0 acordado

### Qué falta exactamente

El backend ya expone `GET /api/v1/public/clinic` y `GET|PUT /api/v1/clinic/settings` con la forma del §6.0. No hay acuerdo registrado, y el frontend sigue usando constantes compiladas (`frontend/src/app/core/config/clinic.ts`) en lugar del endpoint.

### Objetivo

Un documento corto, firmado por los dos, que fije qué campos consume el frontend y con qué nombres, para que ninguno de los dos cambie la forma por su cuenta.

### Pasos

1. Crear `saas-contrato-6.0.md` con el JSON de `GET /api/v1/public/clinic` y el de configuración, campo por campo, y quién produce cada uno.
2. Comparar el JSON real con lo que hoy usan las constantes del frontend y anotar cada diferencia.
3. Acordar las diferencias: o el backend las ajusta, o el frontend migra.
4. Registrar el acuerdo como ítem marcado en los dos documentos de tareas, con fecha.

### Criterios de aceptación

- El contrato coincide con la respuesta real del backend (verificado con una petición, no de memoria).
- El frontend obtiene marca y horario del endpoint, sin constantes duplicadas.
- Ambos documentos de tareas tienen el ítem marcado el mismo día.

### Riesgo

`Risk: none`: es documentación y coordinación; el cambio de código vive en las tareas B.

---

## Orden recomendado

1. **Contrato §6.0**, porque desbloquea a B y no depende de nadie más.
2. **Despliegue** del backend con A4 y A9.
3. **A11** con B6, antes que A15.
4. **A15**, cuando A11 y B6 estén en `main`.
5. **A14**, al final, con respaldo verificado y producción ya actualizada.
