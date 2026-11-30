# Spec B — Identidad, datos maestros y correo

**Alcance:** backend completo, la administración de plataforma y el cliente de API. Nada de la interfaz del personal salvo lo que aquí se dice.
**Origen:** lista de 20 tareas del 29/11/2026, repartida con la spec A (`spec-mejoras-1-experiencia.md`).
**Regla de convivencia:** las listas de archivos de A y B son **disjuntas**. Los contratos de la sección 2 son lo único compartido y tienen orden.
**Rutas:** verificadas contra el árbol el 29/11/2026 con `find`. Si alguna no existe donde dice, el contrato es el **comportamiento y el número de línea** citados, no la ruta: detente y repórtalo antes de escribir fuera de la lista.

---

## 1. Archivos que te pertenecen

```
Desarrollo/backend/build.gradle
Desarrollo/backend/src/main/resources/application.properties
Desarrollo/backend/src/main/resources/db/migration/**          (todas las migraciones son tuyas)
Desarrollo/backend/src/main/java/**/modules/clinics/**
Desarrollo/backend/src/main/java/**/modules/users/**
Desarrollo/backend/src/main/java/**/modules/staff/**
Desarrollo/backend/src/main/java/**/modules/verification/**
Desarrollo/backend/src/main/java/**/modules/webhooks/**
Desarrollo/backend/src/main/java/**/modules/reminders/**
Desarrollo/backend/src/main/java/**/shared/security/SecurityConfig.java
Desarrollo/frontend/src/index.html
Desarrollo/frontend/src/app/app.ts
Desarrollo/frontend/src/app/features/platform/**
Desarrollo/frontend/src/app/core/api/clinic-api.ts
Desarrollo/frontend/src/app/core/api/api.types.ts
Documentacion/pruebas/**                                        (plan y tabla de control)
```

**No toques** `features/staff/**`, `features/public/**`, `shared/ui/**`, `clinic-branding.ts`, `slot-picker.ts`, `styles.css` ni `e2e/**`: son de la spec A.

**Regla de migraciones.** Eres el **único** que crea archivos en `db/migration`. Hoy la última es `V18__cleanup_legacy_clinic_hours.sql`; antes de cada commit comprueba con `ls` sobre `origin/main` que el número siga libre, porque A también trabaja sobre la misma rama de integración.

---

## 2. Contratos con la spec A

A está bloqueada esperando tres cosas tuyas. Entrégalas **antes de empezar lo grande**:

| Entregable | Para qué tarea de A | Criterio de terminado |
|---|---|---|
| `PUT /api/v1/clinic/settings/logo` (multipart, 5 MiB, JPEG/PNG/WebP) | 1 | Responde con la URL y la guarda en la columna que ya existe |
| Columnas y API de los colores adicionales | 7 | `GET /api/v1/clinic/settings` las devuelve |
| `favicon` en la respuesta de marca | — | Lo consume A sin cambios de su parte |

**Aviso importante sobre la tarea 1:** no hace falta columna nueva. El logo subido se puede guardar en `logo_url`, que ya existe (`V10__clinics.sql:35-36`), reutilizando el camino de la foto del odontólogo: `DentistProfileController.java:47-53` → `DentistProfileService.java:46,62-72` → `CloudinaryImageStorage.java:19`. Los límites multipart ya están en `application.properties:45-46`.

---

## 3. Tareas, en orden de ataque

### Fase 0 — Desbloquear a A (hazlo primero, es poco)

**Subida del logo.** Endpoint multipart en `ClinicSettingsController`, servicio con las validaciones que ya existen (5 MiB, tipos por bytes mágicos) y uso del mismo almacenamiento. Sin columna nueva.

**Colores corporativos.** Ver la tarea 7 más abajo: la parte de esquema y API es tuya; la de pantalla es de A.

### Fase 1 — Catálogos: zona horaria y código de país (tarea 4) — AUSENTE

