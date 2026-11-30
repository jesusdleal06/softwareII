# Spec de mejoras — producto multi-clínica

**Origen:** lista de 20 tareas entregada por el equipo el 29/11/2026, equivalente a `Desarrollo/defectos.txt` con tres ítems añadidos (13, 14, 15).
**Método:** cada tarea se contrastó contra el código antes de escribir nada. Toda afirmación de estado lleva `path:line`; donde hubo duda se dice.
**Documento de estado:** propuesta de trabajo, no compromiso de entrega. La sección 5 explica qué exige cambio de requisitos y, por tanto, caso nuevo en el plan y fila en la tabla de control.

---

## 1. Resumen ejecutivo

De las 20 tareas, **cinco ya están resueltas**, **siete están a medias** y **siete no existen**. La tarea 11 no es implementación: pide dos skills de auditoría que este arnés no tiene instaladas.

| # | Tarea | Veredicto | Bloque |
|---|---|---|---|
| 0 | Validar el teléfono por webhook contra bots | PARCIAL | Identidad |
| 1 | Subida de logo (png/jpg), no solo URL | AUSENTE | Configuración |
| 2 | Pestañas en la configuración de la clínica | AUSENTE | Configuración |
| 3 | Selector de color con entrada hexadecimal | PARCIAL | Configuración |
| 4 | Zona horaria y código de país con catálogo sembrado | AUSENTE | Datos maestros |
| 5 | Destacar el procedimiento elegido al agendar | PARCIAL | Agendamiento |
| 6 | Estandarizar tipografía | **YA HECHA** | Marca pública |
| 7 | Colores corporativos por clínica | PARCIAL | Configuración |
| 8 | Logo o imagen en el pie público | AUSENTE | Marca pública |
| 9 | Permisos de la auxiliar sobre catálogo | **YA DECIDIDA** | Panel |
| 10 | Íconos en el navbar para Procedimientos y Personal | PARCIAL | Panel |
| 11 | Auditoría con skills «taste» e «impeccable» | NO APLICA | Calidad |
| 12 | Auditoría responsive mobile-first por vista | PARCIAL | Calidad |
| 13 | Correo de la clínica, 2FA, contraseña de aplicación y recordatorios por correo | AUSENTE | Identidad |
| 14 | Verificar por correo las direcciones que se registran | AUSENTE | Identidad |
| 15 | Cupos acordes a la duración del procedimiento | PARCIAL | Agendamiento |
| 16 | Revisar la vista «Mi perfil» | **YA HECHA** | Panel |
| 17 | Favicon propio de cada clínica | AUSENTE | Datos maestros |
| 18 | Modal del doctor sin información repetida | **YA HECHA** | Marca pública |
| 19 | Responsive de las tarjetas de horarios | **YA HECHA** | Configuración |

**La consecuencia de fondo:** las tareas que más pesan no son pantallas, son **capacidades que no existen**. No hay ninguna dependencia de correo en el backend (`Desarrollo/backend/build.gradle:20-40`), no hay verificación de direcciones y no hay catálogos de país ni de zona horaria. Tres tareas de la lista (13, 14 y buena parte de 0 y 17) dependen de eso.

---

## 2. E1 — Identidad y confianza

### 0. Validar el teléfono por webhook contra bots — PARCIAL

**Hoy.** El teléfono se prueba con un OTP por WhatsApp, no con un webhook. Códigos en `codigos_verificacion` (`V9__phone_verifications.sql:1`), endpoints `POST /api/v1/public/phone-verifications` y `/verify` (`PhoneVerificationCode.java:11-12`), código de 5 minutos y 3 intentos, token de un solo uso de 15 minutos (`VerificationToken.java:11`). Ya hay límites: 3 solicitudes por teléfono y 10 por IP cada hora (`RequestVerificationCodeService.java:60-68`). El único webhook es el receptor de eventos de Meta, que verifica HMAC y clínica pero **no escribe nada** (`WhatsAppWebhookService.java:10-12,38`).

