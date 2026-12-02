# Guía: alta de la plataforma como Tech Provider de Meta

| Campo | Valor |
| --- | --- |
| Para quién | La persona del equipo con acceso al portafolio de negocio de Meta del SaaS |
| Estado | Procedimiento pendiente de ejecutar |
| Fecha | 2026-12-02 |
| Especificación asociada | `b13-embedded-signup-spec.md` |
| Resultado esperado | App de Meta aprobada como Tech Provider, con Embedded Signup y webhook listos para que una clínica conecte su WhatsApp |

Esta guía ordena el trámite **administrativo** en Meta. No implementa código. Cada paso dice quién lo hace, qué necesita antes, dónde se hace y qué hay que capturar como resultado.

Convenciones: ✅ hecho · ⏳ en curso · ❓ decisión o dato que el equipo todavía no tiene.

Todas las referencias fueron consultadas el **2026-12-02**. Los tiempos solo se indican cuando Meta los publica; si no, se escriben como "desconocido".

---

## 0. Punto de partida del equipo

- La plataforma ya envía WhatsApp por la ruta manual (credenciales por clínica guardadas y cifradas). Ese camino funciona y **no se toca**.
- No existe todavía una app de Meta de la plataforma, ni un dominio de plataforma verificado, ni un negocio verificado. La ruta manual se eligió para el piloto (ver `saas-tareas-dev-b-frontend-integraciones.md`, §8).
- El código de B13 se implementa **después del 2026-12-15**. El trámite de Meta puede empezar ya, en paralelo, porque es el camino crítico.

**Riesgo principal:** sin un negocio verificado no hay Tech Provider, y sin Tech Provider no hay Embedded Signup. La verificación de negocio es el primer bloqueo, no el App Review.

---

## 1. Inventario: qué hay que producir

| Artefacto | Dónde se obtiene | Quién | Se entrega a |
| --- | --- | --- | --- |
| Portafolio de negocio verificado | business.facebook.com | Responsable de Meta | — |
| App de Meta (tipo Business) con caso de uso WhatsApp | developers.facebook.com/apps | Responsable de Meta | — |
| `App ID` | App Dashboard → Settings → Basic | Responsable de Meta | Desarrollo (configuración) |
| `App Secret` | App Dashboard → Settings → Basic | Responsable de Meta | Solo al despliegue (nunca al repo) |
| `Configuration ID` de Facebook Login for Business | App Dashboard → Facebook Login for Business → Configurations | Responsable de Meta | Desarrollo (configuración) |
| URL de webhook y `verify token` | Ya existen en el backend | Desarrollo | Responsable de Meta |
| Permisos con acceso Advanced aprobados | App Review | Responsable de Meta | — |
| Token de usuario de sistema | business.facebook.com → System Users | Responsable de Meta | Solo al despliegue (nunca al repo) |
| Evidencia de pruebas (capturas, IDs) | Este procedimiento | Responsable de Meta | Equipo |

---

## 2. Paso 1 — Portafolio de negocio