**Hoy.** Las dos columnas existen con valores por defecto (`clinicas.zona_horaria`, `codigo_pais`, `V10__clinics.sql:8-9`), pero se validan, no se catalogan: `ZoneId.of` y la expresión `^\+?\d{1,4}$` (`UpdateClinicSettingsService.java:165-175`, `ProvisionClinicService.java:86-100`). En el alta de plataforma son texto libre (`clinic-create-form.ts:200-216`). **No existe ninguna tabla de catálogo** en las migraciones.

**Propuesta.** Migración con catálogo de zonas horarias y de países con prefijo, sembrado; el alta pasa a `select` (el `SelectField` ya existe y no se usa aquí, `shared/ui/field.ts:167-212`); validación contra el catálogo en lugar de contra una expresión regular.

**Decisión que exige.** Fuente del catálogo: lista curada a mano o volcado del sistema. La curada se mantiene fácil pero envejece; el volcado es fiel pero pesa más en la base.

**Plan.** Caso nuevo: zona horaria inválida rechazada por el catálogo, y el mensaje exacto.

### Fase 2 — Correo saliente y buzón de la clínica (tarea 13) — AUSENTE, y es la más grande

**Hoy.** No hay **ninguna** dependencia de correo (`build.gradle:20-40`) ni una sola referencia a envío de correo en el backend. Las credenciales de WhatsApp son la plantilla a imitar: filas por clínica (`credenciales_whatsapp`, `V10__clinics.sql:44-54`), token cifrado con AES-GCM y clave `APP_CREDENTIALS_KEY` (`AesGcmCredentialCipher.java:24`), servicios de guardado y lectura (`SaveClinicWhatsAppCredentialsService.java:49`), pantalla de plataforma (`clinic-whatsapp-form.ts:100-180`). Los recordatorios salen por el puerto `ReminderSender` (`ReminderSender.java:5`) con una sola implementación (`WhatsAppReminderSender.java:37`, cableada en `ReminderConfig.java:43-48`).

**Esto no es una tarea, es una capacidad.** Propuesta por fases, cada una con valor propio:

1. **Transporte.** `spring-boot-starter-mail` y un `EmailSender`; segunda implementación de `ReminderSender` para correo. El puerto ya está pensado para esto: no hay que rediseñar los recordatorios.
2. **Credenciales.** Tabla hermana de `credenciales_whatsapp` para el buzón de cada clínica, con el mismo cifrado y la misma pantalla de plataforma. **Contraseña de aplicación SMTP, nunca la del usuario.**
3. **Alta.** Campo de correo en la creación de la clínica (`CreateClinicRequest.java:9-36` hoy no lo tiene) y su verificación, que es la tarea 14.
4. **2FA.** No es del buzón: es un segundo factor en el inicio de sesión del personal. Merece su propio caso y su propia pantalla.
5. **Política.** Decidir si el correo sustituye al WhatsApp o convive con él, y con qué plantilla.

**Decisiones que exige.** Sustituir o acompañar al WhatsApp; SMTP con contraseña de aplicación o API de un proveedor; buzón por clínica o uno de plataforma; dónde se cifra el secreto; quién activa el 2FA y si es obligatorio.

**Riesgo.** Es la tarea más grande del reparto y toca el único canal que hoy funciona. **Hazla en fases y no la mezcles con nada más.**

### Fase 3 — Verificación de correos (tarea 14) — AUSENTE

**Hoy.** Las cuentas nacen activas: `RegisterStaffService.java:40`, `RegisterUserService.java:31`, y el primer auxiliar en `ProvisionClinicService.java:61`. El correo es único por clínica (`V11__tenant_columns.sql:24-25`) y el inicio de sesión solo comprueba contraseña (`LoginService.java`). **Hoy un correo inventado crea una cuenta que puede entrar.**

**Propuesta.** Token de un solo uso con caducidad, siguiendo el patrón que ya existe para teléfonos (`tokens_verificacion`, `VerificationToken.java:11`). Estado en la cuenta y decisión de qué puede hacer mientras no esté verificada.

**Decisiones que exige.** Si una cuenta sin verificar no entra o entra limitada; quién reenvía; si el administrador de plataforma del arranque (`BootstrapAdminRunner.java:44-89`) y el primer auxiliar quedan exentos; caducidad del token.