**Brecha.** Ningún webhook marca un teléfono como verificado. Y los dos puntos de entrada más expuestos —`POST /api/v1/public/appointments` y la consulta de disponibilidad— no tienen límite propio ni captcha.

**Propuesta.** Separar dos problemas que la tarea mezcla: (a) *prueba de posesión del número*, que ya existe por OTP; (b) *freno a automatización*, que no existe y no se resuelve con un webhook. Para (b), límite por IP y por huella en el alta y en la disponibilidad, con el mismo mecanismo que ya usa la verificación. Si se quiere un webhook de estado de entrega (Meta reporta `sent`/`delivered`/`failed`), hoy el receptor lo recibe y lo descarta: persistir ese estado es trabajo aparte y pequeño.

**Decisión que exige.** Qué significa «webhook» aquí: estado de entrega de Meta, o proveedor externo de validación de números. Y confirmar que el alta pública lleva límite propio.

**Plan.** Cambia comportamiento observable (rechazos por límite) ⇒ casos nuevos y fila de control.

### 13. Correo de la clínica, 2FA y recordatorios por correo — AUSENTE

**Hoy.** Las credenciales de WhatsApp son la plantilla a imitar: filas por clínica en `credenciales_whatsapp` (`V10__clinics.sql:44-54`), token cifrado con AES-GCM y clave `APP_CREDENTIALS_KEY` (`AesGcmCredentialCipher.java:24`), servicios de guardado y lectura con caché de 60 s (`SaveClinicWhatsAppCredentialsService.java:49`), pantalla en `clinic-whatsapp-form.ts:100-180`. Los recordatorios salen por el puerto `ReminderSender` (`ReminderSender.java:5`) con una sola implementación, la de WhatsApp (`WhatsAppReminderSender.java:37`), cableada en `ReminderConfig.java:43-48`.

**Brecha.** No hay campo de correo en el alta de clínica (`CreateClinicRequest.java:9-36`), no hay dependencia de correo en `build.gradle`, no hay 2FA para el personal ni almacenamiento de contraseña de aplicación, y un recordatorio solo lleva teléfono (`ReminderMessage.java:7-15`).

**Propuesta por fases, porque esto no es una tarea sino una capacidad.**

1. **Transporte.** Añadir correo al puerto existente: segunda implementación de `ReminderSender` y un `EmailSender` con `spring-boot-starter-mail`. El puerto ya está pensado para esto; no hay que rediseñar los recordatorios.
2. **Credenciales.** Tabla hermana de `credenciales_whatsapp` para el buzón de cada clínica, con el mismo cifrado y la misma pantalla de plataforma. Contraseña de aplicación SMTP, nunca la del usuario.
3. **Alta.** Campo de correo en la creación de clínica, y su verificación (tarea 14).
4. **2FA.** Alcanza a las cuentas del personal, no al buzón: es un segundo factor en el inicio de sesión, con su propio caso y su propia pantalla.
5. **Política de envío.** Decidir si el correo reemplaza al WhatsApp o convive con él, y con qué plantilla.

**Decisiones que exige.** Sustituir o acompañar al WhatsApp; SMTP con contraseña de aplicación o API de un proveedor; buzón por clínica o uno de plataforma; dónde se cifra el secreto; y quién activa el 2FA y si es obligatorio.

**Riesgo.** Es la tarea más grande de la lista y toca el único canal que hoy funciona. Merece su propia spec, no un ítem.

### 14. Verificar por correo las direcciones del registro — AUSENTE

**Hoy.** Las cuentas nacen activas: `POST /api/v1/staff` (`RegisterStaffService.java:40`), `POST /api/v1/users` (`RegisterUserService.java:31`), y el primer auxiliar en el alta de clínica (`ProvisionClinicService.java:61`). El correo es `usuarios.correo`, único por clínica (`V11__tenant_columns.sql:24-25`). El inicio de sesión solo comprueba contraseña (`LoginService.java`).