- **Quién:** la persona con acceso de administrador al portafolio del SaaS.
- **Prerrequisitos:** una cuenta de Facebook personal con acceso al portafolio.
- **Dónde:** [business.facebook.com](https://business.facebook.com) → Configuración del negocio.
- **Qué hacer:** confirmar que existe **un** portafolio de negocio para la plataforma (no el de Villadent ni el de una clínica). La app de Meta se conecta a este portafolio.
- **Resultado a capturar:** nombre del portafolio, ID del negocio, quién es administrador.

> El portafolio es de la **plataforma**. Cada clínica tendrá su propio negocio y su propia WABA; no se mezclan.

## 3. Paso 2 — Verificación de negocio (bloqueo crítico)

- **Quién:** un administrador del negocio.
- **Prerrequisitos:** datos legales del negocio (nombre, dirección, teléfono, correo, sitio web) y documentos si Meta no puede confirmarlos automáticamente.
- **Dónde:** Business Manager → Configuración del negocio → Centro de seguridad → Verificación de negocio. También se llega desde App Dashboard → Settings → Basic → Verification.
- **Qué hacer:** iniciar la verificación y subir los documentos que Meta pida.
- **Resultado a capturar:** estado "Verificado", fecha y captura.

Reglas que sí están documentadas ([Meta, Business Verification](https://developers.facebook.com/documentation/development/release/business-verification), consultado el 2026-12-02):

- La app que pide acceso Advanced o que deja que **otras empresas** usen sus datos debe estar conectada a un negocio verificado; si no, las otras empresas no pueden conceder permisos y las funciones quedan inactivas.
- La verificación se completa en Business Manager, no en el App Dashboard.
- Si la app solo la usan personas con rol en la app, no hace falta verificación. Eso permite **desarrollar y probar** en modo desarrollo, pero no sustituye la verificación para conectar clientes reales.

**❓ Problema abierto (D10):** la verificación de negocio exige una empresa real con documentos. Un proyecto de curso sin entidad legal probablemente no la pase. Opciones:

1. Usar una entidad legal existente del equipo o de una clínica aliada como dueña del portafolio (con su autorización).
2. Posponer la conexión de clínicas reales y seguir con la ruta manual + números de prueba mientras exista la entidad.
3. Verificar si Meta acepta una persona natural/empresa unipersonal; **no está verificado** en las fuentes consultadas.

La lista exacta de documentos aceptados para Colombia **no pudo verificarse**: la página de ayuda de Meta (`https://www.facebook.com/business/help/1095661473946872`) respondió HTTP 400 al consultarla. Se confirma dentro del flujo real de verificación.

**Tiempo:** desconocido; Meta no publica un plazo.

## 4. Paso 3 — Crear la app de Meta

- **Quién:** administrador del portafolio.
- **Prerrequisitos:** paso 1 hecho.
- **Dónde:** [developers.facebook.com/apps](https://developers.facebook.com/apps) → Crear app.
- **Qué hacer:** elegir el tipo **Business**, nombre de la app (por ejemplo "AgendaPro SaaS"), correo de contacto y conectar el portafolio del paso 1. Agregar el caso de uso **WhatsApp**.
- **Resultado a capturar:** `App ID`, nombre exacto de la app.

## 5. Paso 4 — Configuración básica de la app

- **Quién:** administrador de la app.
- **Prerrequisitos:** paso 3 hecho; existen URL públicas de privacidad y de eliminación de datos.
- **Dónde:** App Dashboard → Settings → Basic.
- **Qué hacer:**
  - Icono de la app.
  - URL de la política de privacidad.
  - URL de términos del servicio.
  - Categoría de la app.
  - URL e instrucciones de eliminación de datos (Meta las pide en la configuración).
  - Dominio de la app y URL del sitio.
- **Resultado a capturar:** captura de la configuración completa.

> El App Review revisa esta configuración antes de aprobar permisos ([Meta, cómo ser Tech Provider](https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/get-started-for-tech-providers), consultado el 2026-12-02). Una app sin icono, privacidad o categoría es una causa típica de rechazo.

## 6. Paso 5 — Alta como Tech Provider

- **Quién:** administrador de la app.
- **Prerrequisitos:** pasos 2 y 3 hechos.
- **Dónde:** App Dashboard → Use cases → Customize → WhatsApp → **Tech Provider onboarding**.
- **Qué hacer:** completar el alta. Meta pide que el negocio esté verificado **antes** del App Review.
- **Resultado a capturar:** estado de Tech Provider en el panel y captura.

## 7. Paso 6 — Facebook Login for Business y configuración de Embedded Signup

- **Quién:** administrador de la app.
- **Prerrequisitos:** paso 5 hecho; se conocen **todos** los dominios donde vivirá el botón (producción y desarrollo).
- **Dónde:** App Dashboard → Facebook Login for Business.
- **Qué hacer:**
  1. En **Settings → Client OAuth settings**, activar: Client OAuth login, Web OAuth login, Enforce HTTPS, Embedded Browser OAuth Login, Strict Mode for redirect URIs y Login with JavaScript SDK.
  2. Agregar **todos** los dominios que alojan el flujo (el dominio de la plataforma y los dominios de desarrollo) tanto en **Allowed domains** como en **Valid OAuth redirect URIs**. Solo HTTPS.
  3. En **Configurations**, crear una configuración desde la plantilla **"WhatsApp Embedded Signup Configuration With 60 Expiration Token"** (o una personalizada con la variación de inicio de sesión "WhatsApp Embedded Signup"), seleccionando solo los productos, activos y permisos necesarios.
  4. Copiar el **Configuration ID**.
- **Resultado a capturar:** `Configuration ID`, lista de dominios permitidos, captura de la configuración.

Fuente: [Meta, Embedded Signup implementation](https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/implementation/), consultado el 2026-12-02.

**❓ D9 — el nombre de la plantilla dice "60 Expiration Token":** podría implicar que el token de negocio caduca a los 60 días y que la clínica tendría que reconectar. La página de tokens describe los tokens de negocio como de larga duración, así que hay una inconsistencia. Confirmar en la configuración real y avisar a desarrollo; si caduca, el producto necesita un aviso de reconexión.

**Nota:** el Builder de Embedded Signup está en App Dashboard → WhatsApp → **Embedded Signup Builder**; sirve para generar una integración de referencia y comparar el flujo, no para producción.

## 8. Paso 7 — Webhook

- **Quién:** desarrollo configura; administrador de la app lo registra en Meta.
- **Prerrequisitos:** el endpoint ya existe y responde por HTTPS con certificado válido.
- **Dónde:** App Dashboard → WhatsApp → Configuration → Webhook.
- **Qué hacer:**
  - URL de callback: `https://<dominio-de-la-plataforma>/api/v1/public/whatsapp/webhook`.
  - `verify token`: el mismo valor configurado en el backend (`app.whatsapp.webhook-verify-token`). No se inventa uno nuevo.
  - Verificar y guardar.
  - Suscribir el campo **`account_update`** además de los campos de mensajes. `account_update` es el que avisa cuando la clínica concede o retira el acceso, cuando la cuenta se restringe o se deshabilita ([Meta, account_update](https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/reference/account_update), consultado el 2026-12-02).
- **Resultado a capturar:** captura del webhook verificado y de los campos suscritos.

> La firma de cada evento se valida en el backend con el secreto de la app; el endpoint actual ya lo hace y responde 200 a números desconocidos. No se cambia esa lógica.

## 9. Paso 8 — App Review de los permisos

- **Quién:** administrador de la app.
- **Prerrequisitos:** negocio verificado, configuración básica completa, webhook funcionando.
- **Dónde:** App Dashboard → App Review → Permissions and features.
- **Qué hacer:** solicitar **Advanced access** para:
  - `whatsapp_business_messaging` — enviar mensajes en nombre de los clientes.
  - `whatsapp_business_management` — administrar cuentas de clientes (sin este permiso, las llamadas a cuentas que no son propias fallan con el error 200).
- **Resultado a capturar:** captura de cada permiso aprobado y su fecha.

Reglas documentadas ([Meta, App Review](https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/app-review), consultado el 2026-12-02):

- El tiempo medio de revisión es de **aproximadamente 24 horas**; empezar temprano, sin esperar a tener Embedded Signup terminado.
- Pedir **solo** los permisos necesarios: los permisos de más son una causa común de rechazo.
- Cada permiso necesita una explicación escrita **y un video propio**. Un video que muestra varios permisos puede ser rechazado. No se aceptan capturas de pantalla.
- Los borradores no se revisan.

### Videos que hay que grabar

| Permiso | Qué debe mostrar el video |
| --- | --- |
| `whatsapp_business_messaging` | Nuestra app enviando un mensaje a un número de WhatsApp y el cliente de WhatsApp recibiéndolo y mostrándolo. Se puede usar la consola **API Setup** del App Dashboard con el cURL de ejemplo |
| `whatsapp_business_management` | Nuestra app (o WhatsApp Manager) creando una plantilla de mensaje |

**Ventaja del equipo:** el video de mensajería se puede grabar **ya**, con la ruta manual actual, sin esperar a B13. El de plantillas se puede grabar en WhatsApp Manager, que Meta acepta. Así el App Review no depende del código nuevo.

## 10. Paso 9 — Access Verification

- **Quién:** nadie, si ya no se exige.
- **Estado:** Meta **retiró** Access Verification para apps Tech Provider el **2026-10-09**: se eliminaron el formulario, los prerequisitos y el estado del App Dashboard, y ya no bloquea llamadas a la API ([Meta, blog](https://developers.facebook.com/blog/post/2026/10/09/retiring-access-verification-for-tech-provider-apps), consultado el 2026-12-02).
- **Qué sigue vigente:** verificación de negocio antes de acceder a datos de otras empresas, App Review para permisos Advanced, y el cumplimiento de Platform Terms, Developer Policies y Data Use Checkup.
- **Resultado a capturar:** nada. Si el panel todavía muestra el paso, se ignora y se documenta la inconsistencia.

> Algunas páginas de Meta (incluido el overview de Embedded Signup) todavía mencionan Access Verification. Es documentación desactualizada; manda el anuncio del retiro.

## 11. Paso 10 — Usuario de sistema y tokens

- **Quién:** administrador del negocio.
- **Prerrequisitos:** app creada y conectada al portafolio.
- **Dónde:** [business.facebook.com/settings](https://business.facebook.com/settings) → Usuarios del sistema → Agregar.
- **Qué hacer:**
  1. Crear un usuario de sistema (administrador o empleado).
  2. Asignarle como activo la app, con permiso de administración.
  3. Generar un token con `business_management`, `whatsapp_business_management` y `whatsapp_business_messaging`.
  4. Asignarle acceso **tanto a la cuenta de WhatsApp como a la cuenta de mensajería**; el acceso desde Meta Business Suite no se hereda automáticamente.
- **Resultado a capturar:** nombre del usuario de sistema y fecha del token (el token en sí no se comparte por chat ni se pega en el repositorio).

Fuente: [Meta, access tokens](https://developers.facebook.com/documentation/business-messaging/whatsapp/access-tokens), consultado el 2026-12-02.

**Aclaración:** el token de usuario de sistema sirve para operar la app; el token de cada **cliente** lo genera Embedded Signup al canjear el código y se guarda cifrado por clínica. No son el mismo token. Un Tech Provider usa tokens de negocio para los datos de sus clientes.

## 12. Qué se entrega a desarrollo y qué nunca entra al repositorio

| Dato | ¿Va al repo? | Dónde vive |
| --- | --- | --- |
| `App ID` | Sí, como configuración pública | `app.meta.app-id` / variable de entorno |
| `Configuration ID` | Sí, es público (lo usa el SDK en el navegador) | `app.meta.config-id` |
| Versión de Graph API | Sí | `app.meta.graph-version` |
| URL de webhook y `verify token` | El valor no | Variables de entorno del despliegue |
| `App Secret` | **Nunca** | Secreto del despliegue (se reutiliza el del webhook) |
| Token de usuario de sistema | **Nunca** | Secreto del despliegue |
| Token de cada clínica | **Nunca** (solo cifrado en base de datos) | `credenciales_whatsapp.token_cifrado` |
| PIN de 6 dígitos | **Nunca** en claro | Ver D7 en la especificación |

Los nombres definitivos de las variables son la decisión D12. El README de despliegue debe quedar actualizado antes de probar en producción.

## 13. Orden recomendado y dependencias

```text
Portafolio (1) → Verificación de negocio (2) ─┬→ Crear app (3) → Configuración básica (4)
                                               │
                                               ├→ Tech Provider (5) → Login/ES (6)
                                               │
                                               └→ Webhook (7) → App Review (8)
                                                                     ↓
                                                        Usuario de sistema (10)
                                                                     ↓
                                                          Prueba real de conexión
```

- Los pasos 3, 4 y 7 pueden avanzar mientras la verificación está en curso.
- Los videos del App Review se graban con la ruta manual actual; no esperan a B13.
- La conexión de una clínica real no puede probarse hasta tener Tech Provider + App Review aprobados.

## 14. Lista de verificación final

- [ ] Portafolio de negocio de la plataforma identificado.
- [ ] Negocio verificado (o decisión D10 tomada).
- [ ] App tipo Business con caso de uso WhatsApp.
- [ ] Icono, privacidad, términos, categoría y eliminación de datos configurados.
- [ ] Tech Provider onboarding completado.
- [ ] Dominios permitidos (producción y desarrollo) y `Configuration ID` capturados.
- [ ] Webhook verificado y `account_update` suscrito.
- [ ] `whatsapp_business_messaging` y `whatsapp_business_management` con Advanced access aprobados.
- [ ] Usuario de sistema con acceso a app, cuenta de WhatsApp y cuenta de mensajería.
- [ ] Secretos entregados por el canal del despliegue, no por el repositorio.
- [ ] Prueba de conexión con un número de prueba documentada (captura + IDs).

## 15. Fuentes

Todas consultadas el **2026-12-02**.

| Tema | URL |
| --- | --- |
| Cómo ser Tech Provider | https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/get-started-for-tech-providers |
| Embedded Signup: implementación | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/implementation/ |
| Embedded Signup: visión general | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/overview/ |
| Versiones de Embedded Signup | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/versions |
| Onboarding como Tech Provider | https://developers.facebook.com/documentation/business-messaging/whatsapp/embedded-signup/onboarding-customers-as-a-tech-provider |
| App Review | https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/app-review |
| Tokens de acceso | https://developers.facebook.com/documentation/business-messaging/whatsapp/access-tokens |
| Webhook `account_update` | https://developers.facebook.com/documentation/business-messaging/whatsapp/webhooks/reference/account_update |
| Verificación de negocio | https://developers.facebook.com/documentation/development/release/business-verification |
| Retiro de Access Verification | https://developers.facebook.com/blog/post/2026/10/09/retiring-access-verification-for-tech-provider-apps |
| Socios: Tech Provider vs. Solution Partner | https://developers.facebook.com/documentation/business-messaging/whatsapp/solution-providers/overview |
| Métodos de pago | https://www.facebook.com/business/help/488291839463771 |

**No verificable:** la lista exacta de documentos de verificación para Colombia (la página de ayuda respondió HTTP 400), los plazos reales de verificación de negocio y de App Review más allá del promedio publicado, y la disponibilidad de la verificación para una persona natural sin empresa constituida. Se marcan como decisiones abiertas o supuestos, no como hechos.
