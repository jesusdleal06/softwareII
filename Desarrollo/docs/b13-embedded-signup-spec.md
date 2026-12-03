# Especificación técnica: Embedded Signup de Meta (B13)

| Campo | Valor |
| --- | --- |
| Estado | Implementado en `main` (PR #77, migración `V29__whatsapp_embedded_signup.sql`, control de cambios 1.75). Queda pendiente la parte administrativa de Meta (verificación del negocio, App Review, D10) y la prueba manual `CP-RF14-33`. |
| Fecha | 2026-12-02 |
| Base | `origin/main` @ `2e13090` |
| Documentos relacionados | `saas-multi-tenant-spec.md` (AD3, AD6, §5.6, §6, §7), `saas-tareas-dev-b-frontend-integraciones.md` (B11, B13), `meta-tech-provider-guia.md` |
| Historias | B13 "Embedded Signup de Meta (fase 4 por D3)" |

Este documento especifica cómo cada clínica conecta su propia cuenta de WhatsApp Business (WABA) y su número mediante el Embedded Signup de Meta, operando la plataforma como Tech Provider. Se escribió antes de implementar y definió el contrato que la implementación cumple. Donde este documento y el código difieran, manda el código (por ejemplo, el estado `sin_conexion` no se almacena: la ausencia de fila en `credenciales_whatsapp` representa «sin conexión»).

Todas las referencias a documentación de Meta fueron consultadas el **2026-12-02** y se citan con su URL. Lo que no pudo verificarse se marca explícitamente como **supuesto** o **decisión abierta**.

---

## 1. Marco del producto (S1)

El producto ya no es "Villadent": es un SaaS de agendamiento odontológico multi-clínica. Villadent es la primera clínica (tenant), no el producto. En palabras del usuario:

> «recuerde ya no es Villadent como tal, recuerde que ahora estamos sobre un SaaS»

Consecuencias para WhatsApp:

1. Cada clínica debe enviar recordatorios **desde su propio número**. Un número compartido de la plataforma haría que el paciente reciba mensajes de un remitente que no reconoce, y mezclaría precios, calidad y bloqueos de Meta entre clínicas. Es la justificación ya registrada en AD6 de `saas-multi-tenant-spec.md`.
2. La plataforma se registra **una sola vez** ante Meta como **Tech Provider**: una app de Meta, un portafolio de negocio verificado, un webhook. Cada clínica conecta después su propia WABA y su número. El cliente sigue siendo dueño de sus activos y conserva acceso total a su WhatsApp Manager ([Meta, Embedded Signup overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/), consultado el 2026-12-02).
3. La ruta manual actual (el administrador de plataforma escribe `phone_number_id`, número de negocio y token) **se conserva como respaldo** y como camino de pruebas mientras la app de Meta no esté aprobada. B13 agrega la ruta automática; no elimina la manual.

Alcance de B13: la conexión (onboarding) del WhatsApp de una clínica y el ciclo de vida básico de esa conexión (estado, desconexión por parte de Meta, reconexión). Quedan fuera la creación y aprobación automática de plantillas, la facturación dentro de nuestro producto y la migración de credenciales manuales existentes (ver §11).

## 2. Puntos de entrada en la interfaz (S2)

### 2.1 Por qué no basta con "un botón en el panel de plataforma"

La pregunta del usuario fue:

> «pues la idea sería que al crear la clínica desde nuestra interfaz se pudiera gestionar eso, no?, meta no ofrece una API para eso o como procedemos?»

No existe una API de Meta que conecte una WABA "en nombre de" la clínica sin intervención humana: el Embedded Signup es una ventana de autenticación y autorización en la que **una persona con acceso al negocio de la clínica** inicia sesión con sus credenciales de Facebook/Meta, acepta los términos, elige o crea su portafolio de negocio y su cuenta de WhatsApp, verifica el número y acepta el nombre visible. El socio solo recibe al final el `waba_id`, el `phone_number_id` y un código canjeable por un token ([Meta, Embedded Signup overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/), consultado el 2026-12-02).

Por eso el diseño no es "el operador de plataforma conecta la clínica", sino "**alguien de la clínica completa el flujo en su propio navegador**". El operador de plataforma puede iniciar y acompañar el flujo, pero no puede sustituir la autenticación de Meta.

### 2.2 Opciones de entrada

| Opción | Quién la usa | Ventaja | Costo / riesgo |
| --- | --- | --- | --- |
| **A. Onboarding de la clínica** | El primer `AUXILIAR` de la clínica, después de aceptar la invitación | La persona correcta (dueña del número) está presente; el flujo ocurre una vez y queda asociado a la clínica; no hay que compartir enlaces | Requiere que la clínica tenga el teléfono a mano y acceso a su Facebook/Meta Business |
| **B. Panel de plataforma** | `PLATAFORMA` al crear o administrar una clínica | El operador acompaña la puesta en marcha; útil cuando la clínica no sabe hacerlo sola | El operador necesita las credenciales de Meta de la clínica (mala práctica) o debe hacer una videollamada; el token queda asociado a la sesión del operador |
| **B2. Enlace compartible de conexión** | Cualquier persona de la clínica con el enlace | No exige que el operador esté en línea; el operador solo envía el enlace | Superficie pública nueva (token de un solo uso, expiración, límite de intentos, exención del filtro de tenant) |

**Recomendación:** adoptar **A como entrada principal** y **B como apoyo** para el operador de plataforma (mismo caso de uso, distinto controlador y distinto rol). **B2 no se implementa en B13**: agrega una ruta pública y superficie de ataque que no se necesita para el piloto; queda como evolución si el acompañamiento manual no escala.

**Decisión D6 (2026-12-02, cerrada):** se adoptan **A+B**. A es la entrada de la clínica (onboarding y ajustes); B queda para el panel de plataforma. **B2 no se implementa en B13.**

### 2.3 Textos de interfaz

- Botón principal (onboarding y panel): **«Conecta el WhatsApp de tu clínica»**.
- Estado sin conexión: **«Tu clínica todavía no tiene un WhatsApp conectado. Los recordatorios no se enviarán hasta que lo conectes.»**
- Estado conectado sin plantillas: **«Conectamos el WhatsApp de la clínica. Ahora registra las plantillas de mensajes.»**
- Estado desconectado por Meta: **«La conexión con WhatsApp se perdió. Vuelve a conectar el número de tu clínica.»**
- Aviso de privacidad del paso: **«Meta abrirá una ventana para que inicies sesión con la cuenta de WhatsApp Business de tu clínica. Nosotros nunca vemos tu contraseña.»**

## 3. Estado actual (punto de partida)

Rutas relativas a `Desarrollo/backend/src/main/java/co/edu/unipamplona/villadent` salvo que se indique otra cosa.

### 3.1 Ruta manual vigente

| Pieza | Ubicación | Comportamiento |
| --- | --- | --- |
| Tabla de credenciales | `db/migration/V10__clinics.sql:44-53` | `credenciales_whatsapp` con PK `id_clinica`, `phone_number_id` único, `numero_negocio`, `token_cifrado BYTEA`, plantillas, idioma, `activo` |
| Entidad JPA | `modules/clinics/infrastructure/persistence/CredencialesWhatsappJpaEntity.java:8-38` | Mapea la tabla anterior |
| Caso de uso manual | `modules/clinics/application/usecases/SaveClinicWhatsAppCredentialsService.java:16-68` | Valida clínica y campos, cifra el token, rechaza `phone_number_id` repetido, invalida caché |
| Puerto de cifrado | `modules/clinics/domain/ports/drivens/CredentialCipher.java` | `encrypt(String)` / `decrypt(byte[])` |
| Adaptador AES-GCM | `modules/clinics/infrastructure/security/AesGcmCredentialCipher.java:14-70` | AES/GCM/NoPadding, IV de 12 bytes al inicio, tag de 128 bits, llave = SHA-256 de `APP_CREDENTIALS_KEY` |
| API de plataforma | `modules/clinics/infrastructure/web/PlatformClinicController.java:24-27, 89-94` | `PUT /api/v1/platform/clinics/{id}/whatsapp`, rol `PLATAFORMA`, sin token en la respuesta |
| Formulario | `Desarrollo/frontend/src/app/features/platform/components/clinic-whatsapp-form.ts:8-51` | Campos `phoneNumberId`, `businessNumber`, `token`, plantillas, idioma; aviso de que el token no se vuelve a mostrar |

### 3.2 Envío y recepción

- `modules/reminders/infrastructure/whatsapp/WhatsAppReminderSender.java:19-80+` pide las credenciales de la clínica en cada envío (`GetClinicWhatsAppCredentialsUseCase.forClinic(TenantContext.requireClinicId())`) y publica en `{apiUrl}/{phoneNumberId}/messages`. Sin credenciales falla con **«WhatsApp no está configurado.»**
- `modules/verification/infrastructure/whatsapp/WhatsAppVerificationReplySender.java` hace lo análogo para la verificación.
- `modules/webhooks/infrastructure/web/WhatsAppWebhookController.java:21-125` expone `POST /api/v1/public/whatsapp/webhook`, valida `X-Hub-Signature-256` con el secreto de app de la plataforma y responde 200 incluso cuando el número no pertenece a ninguna clínica.
- `modules/webhooks/application/usecases/WhatsAppWebhookService.java:10-59` verifica la firma antes de resolver la clínica; `ClinicPhoneNumberIndexAdapter.java:11-48` resuelve por `phone_number_id` recorriendo las clínicas activas.
- `shared/.../TenantResolutionFilter.java:78-90` exime del filtro de tenant la ruta del webhook y `/api/v1/public/platform`, porque Meta no envía cabecera de clínica y el `Host` no es un dominio de clínica.

### 3.3 Límites del estado actual

1. El operador debe obtener a mano un token de larga duración y pegarlo; es el paso más frágil del alta.
2. La tabla no distingue el origen de las credenciales ni el estado de la conexión: si Meta revoca el acceso, el sistema sigue intentando enviar y solo falla en el envío.
3. El webhook solo procesa mensajes entrantes; los eventos de cuenta (`account_update`) se ignoran.

## 4. Flujo objetivo con Embedded Signup

### 4.1 Versión del flujo

- La versión más reciente es **v5**, publicada el 2026-10-20. Las versiones v2/v3 y las vistas previas quedaron obsoletas el **2026-10-15**; una solicitud sin versión válida se sirve como **v4** ([Meta, Embedded Signup versions](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/versions), consultado el 2026-12-02).
- La referencia de implementación vigente documenta **v4** y sigue siendo la guía principal del código ([Meta, Embedded Signup implementation](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/implementation/), consultado el 2026-12-02).
- **Decisión de B13 (2026-12-02, cerrada):** fijar explícitamente `extras: { version: "v4", setup: {} }` y no depender del valor por defecto. v5 cambia el onboarding de la app de WhatsApp Business (activado por defecto) y la forma de la información de sesión; migrar a v5 es una tarea separada que debe verificarse contra la página de versiones antes de escribir código. **Supuesto:** v4 seguirá disponible durante la ventana de implementación; si Meta la retira, el cambio es de configuración, no de arquitectura.

### 4.2 Secuencia

| # | Dónde | Acción |
| --- | --- | --- |
| 1 | Navegador (clínica) | La persona con rol `AUXILIAR` (o el operador `PLATAFORMA`) pulsa «Conecta el WhatsApp de tu clínica» |
| 2 | Backend | `POST .../embedded-signup-intents`: valida rol y tenant, crea una **intención** de un solo uso (id, hash del nonce, clínica, usuario, expira en 10 min) y devuelve `intentId`, `state`, `appId`, `configId`, `graphVersion` |
| 3 | Navegador | Carga el SDK de Facebook (`https://connect.facebook.net/en_US/sdk.js`) y llama `FB.init` y `FB.login` con `config_id`, `response_type: 'code'`, `override_default_response_type: true`, `extras: { version: 'v4', setup: {} }` |
| 4 | Ventana de Meta | La persona inicia sesión, elige/crea negocio y cuenta de WhatsApp, verifica el número y acepta el nombre visible |
| 5 | Navegador | El listener de `message` con `event.origin` terminado en `facebook.com` recibe `type: 'WA_EMBEDDED_SIGNUP'` con `event: 'FINISH'`, `waba_id`, `phone_number_id` y `business_id`; `CANCEL` y `ERROR` se tratan como abandono/error |
| 6 | Navegador | El callback de `FB.login` entrega `authResponse.code` **solo** si la persona pulsó "Finalizar"; el código caduca a los 5 minutos |
| 7 | Backend | `POST .../embedded-signup-completions`: valida intención (existe, no usada, no expirada, mismo usuario y clínica, `state` correcto), canjea el código por el token de negocio |
| 8 | Backend | Verifica que la WABA y el número existen y son accesibles con el token; valida unicidad de `waba_id` y `phone_number_id` |
| 9 | Backend | `POST /{waba-id}/subscribed_apps` con el token de negocio para recibir webhooks de esa cuenta |
| 10 | Backend | `POST /{phone-number-id}/register` con `messaging_product: "whatsapp"` y el PIN de 6 dígitos (verificación en dos pasos) |
| 11 | Backend | Cifra y guarda el token, guarda `waba_id`/`phone_number_id`/origen/estado, marca la intención como usada, invalida caché y audita |
| 12 | Navegador | Muestra el estado resultante (`conectado` o `conectado_sin_plantillas`) y, si falta, invita a registrar las plantillas |
| 13 | WhatsApp Manager (clínica) | La clínica agrega su método de pago; sin él, los mensajes dejan de enviarse al agotar el tramo gratuito ([Meta, onboarding como Tech Provider](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/onboarding-customers-as-a-tech-provider), consultado el 2026-12-02) |

Pasos 7–10 según [Meta, onboarding como Tech Provider](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/onboarding-customers-as-a-tech-provider) (consultado el 2026-12-02):

- `GET https://graph.facebook.com/{version}/oauth/access_token?client_id=<APP_ID>&client_secret=<APP_SECRET>&code=<CODE>` → `access_token` (token de usuario de sistema de integración de negocio).
- `POST https://graph.facebook.com/{version}/<WABA_ID>/subscribed_apps` con `Authorization: Bearer <TOKEN>`.
- `POST https://graph.facebook.com/{version}/<PHONE_NUMBER_ID>/register` con `{"messaging_product":"whatsapp","pin":"<PIN>"}`.

**Supuesto A1:** el paso 8 (verificación de activos) requiere una consulta a Graph API cuyos campos exactos deben confirmarse en la referencia de la API antes de implementar; el diseño solo exige que se compruebe la pertenencia de la WABA y del número al negocio que completó el flujo.

**Supuesto A2:** el lugar donde la clínica define el PIN de 6 dígitos no está descrito con precisión en las páginas consultadas. El diseño pide el PIN en nuestro formulario y lo usa solo para `register` (ver D7).

## 5. Diseño backend

### 5.1 Módulo, puertos y adaptadores

Se extiende `modules/clinics` (allí viven las credenciales) y se toca `modules/webhooks` solo como entrada. Nada de esto depende de infraestructura desde `domain`/`application` (regla ArchUnit).

| Tipo | Nombre propuesto | Responsabilidad |
| --- | --- | --- |
| Puerto driver | `StartWhatsAppEmbeddedSignupUseCase` | Crear la intención para una clínica y usuario |
| Puerto driver | `CompleteWhatsAppEmbeddedSignupUseCase` | Validar intención, canjear código, suscribir, registrar, guardar |
| Puerto driver | `GetWhatsAppConnectionStatusUseCase` | Estado de conexión sin exponer el token |
| Puerto driver | `UpdateWhatsAppTemplatesUseCase` | Registrar nombres de plantillas sin tocar el token |
| Puerto driver | `RecordWhatsAppAccountEventUseCase` | Aplicar `account_update` (desconexión, restricción, etc.) |
| Puerto driven | `WhatsAppEmbeddedSignupClient` | `exchangeCode`, `verifyAssets`, `subscribeApp`, `registerPhone` (adaptador con `RestClient`) |
| Puerto driven | `EmbeddedSignupIntentRepository` | Persistir/consumir intenciones de un solo uso |
| Puerto driven | `ClinicRepository` (extensión) | Buscar por `waba_id`, guardar credenciales conectadas |
| Adaptador | `MetaWhatsAppEmbeddedSignupAdapter` | Implementa el cliente contra Graph API |
| Servicio | `StartWhatsAppEmbeddedSignupService`, `CompleteWhatsAppEmbeddedSignupService`, etc. | Casos de uso |

Reutilizar `CredentialCipher` y `GetClinicWhatsAppCredentialsUseCase`: no se crea un segundo mecanismo de cifrado ni un segundo caché.

### 5.2 Endpoints

Todos bajo `/api/v1`, `camelCase`, errores RFC 9457 (`ProblemDetail`) con `detail` en español y código estable.

| Método | Ruta | Rol | Uso |
| --- | --- | --- | --- |
| POST | `/clinic/whatsapp/embedded-signup-intents` | `AUXILIAR` (clínica del JWT) | Crear intención |
| POST | `/clinic/whatsapp/embedded-signup-completions` | `AUXILIAR` | Completar la conexión |
| GET | `/clinic/whatsapp/status` | `AUXILIAR` | Estado de la conexión |
| PUT | `/clinic/whatsapp/templates` | `AUXILIAR` | Nombres de plantillas e idioma |
| POST | `/platform/clinics/{clinicId}/whatsapp/embedded-signup-intents` | `PLATAFORMA` | Crear intención para una clínica |
| POST | `/platform/clinics/{clinicId}/whatsapp/embedded-signup-completions` | `PLATAFORMA` | Completar para una clínica |
| GET | `/platform/clinics/{clinicId}/whatsapp` | `PLATAFORMA` | Estado (extiende la respuesta actual, sin token) |
| PUT | `/platform/clinics/{clinicId}/whatsapp/templates` | `PLATAFORMA` | Nombres de plantillas |

El tenant de las rutas `/clinic/**` sale del claim `clinicId` del JWT, igual que el resto. Las rutas `/platform/**` ya están protegidas con `hasRole('PLATAFORMA')` en `SecurityConfig.java:216-242` y no llevan clínica en el JWT; la clínica va en la ruta, como en el `PUT /{id}/whatsapp` existente.

`PUT .../whatsapp` (manual) no cambia de contrato: sigue recibiendo el token. El nuevo `PUT .../templates` existe para que la clínica complete nombres de plantilla **sin** reenviar el token.

Respuesta de estado (nunca incluye el token):

```json
{
  "connected": true,
  "origin": "embedded",
  "state": "conectado_sin_plantillas",
  "wabaId": "1234567890",
  "phoneNumberId": "0987654321",
  "businessNumber": "+573001234567",
  "reminderTemplate": null,
  "confirmationTemplate": null,
  "verificationTemplate": null,
  "templateLanguage": "es",
  "connectedAt": "2026-12-02T15:04:05Z"
}
```

`state` ∈ `sin_conexion | conectado | conectado_sin_plantillas | requiere_reconexion | desconectado | restringido`.

### 5.3 Modelo de datos y migración

Se agregan columnas a `credenciales_whatsapp`:

| Columna | Tipo | Nulo | Nota |
| --- | --- | --- | --- |
| `waba_id` | `VARCHAR(40)` | sí | Único cuando no es nulo; nulo en filas manuales antiguas |
| `origen` | `VARCHAR(20)` | no | `manual` (default) o `embedded`, con `CHECK` |
| `estado_conexion` | `VARCHAR(20)` | no | `conectado` (default), `conectado_sin_plantillas`, `requiere_reconexion`, `desconectado`, `restringido` |
| `conectado_en` | `TIMESTAMPTZ` | sí | |
| `desconectado_en` | `TIMESTAMPTZ` | sí | |
| `motivo_desconexion` | `VARCHAR(120)` | sí | Evento de Meta o error resumido |
| `actualizado_por` | `BIGINT` | sí | FK a `usuarios`; auditoría de la última modificación |
| `actualizado_en` | `TIMESTAMPTZ` | sí | |

Además, `plantilla_recordatorio` pasa a ser **nullable**: una conexión recién creada por Embedded Signup todavía no tiene plantillas aprobadas, y hoy la columna es `NOT NULL` (`V10__clinics.sql:49`). El envío debe tratar "sin plantilla" como "no configurado" (mismo mensaje **«WhatsApp no está configurado.»**), no como error inesperado.

La migración será la **siguiente versión libre en `origin/main` al momento de implementar y commitear**, no un número fijado aquí. Hoy el árbol llega a `V27__staff_password_reset.sql`; si nada cambia, la siguiente sería `V28`, pero debe rechequearse (regla de CLAUDE.md). No se edita ninguna migración ya fusionada.

`waba_id` único con índice parcial (`WHERE waba_id IS NOT NULL`) para no chocar con las filas manuales. `phone_number_id` ya es único.

### 5.4 Intenciones (CSRF y un solo uso)

Tabla nueva `intenciones_embedded_signup` (o almacenamiento equivalente con la misma semántica):

| Columna | Tipo | Nota |
| --- | --- | --- |
| `id` | `UUID` / `BIGINT` | Identificador público de la intención |
| `state_hash` | `BYTEA` | SHA-256 del nonce; nunca se guarda el nonce en claro (mismo criterio que el enlace de gestión) |
| `id_clinica` | `BIGINT` | FK `clinicas` |
| `id_usuario` | `BIGINT` | FK `usuarios`; quién inició |
| `creado_en` | `TIMESTAMPTZ` | |
| `expira_en` | `TIMESTAMPTZ` | Creación + 10 min |
| `usado_en` | `TIMESTAMPTZ` | Nulo hasta completar; una intención usada no se reutiliza |

Reglas: máximo 5 intenciones por usuario y clínica por hora (ventana deslizante); las expiradas se consideran inválidas sin necesidad de borrado físico.

### 5.5 Idempotencia y concurrencia

- Completar dos veces la misma intención: la segunda responde **409** con **«Esta conexión ya se completó. Actualiza la página para ver el estado.»**
- Misma clínica con otra conexión en curso: se permite; gana la última completada y se registra en auditoría.
- `phone_number_id` ya usado por otra clínica: **409** `WHATSAPP_PHONE_IN_USE`, mensaje existente **«Ese número de WhatsApp ya está registrado en otra clínica.»**
- `waba_id` ya usado por otra clínica: **409** `WHATSAPP_WABA_IN_USE`, **«Esa cuenta de WhatsApp ya está conectada a otra clínica.»**
- Si la misma clínica reconecta el mismo número, se actualiza la fila existente (no se crea otra): la PK es `id_clinica`.
- La transacción cubre: consumir intención, guardar credenciales y auditoría. Las llamadas a Meta (canje, suscripción, registro) ocurren **antes** de la transacción; si una falla, la intención no se marca usada y se puede reintentar mientras no expire.

### 5.6 Webhook `account_update`

El endpoint existente recibe también eventos de cuenta. El sobre es `object: "whatsapp_business_account"`, `entry[].id` = id de la cuenta (WABA / Messaging account) y `changes[].field = "account_update"`; los eventos incluyen `PARTNER_APP_UNINSTALLED`, `ACCOUNT_DELETED`, `ACCOUNT_RESTRICTION`, `ACCOUNT_VIOLATION`, `DISABLED_UPDATE`, `PARTNER_REMOVED` ([Meta, account_update webhook](https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/reference/account_update), consultado el 2026-12-02).

Diseño:

1. La firma se valida **antes** de cualquier búsqueda, como hoy.
2. Se enruta por `changes[].field`: `messages` sigue el camino actual; `account_update` va a `RecordWhatsAppAccountEventUseCase`.
3. `account_update` se resuelve por `waba_id`, no por `phone_number_id`; se agrega un índice `findClinicIdByWabaId` (y se puede reemplazar el escaneo de `ClinicPhoneNumberIndexAdapter` por una consulta directa, que hoy tiene una advertencia de escala en `ClinicPhoneNumberIndexAdapter.java:11-48`).
4. Mapeo: `PARTNER_APP_UNINSTALLED`, `ACCOUNT_DELETED` y `PARTNER_REMOVED` → `desconectado`; `ACCOUNT_RESTRICTION`, `ACCOUNT_VIOLATION` y `DISABLED_UPDATE` → `restringido`. Nunca se borra la fila (regla del proyecto: no hay borrados).
5. WABA desconocida: **200** sin efecto, con log, igual que hoy con números desconocidos.
6. Responder rápido: el procesamiento pesado, si lo hubiera, va después de responder; Meta reintenta ante fallos.

### 5.7 Errores y mensajes

| Código | HTTP | Mensaje (`detail`) |
| --- | --- | --- |
| `EMBEDDED_SIGNUP_INTENT_EXPIRED` | 410 | La conexión con Meta expiró. Intenta de nuevo. |
| `EMBEDDED_SIGNUP_INTENT_INVALID` | 400 | No pudimos validar la conexión con Meta. Intenta de nuevo. |
| `EMBEDDED_SIGNUP_INTENT_USED` | 409 | Esta conexión ya se completó. Actualiza la página para ver el estado. |
| `EMBEDDED_SIGNUP_CANCELLED` | 409 | Cancelaste la conexión con Meta. Puedes intentarlo de nuevo cuando quieras. |
| `WHATSAPP_PHONE_IN_USE` | 409 | Ese número de WhatsApp ya está registrado en otra clínica. |
| `WHATSAPP_WABA_IN_USE` | 409 | Esa cuenta de WhatsApp ya está conectada a otra clínica. |
| `WHATSAPP_PIN_INVALID` | 422 | No pudimos verificar el número de WhatsApp. Revisa el PIN de 6 dígitos e intenta de nuevo. |
| `WHATSAPP_META_UNAVAILABLE` | 502 | No pudimos comunicarnos con Meta. Intenta de nuevo en unos minutos. |
| `WHATSAPP_PERMISSION_DENIED` | 403 | No tienes permiso para conectar el WhatsApp de esta clínica. |
| `WHATSAPP_CLINIC_NOT_FOUND` | 404 | No se encontró la clínica. |
| `WHATSAPP_NOT_CONNECTED` | 409 | La clínica no tiene WhatsApp conectado. |
| `WHATSAPP_ALREADY_CONNECTED` | 409 | Esta clínica ya tiene un WhatsApp conectado. Desconéctalo antes de conectar otro. |

Los errores de Meta se traducen a estos códigos; el detalle técnico (código y `fbtrace_id`) va al log, nunca al navegador.

### 5.8 Límites de peticiones y auditoría

- Intenciones: 5 por usuario/clínica por hora.
- Completaciones: 10 por usuario/clínica por hora.
- Estado/plantillas: sin límite adicional (lectura/escritura autenticada normal).
- Se registra en log: clínica, usuario, intención, resultado, código de error de Meta y `fbtrace_id`. **Nunca** el código de canje ni el token.
- Las columnas de auditoría de §5.3 cubren "quién conectó/qué cambió"; si al implementar se descubre que la tabla ya tenía auditoría, se reutiliza en vez de duplicarla.

### 5.9 Cumplimiento hexagonal

- `domain` no importa Spring ni clases de infraestructura.
- `application` solo depende de `domain` y `@Transactional`.
- El controlador llama puertos driver, nunca repositorios.
- `webhooks` llama a `clinics` **solo** por un puerto driver (`RecordWhatsAppAccountEventUseCase`).
- El adaptador de Meta vive en `infrastructure` y se configura por propiedades.

## 6. Diseño frontend

### 6.1 Dónde vive

- Componente reutilizable `WhatsAppConnectPanel` en `features/platform/components/` (o `shared/` si se usa en dos pantallas), con el botón, los estados y el manejo del SDK.
- Onboarding de clínica: se inserta en la pantalla de bienvenida del `AUXILIAR` cuando la clínica no tiene WhatsApp.
- Panel de plataforma: se inserta en la pantalla de clínicas, junto al formulario manual existente. El formulario manual **no se elimina**.
- El SDK se carga **bajo demanda** (al pulsar el botón), no en el arranque de la aplicación.

### 6.2 Máquina de estados de la interfaz

| Estado | Disparador | UI |
| --- | --- | --- |
| `sin_conexion` | Sin credenciales | Botón «Conecta el WhatsApp de tu clínica» |
| `creando_intencion` | Clic | Botón deshabilitado, «Preparando la conexión…» |
| `esperando_meta` | SDK listo, ventana abierta | «Completa la conexión en la ventana de Meta.» |
| `validando` | `FINISH` + código recibido | «Estamos verificando tu WhatsApp…» |
| `conectado` | 200 | Estado y datos del número; sin token |
| `conectado_sin_plantillas` | 200 sin plantillas | Aviso y enlace a plantillas |
| `error` | 4xx/5xx | Mensaje de §5.7 y botón «Intentar de nuevo» |
| `cancelado` | `CANCEL` | «Cancelaste la conexión con Meta…» |
| `desconectado` / `restringido` | Estado del servidor | Aviso y botón de reconexión |

El estado se refresca al volver a la pantalla; no se guarda en `localStorage`.

### 6.3 CSP (impacto real en el proyecto)

La CSP de producción está en `Desarrollo/frontend/vercel.json:7-8` y es estricta: `script-src 'self'` con hashes, `connect-src 'self'`, `frame-ancestors 'none'`. El SDK de Meta obliga a ampliarla:

| Directiva | Valor a agregar | Motivo |
| --- | --- | --- |
| `script-src` | `https://connect.facebook.net` | Cargar `sdk.js` (no se puede hashear un script externo) |
| `connect-src` | `https://connect.facebook.net https://www.facebook.com` | Peticiones del SDK |
| `frame-src` | `https://www.facebook.com https://web.facebook.com` | Solo si el SDK renderiza iframes; verificar en el build real |

`X-Frame-Options: DENY` se mantiene: el flujo abre una **ventana** (popup), no un iframe de nuestra página. Hay que revisar `scripts/check-csp-hash.mjs:1-78` para que la comprobación de hashes (CP-RNF03-04) siga pasando con un `script-src` que ahora incluye un origen externo, y volver a ejecutar `pnpm build && pnpm verify:csp`. Si la comprobación no admite orígenes externos, se ajusta la comprobación, no se debilita la CSP más de lo necesario.

**Supuesto A3:** el conjunto mínimo exacto de orígenes se confirma con la consola del navegador durante la primera prueba real; la tabla anterior es el punto de partida documentado por el SDK.

### 6.4 Nunca en el navegador

- El token de negocio y el código de canje no se muestran ni se guardan en el cliente más allá del `POST` de completación.
- El `app secret` no sale del backend.
- El `config_id` y el `app_id` son públicos por diseño (van en el SDK).

## 7. Seguridad

1. **Vinculación de la intención:** el `state` se genera con 32 bytes aleatorios (`SecureRandom`), se guarda solo su SHA-256 y se valida junto con usuario, clínica y expiración. Una intención no se puede usar desde otra sesión ni otra clínica.
2. **Código de un solo uso:** el código de Meta caduca a los 5 minutos y se canjea una sola vez; si el canje falla, no se marca la intención como usada.
3. **Aislamiento por tenant:** las rutas `/clinic/**` resuelven la clínica del JWT; las `/platform/**` exigen `PLATAFORMA`. Un `clinicId` de la ruta no puede sobrescribir el del JWT en rutas de clínica.
4. **Tokens:** se cifran con el cifrado existente (`APP_CREDENTIALS_KEY`) y se guardan en `BYTEA`; son cadenas opacas de longitud variable, no se decodifican ni se parsean ([Meta, access tokens](https://developers.facebook.com/documentation/business-messaging/whatsapp/access-tokens), consultado el 2026-12-02).
5. **Secretos:** `APP_ID`, `CONFIG_ID` y la versión de Graph son configuración; el `app secret` se reutiliza del webhook (propiedad `app.whatsapp.app-secret`) y no se duplica. Nada de esto entra al repositorio.
6. **Revocación:** si la clínica retira el acceso desde su WhatsApp Manager, llega `PARTNER_APP_UNINSTALLED` y el estado pasa a `desconectado`; los envíos fallan con el mensaje de "no configurado" hasta reconectar.
7. **Logs:** se registran identificadores y códigos de error, nunca tokens, códigos de canje ni PIN.
8. **Superficie pública:** B13 no agrega rutas públicas. El webhook sigue siendo la única entrada anónima y ya valida firma. El enlace compartible (B2) queda fuera justamente para no ampliar esa superficie.

## 8. Límites, facturación y operación en Meta

### 8.1 Tech Provider vs. Solution Partner

| | Tech Provider (recomendado) | Solution Partner |
| --- | --- | --- |
| Quién paga a Meta | Cada clínica con su método de pago | El socio, con línea de crédito, y factura al cliente |
| Requisitos | App con caso de uso WhatsApp + negocio verificado + App Review | Ser Meta Business Partner, proceso más largo |
| Token | Token de negocio por cliente | Token de sistema solo para compartir crédito |
| Control del cliente | Total sobre sus activos | Menor |

Fuente: [Meta, partners overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/overview) (consultado el 2026-12-02). **Recomendación:** Tech Provider para empezar. Implica que el precio del SaaS no incluye el costo de Meta: cada clínica paga sus mensajes directamente. Si el producto quiere revender mensajes con margen, eso es un cambio de modelo (Solution Partner) y no se decide aquí.

### 8.2 Costos

El precio es **por mensaje entregado** desde 2025-07-01; solo se cobran los mensajes de negocio a usuario, nunca los del usuario al negocio. Colombia es un mercado propio con tarifa en COP; las tarifas se publican en las tarjetas de precios y **no se reproducen aquí** porque cambian por trimestre. Desde 2026-10-01 se volvieron a cobrar los mensajes de servicio y los de utilidad dentro de la ventana de 24 horas, con 1.000 mensajes de servicio gratuitos al mes por número. El 2027-01-01 suben las tarifas de utilidad, autenticación y servicio en Colombia ([Meta, pricing](https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing), consultado el 2026-12-02). Para el presupuesto, leer la tarjeta COP vigente; no inventar cifras.

### 8.3 Límites operativos

- **Alta de clientes:** por defecto 10 cuentas nuevas por ventana móvil de 7 días; sube a 200 tras verificación de negocio + App Review (+ Access Verification históricamente); por encima de 200 se solicita ser Meta Business Partner ([Meta, overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/), consultado el 2026-12-02). **Supuesto A4:** como Access Verification se retiró el 2026-10-09 ([Meta, blog](https://developers.facebook.com/blog/post/2026/10/09/retiring-access-verification-for-tech-provider-apps), consultado el 2026-12-02), es razonable que el 200 dependa hoy solo de verificación + App Review, pero la página de overview todavía menciona Access Verification; confirmar con soporte de Meta antes de planear el crecimiento.
- **Mensajería:** un portafolio nuevo empieza con 250 usuarios únicos por 24 h fuera de la ventana de servicio; puede subir a 2.000 y luego escalar automáticamente a 10.000, 100.000 e ilimitado ([Meta, overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/), consultado el 2026-12-02).
- **Token:** la plantilla de configuración se llama "WhatsApp Embedded Signup Configuration **With 60 Expiration Token**" ([Meta, implementation](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/implementation/), consultado el 2026-12-02). Eso sugiere que el token puede caducar a los 60 días y obligar a reconectar, aunque la página de tokens describe los tokens de negocio como de larga duración. **Decisión abierta D9:** verificar en la configuración real y, si caduca, planear reconexión proactiva (aviso 7 días antes) o un mecanismo de refresco.

## 9. Pruebas

### 9.1 Estrategia

- El cliente de Meta va detrás de `WhatsAppEmbeddedSignupClient`; todas las pruebas usan un **fake** (regla de CLAUDE.md: el cliente externo se oculta tras una interfaz).
- **Unitarias (U):** validación de intención, canje, mapeo de errores de Meta, unicidad, plantillas nulas.
- **Integración (I):** Spring Boot Test + MockMvc + PostgreSQL con Testcontainers (nunca H2); cubre 401/403, aislamiento entre clínicas, webhook `account_update` y persistencia.
- **E2E:** Playwright no está instalado. Para B13, la ventana de Meta no es automatizable de forma fiable: se prueba la UI con el SDK interceptado (estados y mensajes) y el flujo real queda como **manual (M)** con la app en modo desarrollo y cuentas de prueba del equipo.
- **Manual (M):** una conexión real de punta a punta con un número de prueba, y una desconexión desde WhatsApp Manager para ver el estado.

Antes de App Review se puede probar el flujo con cualquier persona que tenga rol administrador/desarrollador/tester en la app ([Meta, implementation](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/implementation/), consultado el 2026-12-02). Las cuentas sandbox se reclaman en App Dashboard → WhatsApp → Quickstart → Access Partner Tools, valen 90 días y permiten enviar a hasta 5 destinatarios ([Meta, overview](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/), consultado el 2026-12-02).

### 9.2 Casos propuestos (el plan de pruebas no tiene casos B13)

El plan vigente cubre RF14 "Operación multi-clínica (SaaS)" y ya incluye `CP-RF14-01..35`; T1 agregó los casos de B13 al `.docx` y amplió la fila de RF14 en la matriz. B13 es parte del mismo alcance SaaS, así que **se amplía RF14** (no se crea un RF nuevo):

| Caso | Nivel | Escenario | Resultado esperado |
| --- | --- | --- | --- |
| CP-RF14-22 | I | `AUXILIAR` completa el flujo con el fake de Meta | 200, estado `conectado_sin_plantillas`, respuesta sin token |
| CP-RF14-23 | I | `ODONTOLOGO` intenta crear la intención | 403 «No tienes permiso para conectar el WhatsApp de esta clínica.» |
| CP-RF14-24 | I | Intención expirada | 410 «La conexión con Meta expiró. Intenta de nuevo.» |
| CP-RF14-25 | I | `state` alterado o intención de otra clínica | 400 «No pudimos validar la conexión con Meta. Intenta de nuevo.» |
| CP-RF14-26 | I | Intención ya usada | 409 «Esta conexión ya se completó. Actualiza la página para ver el estado.» |
| CP-RF14-27 | U | `phone_number_id` de otra clínica | 409 «Ese número de WhatsApp ya está registrado en otra clínica.» |
| CP-RF14-28 | U | `waba_id` de otra clínica | 409 «Esa cuenta de WhatsApp ya está conectada a otra clínica.» |
| CP-RF14-29 | U | Meta devuelve PIN inválido en `register` | 422 «No pudimos verificar el número de WhatsApp. Revisa el PIN de 6 dígitos e intenta de nuevo.» |
| CP-RF14-30 | I | Webhook `PARTNER_APP_UNINSTALLED` | Estado `desconectado`; el envío posterior falla con «WhatsApp no está configurado.» |
| CP-RF14-31 | I | Webhook `account_update` de WABA desconocida | 200 sin cambios (no-op) |
| CP-RF14-32 | E2E (SDK interceptado) | La persona cancela en la ventana de Meta | «Cancelaste la conexión con Meta. Puedes intentarlo de nuevo cuando quieras.» |
| CP-RF14-33 | M | Conexión real con número de prueba y app en modo desarrollo | Estado conectado en la UI y mensaje de prueba recibido |
| CP-RF14-34 | U | El PIN y el token nunca aparecen en una respuesta ni en los logs; el PIN se guarda cifrado | Respuestas sin `pin` ni `token`; la base solo conserva el texto cifrado |
| CP-RF14-35 | I | `PLATAFORMA` completa el flujo por `clinicId`; un `AUXILIAR` de otra clínica no puede crear ni completar su intención | 200 para la plataforma; 400/403 para el auxiliar de la otra clínica |

Cobertura: las reglas nuevas (intención, unicidad, PIN, webhook) quedan en U/I; el objetivo de 70 % de ramas del proyecto aplica a disponibilidad y recordatorios, no a B13, pero se busca cobertura equivalente en los casos de uso nuevos.

**Cambio de requisitos:** agregar estos casos al plan y una fila a la tabla de control de cambios es una decisión del equipo; no se hace en esta tarea (el `.docx` es entregable calificado).

## 10. Desglose de trabajo (implementación posterior)

| ID | Trabajo | Depende de |
| --- | --- | --- |
| B13.1 | Modelo, puertos y casos de uso (sin HTTP) | — |
| B13.2 | Migración Flyway (siguiente libre en `origin/main`) y entidad JPA | B13.1 |
| B13.3 | Adaptador de Meta (`exchangeCode`, `verifyAssets`, `subscribeApp`, `registerPhone`) + fake | B13.1 |
| B13.4 | Endpoints de intención/completación/estado/plantillas y seguridad | B13.1–B13.3 |
| B13.5 | Webhook `account_update` y resolución por `waba_id` | B13.2 |
| B13.6 | UI de conexión (onboarding + panel) y máquina de estados | B13.4 |
| B13.7 | CSP y comprobación de hashes | B13.6 |
| B13.8 | Pruebas U/I/E2E simulada/M y evidencia | B13.1–B13.7 |
| B13.9 | Alta real en Meta (guía aparte) | Ver `meta-tech-provider-guia.md` |

B13.9 es el camino crítico: la verificación de negocio y el App Review pueden tardar, y sin ellos no se puede conectar una clínica real.

## 11. Fuera de alcance

- Crear o aprobar plantillas automáticamente (se registran a mano en WhatsApp Manager y se anotan en nuestro sistema).
- Hosted Embedded Signup y creación de cuentas iniciada por el socio (Solution Partner).
- Facturación o cobro de mensajes dentro de nuestro producto.
- Migrar automáticamente credenciales manuales existentes a la ruta Embedded.
- Varias WABA o varios números por clínica.
- Migración de números entre WABA.
- Eliminar la ruta manual: sigue siendo el respaldo y el camino de pruebas.

## 12. Decisiones abiertas para el equipo

| ID | Decisión | Por qué importa |
| --- | --- | --- |
| D6 | **Decidida (2026-12-02):** A (onboarding) + B (panel); B2 no se implementa en B13 | Define pantallas, permisos y esfuerzo de soporte |
| D7 | **Decidida:** PIN de 6 dígitos en nuestro formulario, cifrado con `CredentialCipher`, nunca devuelto ni registrado; se usa solo en `POST /{phone-number-id}/register` | Sin PIN no se puede `register`; guardarlo cifrado permite reconectar sin pedirlo otra vez |
| D8 | **Decidida e implementada:** las plantillas se registran en WhatsApp Manager; la app solo guarda sus nombres vía `PUT .../whatsapp/templates`. El estado `conectado_sin_plantillas` dura hasta que haya recordatorio, confirmación y verificación | Define si el estado `conectado_sin_plantillas` es transitorio o normal |
| D9 | **Decidida e implementada:** sin refresco proactivo. Ante un error de autenticación de Meta (`OAuthException`/código 190) o un evento de acceso retirado, la conexión pasa a `requiere_reconexion` (o `desconectado` si es `PARTNER_APP_UNINSTALLED`); el envío sigue fallando y no se reintenta | Si caduca, hace falta reconexión proactiva o refresco |
| D10 | **Abierta:** qué negocio verificado es dueño de la app | Sin entidad legal el proyecto no pasa Business Verification |
| D11 | **Decidida (2026-12-02):** v4 fija en `extras: { version: "v4", setup: {} }`; migrar a v5 queda como tarea aparte | v5 ya es la última versión y cambia el onboarding por defecto |
| D12 | **Decidida e implementada:** `META_APP_ID`, `META_CONFIG_ID`, `META_GRAPH_VERSION` (por defecto `v23.0`); `app-id`/`config-id` son públicos y el secreto sigue en `APP_WHATSAPP_APP_SECRET` | Deben quedar en el README de despliegue, sin secretos |
| D13 | **Decidida e implementada:** se permite reconectar sobre una conexión existente; la UI confirma y la sustitución queda auditada. Las credenciales manuales guardadas sobre una conexión embedded la reemplazan (`origen='manual'`, sin `waba_id` ni `pin_cifrado`, estado recalculado) | Afecta el mensaje `WHATSAPP_ALREADY_CONNECTED` y la UX |

## 13. Supuestos

- **A1:** la verificación de activos del paso 8 usará una consulta a Graph API; los campos exactos se confirman antes de implementar.
- **A2:** el PIN se captura en nuestro formulario; el lugar donde Meta lo define no está documentado con claridad en las páginas consultadas.
- **A3:** los orígenes CSP mínimos se confirman con la consola del navegador en la primera prueba real.
- **A4:** tras retirar Access Verification, el límite de 200 altas depende solo de verificación de negocio + App Review.
- **A5:** v4 seguirá disponible durante la ventana de implementación; si no, se migra a v5.
- **A6:** el nombre exacto de la variable de entorno del secreto de app se reutiliza del despliegue actual; confirmarlo en el README de despliegue.

## 14. Fuentes

Todas consultadas el **2026-12-02**.

| Tema | URL |
| --- | --- |
| Versiones de Embedded Signup | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/versions |
| Embedded Signup: visión general | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/ |
| Embedded Signup: implementación | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/implementation/ |
| Onboarding como Tech Provider | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/onboarding-customers-as-a-tech-provider |
| Cómo ser Tech Provider | https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/get-started-for-tech-providers |
| Retiro de Access Verification | https://developers.facebook.com/blog/post/2026/10/09/retiring-access-verification-for-tech-provider-apps |
| Socios: Tech Provider vs. Solution Partner | https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/overview |
| App Review | https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/app-review |
| Tokens de acceso | https://developers.facebook.com/documentation/business-messaging/whatsapp/access-tokens |
| Webhook `account_update` | https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/reference/account_update |
| Verificación de negocio | https://developers.facebook.com/documentation/development/release/business-verification |
| Precios | https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing |
| Métodos de pago | https://www.facebook.com/business/help/488291839463771 |

**No verificable en las fuentes consultadas:** la lista exacta de documentos aceptados para una empresa colombiana (la página de ayuda devolvió HTTP 400); los tiempos reales de verificación de negocio; la disponibilidad y las tarifas exactas en Colombia más allá de la tarjeta COP; el detalle de la carga de v5 frente a v4; y si el PIN se define en la ventana de Meta o después. Se tratan como supuestos o decisiones abiertas, no como hechos.