**Brecha.** No hay tabla de verificación, ni columna de estado, ni endpoint de envío o confirmación, ni caducidad, ni reenvío. **Un correo inventado hoy crea una cuenta que puede iniciar sesión.**

**Propuesta.** Token de un solo uso con caducidad, siguiendo el patrón de `tokens_verificacion` que ya existe para teléfonos. Estado en la cuenta y decisión de qué puede hacer mientras no esté verificada.

**Decisiones que exige.** Si una cuenta sin verificar no puede iniciar sesión o entra con permisos limitados; quién reenvía; si el administrador de plataforma del arranque y el primer auxiliar quedan exentos; y la caducidad del token.

**Dependencia.** Sin el transporte de la tarea 13 no se puede implementar. Va después.

---

## 3. E2 — Datos maestros de la clínica

### 4. Zona horaria y código de país con selector — AUSENTE

**Hoy.** Las dos columnas existen: `clinicas.zona_horaria` (por defecto `America/Bogota`) y `codigo_pais` (por defecto `57`, `V10__clinics.sql:8-9`). Se validan, no se catalogan: `ZoneId.of` y la expresión `^\+?\d{1,4}$` (`UpdateClinicSettingsService.java:165-175`). En la creación de clínica son campos de texto libre (`clinic-create-form.ts:200-216`) y en la configuración de la clínica **no se pueden editar**: se envían sin cambios y solo se muestran (`clinic-settings-page.ts:110`). No existe ninguna tabla de catálogo en las migraciones, y el proyecto ya tiene un `SelectField` sin usar aquí (`shared/ui/field.ts:167-212`).

**Propuesta.** Migración con catálogo de zonas horarias y de países con su prefijo, sembrado; los dos campos pasan a `select` en el alta y se vuelven editables en la configuración.

**Decisión que exige.** Fuente del catálogo: lista curada a mano, o volcado del sistema. Una lista curada es mantenible pero envejece; un volcado es fiel pero más grande.

### 17. Favicon por clínica — AUSENTE

**Hoy.** Es estático y siempre el mismo: `index.html:36-38`, con los archivos en `public/brand/`. Nada inyecta `<link rel="icon">` desde el código, y el alta de clínica no pide logo ni icono. El logo de la clínica llega solo como `branding.logoUrl` desde `/api/v1/public/clinic` y se pinta en el encabezado (`logo.ts:44-52`).

**Propuesta.** El favicon es el mismo artefacto que el logo, en otro tamaño: conviene resolverlo junto con la tarea 1. Se persiste la referencia, se inyecta el `<link rel="icon">` al cargar la marca de la clínica y se deja el actual como respaldo.

**Decisión que exige.** ¿Se sube un icono aparte, o se deriva del logo? Derivarlo exige redimensionar en el servidor; subirlo aparte es más explícito y más trabajo de pantalla.

---

## 4. E3 — Configuración de la clínica

Las cuatro tareas de este bloque viven en **una sola pantalla**: `/configuracion` → `ClinicSettingsPage` → `ClinicSettingsForm`, **un formulario largo con seis secciones** (Identidad, Contacto, Horario de atención, Horas de recordatorio, Marca, Texto de privacidad) y un único botón de guardar (`clinic-settings-form.ts:312-563`).

**Por eso van juntas y en este orden:** las pestañas (2) primero, y dentro de ellas el logo (1), el color (3) y los colores corporativos (7). Añadir campos y después reordenar es hacer el formulario dos veces.

### 2. Pestañas — AUSENTE
**Propuesta.** Repartir las seis secciones en pestañas, conservando un solo formulario y un solo guardado, para no romper la validación ni el endpoint que ya existen.
**Riesgo controlado.** Hoy hay una sola prueba de guardado; partir el formulario exige un caso por pestaña y una que compruebe que los cambios de una pestaña no se pierden al cambiar a otra.