**Dependencia.** Sin la fase 2 no existe. Va después, no en paralelo.

### Fase 4 — Freno a la automatización (tarea 0) — PARCIAL

**Hoy.** El teléfono ya se prueba con OTP por WhatsApp: códigos de 5 minutos y 3 intentos, token de un solo uso de 15 minutos, y límites de 3 solicitudes por teléfono y 10 por IP cada hora (`RequestVerificationCodeService.java:60-68`). El único webhook es el receptor de eventos de Meta, que verifica HMAC pero **no escribe nada** (`WhatsAppWebhookService.java:10-12,38`).

**Brecha real.** Los dos puntos de entrada más expuestos —`POST /api/v1/public/appointments` y la consulta de disponibilidad— **no tienen límite propio ni captcha**.

**Propuesta.** Separar dos problemas que la tarea mezcla: (a) prueba de posesión del número, que ya existe; (b) freno a bots, que no existe y **no se resuelve con un webhook**. Para (b), límite por IP y por huella en el alta y en la disponibilidad, con el mecanismo que ya usa la verificación. Persistir el estado de entrega que Meta envía es trabajo aparte y pequeño, si se quiere.

**Decisión que exige.** Qué significa «webhook» aquí: estado de entrega de Meta o proveedor externo de validación de números.

**Plan.** Caso nuevo de límite por IP en el alta; mensaje exacto del rechazo.

### Fase 5 — Favicon por clínica (tarea 17) — AUSENTE

**Hoy.** Es estático y siempre el mismo (`index.html:36-38`, archivos en `public/brand/`). Nada inyecta `<link rel="icon">` desde el código y el alta de clínica no pide logo ni icono.

**Propuesta.** Persistir la referencia, inyectar el `<link rel="icon">` al cargar la marca de la clínica y dejar el actual como respaldo.

**Decisión que exige.** ¿Se sube un icono aparte o se deriva del logo? Derivarlo exige redimensionar en el servidor; subirlo aparte es más explícito y más pantalla.

### Fase 6 — Colores corporativos, parte de esquema (tarea 7) — PARCIAL

**Hoy.** Un solo color por clínica, `configuracion_clinica.color_primario VARCHAR(7)` con restricción `^#[0-9a-fA-F]{6}$` (`V10__clinics.sql:37`).

**Tu parte.** Decidir con A cuántos tokens hacen falta, crear las columnas y exponerlas. **La pantalla y el filtro de contraste son de A.**

**Riesgo.** Más tokens es más superficie para romper el contraste AA que hoy se verifica (`clinic-branding.ts:99-108`).

---

## 4. Tareas que solo hay que cerrar (sin código)

**9 — ¿La auxiliar puede modificar procedimientos y personal?** No es una pregunta abierta: `Desarrollo/backend/docs/development-prompt.md:183` y `:185` establecen que el catálogo —odontólogos, horarios, procedimientos y usuarios— pertenece a `AUXILIAR`, y el README repite la matriz de 403. El código lo cumple (`SecurityConfig.java:188-193`). **Lo que falta no es código: es una prueba que verifique la coherencia entre documento y código.** Recomiendo un caso de integración que recorra la matriz de permisos por rol y endpoint, en lugar de reabrir la decisión.

---

## 5. Responsabilidades de proceso

Como eres dueño de `Documentacion/pruebas/**`:

1. **Nadie más escribe en el plan ni en la tabla de control.** A te pasa el cambio y tú registras la fila, para que el `.docx` no tenga dos autores peleando por el mismo archivo binario.
2. **Cada tarea con cambio observable exige caso nuevo y fila de control:** 0, 4, 13, 14 y 17. La 7 también, en cuanto se decida cuántos tokens.
3. **Numeración Flyway:** eres el único que la toca. Antes de commitear, `ls` sobre `origin/main`.
4. **El informe** (`docs/informe-saas-multiclinica.md`) se actualiza al cerrar cada fase, no al final.