### 1. Subida de logo — AUSENTE, con camino reutilizable
**Hoy.** El logo es una URL de texto (`clinic-settings-form.ts:522,533`), validada como `https://` o ruta del sitio (`:263`), guardada como `logo_url`/`logo_oscuro_url` (`V10__clinics.sql:35-36`).
**Reutilizable.** La foto del odontólogo ya hace exactamente esto: `PUT /api/v1/dentists/me/photo` con `MultipartFile` (`DentistProfileController.java:47-53`), 5 MiB, tipos por bytes mágicos (`DentistProfileService.java:18,46,62-72`), almacenamiento en Cloudinary (`CloudinaryImageStorage.java:19`), límites multipart en `application.properties:45-46`, y validación en el cliente (`dentist-profile.ts:39-43`).
**Propuesta.** Copiar ese camino, no inventar otro: endpoint multipart en `ClinicSettingsController`, servicio con las mismas validaciones y el mismo almacenamiento, y un campo de archivo junto al de URL, que se conserva.
**Nota sobre los tipos.** Lo que ya se acepta es JPEG, PNG y WebP; «jpg» es JPEG. Si se quiere admitir además GIF o SVG, hay que decirlo: el SVG exige saneado y no lo recomiendo.

### 3. Selector de color — PARCIAL
**Hoy.** Un solo color, campo de texto `#RRGGBB` con regex en cliente (`clinic-settings-form.ts:541-549,64`) y restricción equivalente en la base (`V10__clinics.sql:37`), por defecto `#0E7490` (`:88`). No hay ningún `<input type="color">` en todo el frontend.
**Propuesta.** Selector nativo sincronizado con el campo de texto, conservando la entrada hexadecimal y la validación actual. Es la tarea más barata del bloque.

### 7. Colores corporativos — PARCIAL, y con decisiones de diseño
**Hoy.** Hay **un** color por clínica (`color_primario`), que se aplica como variable `--clinic-primary` (`app.ts:33-38`, `clinic-branding.ts:17,120-127`) y se consume en `styles.css:197`. Dos reglas ya tomadas que la tarea debe respetar o cambiar a conciencia: el tema oscuro **ignora** el color de marca a propósito (`styles.css:357-360`), y un color que no supera contraste AA contra blanco **se descarta** (`clinic-branding.ts:99-108`).
**Propuesta.** Decidir primero cuántos tokens (¿primario y acento? ¿también superficie?) y si el tema oscuro pasa a respetarlos. Sin esa decisión, la tarea no se puede cerrar: hoy el sistema funciona precisamente porque usa un color y filtra los ilegibles.
**Riesgo.** Abrir la paleta a más tokens multiplica los colores que pueden romper el contraste. El filtro actual tendría que generalizarse a pares.

### 19. Responsive de las tarjetas de horarios — **YA HECHA**
Las tarjetas ya declaran `sm:` (`clinic-settings-form.ts:401-420`) y apilan en móvil. Lo único discutible es que en anchos `sm` conviven dos columnas fijas de `7rem` más el botón, que puede apretar en pantallas pequeñas. Recomiendo cerrar la tarea y, si acaso, convertir los `7rem` en `minmax()`.

---

## 5. E4 — Marca pública

### 8. Logo en el pie — AUSENTE
El pie público solo pinta texto: nombre, lema, contacto y horarios (`public-header.ts:44-105`). El logo ya está cargado en `branding.logoUrl` y se pinta en el encabezado (`logo.ts:44-56`), así que la tarea es de plantilla y prueba. **Barata.**

### 6. Estandarizar tipografía — **YA HECHA**
Hay una sola familia: Inter, autoalojada con dos `@font-face` (`styles.css:29-56`), sin enlaces a Google Fonts en `index.html`. Lo único fuera del sistema es la pila monoespaciada por defecto de Tailwind, que nunca se sobrescribió y se usa en cuatro sitios. Decidir si se sobrescribe esa pila es una decisión estética de cinco minutos, no una tarea.

### 18. Modal del doctor sin información repetida — **YA HECHA**
La tarjeta y el diálogo ya aplican la misma regla: la descripción solo se imprime cuando difiere de la especialidad (`landing-page.ts:249`, `dentist-detail-dialog.ts:55`). Queda un caso que ningún código puede adivinar: **datos** que repiten, por ejemplo un título académico igual a la especialidad, que sí se duplicaría (`:41-50` no deduplica contra títulos). Recomiendo cerrar la tarea y, si se quiere, añadir saneado en el origen (impedir que un título iguale la especialidad), que es una regla de negocio nueva.

---

## 6. E5 — Agendamiento

### 15. Cupos acordes a la duración — PARCIAL, y es la más delicada
**Hoy.** El backend lo hace bien: `AvailabilityCalculator.java:28-47` avanza mientras `inicio + duración <= fin del turno`, con intervalo de 30 minutos, alimentado por la duración real del procedimiento (`GetAvailabilityService.java:67-68`). El selector incluso lo dice al paciente («Solo se muestran horarios donde caben los N minutos…», `slot-picker.ts:303-306`).
**Brecha real.** El selector **no vuelve a filtrar cuando ya hay una hora elegida**: los cupos se piden por `${dentista}|${procedimiento}|${fecha}` (`slot-picker.ts:463-471`) y se pintan todos (`:441-448`). Con un procedimiento de 60 minutos, después de elegir las 08:00, la lista sigue ofreciendo las 08:30. Ninguna prueba cubre ese caso.
**Propuesta.** Al elegir una hora, ocultar las que se solapan con la elegida para el mismo día. El cálculo ya existe en el dominio (`availability.ts:68-77`), y conviene reutilizarlo en lugar de duplicarlo.
**Cuidado.** Es la tarea con más riesgo de regresión: toca el cálculo que ya está probado por `CP-RF04-01` a `CP-RF04-05` y por los casos de disponibilidad. Merece prueba propia y una corrida completa de agendamiento.

### 5. Destacar el procedimiento elegido — PARCIAL
El procedimiento seleccionado ya se tiñe con `border-primary bg-accent/60` (`slot-picker.ts:49,175-194`), pero **no lleva la marca de verificación que sí lleva la tarjeta del odontólogo** (`:133-135`), y el paso 2 no recuerda qué se eligió: el resumen aparece recién en el paso 3 (`appointment-summary.ts:80`). **Barata.**

---

## 7. E6 — Panel y permisos

### 9. ¿La auxiliar puede modificar procedimientos y personal? — **YA DECIDIDA**
No es una pregunta abierta. `Desarrollo/backend/docs/development-prompt.md:183` y `:185` establecen que el catálogo —odontólogos, horarios, procedimientos y usuarios— pertenece al rol `AUXILIAR`, y el README repite la matriz de 403. El código lo cumple: escritura de esos recursos exige `AUXILIAR` (`SecurityConfig.java:188-193`) y las pantallas están restringidas por sección (`staff-sections.ts:22-35`, `staff-access.ts:40`). **Lo que conviene es verificar la coherencia entre documento y código con una prueba, no reabrir la decisión.**

### 10. Íconos en el navbar — PARCIAL
`staff-shell.ts` mapea íconos para cinco secciones y deja `procedimientos` y `personal` sin ícono (`:60-142`). Lucide ya es dependencia (`package.json:19`). Es añadir dos casos en dos plantillas. **Muy barata.**

### 16. «Mi perfil» — **YA HECHA**
La página edita nombres, apellidos, foto, títulos y descripción, con medidor de completitud y vista previa (`dentist-profile-page.ts`), y sus endpoints están cableados (`clinic-api.ts:104-127`). Recomiendo cerrarla con una verificación funcional registrada, no con código.

---

## 8. E7 — Calidad transversal

### 11. Auditoría con skills «taste» e «impeccable» — NO APLICA
Esas dos skills no están instaladas en este entorno, así que la instrucción no se puede ejecutar tal cual. Alternativas, en orden de utilidad: (a) auditoría de componentes contra el sistema de diseño existente —espaciado, foco, contraste, estados vacíos— con las skills `gentle-design` y `gentle-ui-design` que sí están disponibles; (b) auditoría de accesibilidad con axe, que ya corre en `CP-RNF02-02`. Recomiendo (a) + (b) y decir en el acta qué skills se usaron.

### 12. Auditoría responsive por vista — PARCIAL
Hay **14 vistas**; **13 ya declaran puntos de quiebre**. La excepción es la página de configuración de la clínica: su contenedor no tiene ninguno (`clinic-settings-page.ts:62`), aunque el formulario que contiene sí. Ya existe una prueba de desbordamiento horizontal en dos tamaños (`CP-RNF01-02`, `rnf01-compatibility.spec.ts:8-25`, 1366×768 y 360×640) y una del menú móvil (`staff-shell.spec.ts:122`).

**Propuesta.** Convertir la auditoría en una prueba, no en un documento: extender `CP-RNF01-02` a cada vista pública y de panel, y arreglar lo que salga. Un acta sin prueba envejece; una prueba no.

---

## 9. Orden de ataque propuesto

El orden no sigue la numeración de la lista, sino las dependencias:

| Fase | Tareas | Por qué |
|---|---|---|
| **1. Desbloquear** | 4, 13 (transporte y credenciales) | Sin catálogos y sin correo saliente, cuatro tareas de la lista no pueden existir |
| **2. Verificar identidad** | 14, 0 | La verificación de correos depende de la fase 1; el freno a bots comparte la infraestructura de límites |
| **3. Reordenar la configuración** | 2, 1, 3, 17, 7 | Una sola pasada por el formulario y sus pruebas; el favicon se resuelve con el logo |
| **4. Marca pública** | 8, 5, 15 | Baratas y visibles, con la 15 al final por su riesgo de regresión |
| **5. Panel** | 10, 12 | Cosmético y de cierre |
| **6. Auditorías** | 11, 12 (prueba) | Solo cuando las vistas ya no se muevan |

**Y cinco tareas a cerrar sin código:** 6, 9, 16, 18 y 19. Ya están hechas o decididas; lo que falta es registrarlo para que dejen de figurar como pendientes.

---

## 10. Impacto en el plan de pruebas y en la tabla de control

Por la regla del proyecto, toda tarea que cambie comportamiento observable exige **caso nuevo en la sección 12** y **fila en la tabla de control de cambios**. Afectadas:

| Tarea | Qué requiere |
|---|---|
| 0 | Caso de límite por IP en el alta y la disponibilidad; mensaje exacto del rechazo |
| 4 | Caso de catálogo: zona horaria inválida por selector, no por texto libre |
| 1 | Caso de subida: tipo no admitido, tamaño excedido, URL conservada |
| 13 | Plan propio: es una capacidad nueva, no un ítem |
| 14 | Caso de cuenta sin verificar y de reenvío |
| 15 | Caso de solape con la hora ya elegida (60 minutos, 08:00 elegida, 08:30 no ofrecida) |
| 17 | Caso de favicon por clínica y respaldo |
| 7 | Caso de contraste con la paleta ampliada |

**Faltantes que no son tareas nuevas:** la 6, 9, 16, 18 y 19 no necesitan caso nuevo; necesitan que se registre su cierre.

---

## 11. Lo que este documento no decide

- Cuántos colores corporativos (tarea 7) y si el tema oscuro los respeta.
- Si el correo reemplaza al WhatsApp o convive con él (tarea 13).
- Qué puede hacer una cuenta con el correo sin verificar (tarea 14).
- Si el favicon se deriva del logo o se sube aparte (tarea 17).
- Qué significa «webhook» en la tarea 0.

Cada una es una decisión de producto. Ninguna se resolvió aquí por conveniencia.
