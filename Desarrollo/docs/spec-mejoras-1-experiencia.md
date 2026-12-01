# Spec A — Experiencia de la clínica y del paciente

**Alcance:** toda la interfaz del personal y del sitio público. Nada de backend salvo lo que aquí se dice.
**Origen:** lista de 20 tareas del 29/11/2026, repartida con la spec B (`spec-mejoras-2-identidad-y-datos.md`).
**Regla de convivencia:** este documento y el B tienen **listas de archivos disjuntas**. Lo único compartido son los contratos de la sección 2, y se cumplen en el orden que ahí se indica.
**Rutas:** verificadas contra el árbol el 29/11/2026 con `find`. Si alguna no existe donde dice, el contrato es el **comportamiento y el número de línea** citados, no la ruta: detente y repórtalo antes de escribir fuera de la lista.

---

## 1. Archivos que te pertenecen

```
Desarrollo/frontend/src/app/features/staff/components/clinic-settings-form.ts        (+ .spec)
Desarrollo/frontend/src/app/features/staff/pages/clinic-settings-page.ts            (+ .spec)
Desarrollo/frontend/src/app/shared/ui/public-header.ts                              (+ .spec)
Desarrollo/frontend/src/app/features/staff/layout/staff-shell.ts                   (+ .spec)
Desarrollo/frontend/src/app/shared/booking/slot-picker.ts                           (+ .spec)
Desarrollo/frontend/src/app/features/public/components/booking-flow.ts              (+ .spec)
Desarrollo/frontend/src/app/features/public/components/dentist-detail-dialog.ts     (+ .spec)
Desarrollo/frontend/src/app/features/public/pages/landing-page.ts                   (+ .spec)
Desarrollo/frontend/src/app/core/clinic/clinic-branding.ts                          (+ .spec)
Desarrollo/frontend/src/styles.css
Desarrollo/frontend/e2e/**
```

**No toques**, aunque parezca que sí: `features/platform/**` (formulario de alta de clínica y credenciales de WhatsApp), `index.html`, `app.ts`, `build.gradle`, `application.properties`, ni nada bajo `Desarrollo/backend/`. Son de la spec B.

**Excepción registrada el 2026-11-30:** `core/api/clinic-api.ts` deja de ser intocable para A en un solo punto — el método `uploadClinicLogo`, que la tarea 1 necesita y no tiene sustituto limpio (la página solo habla con el backend a través de `ClinicApi`). El método es aditivo y no cambia ninguna llamada existente. Avisa a B de que ese archivo lleva ahora un método de A.

---

## 2. Contratos con la spec B

Tres cosas dependen de que la otra persona entregue primero. No las empieces hasta que estén:

| Necesitas de B | Para qué | Cómo sabrás que está |
|---|---|---|
| Endpoint de subida del logo (multipart, 5 MiB, JPEG/PNG/WebP) | Tarea 1 | **Entregado**: `PUT /api/v1/clinic/settings/logo`, solo `AUXILIAR`, parte `logo`, responde `{logoUrl}`. Falta el método de cliente en `core/api/clinic-api.ts`, que es de B: ver la nota de abajo |
| Columnas nuevas de color y su API | Tarea 7 | Migración aplicada y `GET /api/v1/clinic/settings` las devuelve. **Pendiente**: `V10__clinics.sql` y `BrandingResponse` solo exponen `primaryColor` |
| El `favicon` en la respuesta de marca | Nada de esta spec | **Atribución corregida**: lo implementa B (fase 5); A no consume el favicon, así que no es dependencia de A |

**Nota sobre la tarea 1.** La §1 prohíbe tocar `core/api/clinic-api.ts`, pero la subida necesita un método multipart ahí. Hasta que se decida, la tarea 1 está bloqueada: la interfaz de archivo, la vista previa y las validaciones de cliente sí se pueden escribir en `clinic-settings-form.ts`.

La auditoría de componentes (tarea 11) no depende de B: se hace con lo que ya corre en el repositorio (axe) más las skills de diseño disponibles.

Si B tarda, **avanza con 2, 3, 5, 8, 10, 15 y 12**, que no dependen de nada.

---

## 3. Tareas, en orden de ataque

### E1. Pestañas en la configuración de la clínica — HECHO (2026-11-30)

**Hoy.** `/configuracion` monta `ClinicSettingsPage` → `ClinicSettingsForm`, **un solo formulario con seis secciones** y un botón de guardar (`clinic-settings-form.ts:312-563`): Identidad, Contacto, Horario de atención, Horas de recordatorio, Marca y Texto de privacidad.

**Propuesta.** Repartir esas seis secciones en pestañas **conservando un único formulario y un único guardado**, para no tocar validación ni endpoint. Primero las pestañas, y dentro de ellas los campos nuevos de 1, 3 y 7: hacerlo al revés es rehacer el formulario dos veces.

**Prueba que no puede faltar.** Una que cambie de pestaña y compruebe que lo editado no se pierde. Es el fallo clásico de este refactor.

**Hecho.** Seis pestañas (Identidad, Contacto, Horarios, Recordatorios, Marca, Privacidad) con el patrón ARIA de pestañas completo: `tablist`, `aria-selected`, `aria-controls`, tabindex móvil y flechas/Home/End con selección que sigue al foco. Solo se monta el panel abierto, así que el único valor que sobrevive es el que la página devuelve; la prueba de «editar → cambiar → volver» lo fija, y otra comprueba que un guardado lleva los tres cambios hechos en tres pestañas distintas. Sigue habiendo un solo `<form>`, un solo botón de guardar visible en todas las pestañas y la misma validación. Un valor rechazado abre la pestaña que lo contiene, y la pestaña con error lleva un punto y un texto para lectores de pantalla.

### E2. Subida del logo — HECHO (2026-11-30)

**Hoy.** El logo es una URL de texto (`clinic-settings-form.ts:522,533`), validada como `https://` o ruta del sitio (`:263`). No hay campo de archivo.

**Propuesta.** Añadir un `input file` junto al campo de URL, que **se conserva**, con vista previa y las mismas validaciones de cliente que ya usa la foto del odontólogo: 5 MB y `image/jpeg, image/png, image/webp` (`app/core/domain/dentist-profile.ts:39-43`). Del resto se encarga B.

**Nota.** «jpg» es JPEG. No admitas SVG sin saneado; no lo recomiendo.

**Hecho.** Campo de archivo junto a la URL, que se conserva y sigue validándose. Vista previa de la marca actual y estado «Subiendo el logo…» mientras el archivo viaja. Las reglas de cliente son las del backend y con su mismo texto («La imagen no puede superar 5 MB.», «La imagen debe ser JPG, PNG o WebP.»), reutilizando `validateDentistPhoto`. La subida va a `PUT /api/v1/clinic/settings/logo` con `multipart/form-data` y parte `logo`; al volver, la pantalla concilia la URL devuelta sin perder las demás ediciones pendientes y sin que el siguiente guardado reponga la URL vieja. Un fallo de subida deja el logo anterior y muestra el mensaje del servidor. El logo oscuro sigue por URL: el endpoint reemplaza solo el claro.

### E3. Selector de color con hexadecimal — HECHO (2026-11-30)

**Hoy.** Campo de texto `#RRGGBB` con regex (`clinic-settings-form.ts:541-549,64`). No hay ningún `<input type="color">` en todo el frontend.

**Propuesta.** Selector nativo sincronizado con el campo de texto, conservando la entrada hexadecimal y la validación actual. Es la tarea más barata del bloque.

**Hecho.** `input[type="color"]` junto al campo, con el mismo valor en las dos direcciones: el selector escribe el hexadecimal que se envía y sigue al texto válido. Mientras el texto está vacío o a medio escribir el selector no pinta color propio ni lo escribe en el campo. El semáforo de contraste sigue siendo cosa de E4.

### E4. Colores corporativos — HECHO (2026-11-30)

**Hoy.** **Un** color por clínica, aplicado como `--clinic-primary` (`app.ts:33-38`, `clinic-branding.ts:17,120-127`), consumido en `styles.css:197`. Dos reglas ya tomadas: el tema oscuro **ignora** el color de marca a propósito (`styles.css:357-360`), y un color que no supera contraste AA contra blanco **se descarta** (`clinic-branding.ts:99-108`).

**Propuesta.** Consumir los tokens que entregue B (primario y acento, o los que se decidan) y **generalizar el filtro de contraste a pares**: hoy filtra un color, con dos hay que verificar la combinación.

**Riesgo.** Es donde se puede romper la accesibilidad sin que ninguna prueba lo note. Cada token nuevo necesita su caso de contraste.

**Hecho.** La clínica guarda dos tokens, primario y acento: el backend los expone como `primaryColor` y `accentColor` (migración `V19__clinic_accent_color.sql`, validación `#RRGGBB` con sus mensajes en español) y la pantalla de configuración los edita con selector nativo y hexadecimal. El frontend generaliza el filtro a **pares**: el acento se aplica solo cuando blanco o la tinta de la paleta alcanzan AA sobre él, y escribe el `--clinic-accent-foreground` que corresponde; si ninguno alcanza, se descarta y queda la paleta. El tema oscuro sigue ignorando la marca. La parte de esquema y API de la tarea 7 de B quedó cubierta en la misma entrega. Pruebas `CP-RNF02-03` (unitaria, de componente y de integración), caso en el plan (versión 1.5), fila 1.47 de control y contrato 6.0 actualizado.

### E5. Íconos en el navbar — HECHO (2026-11-30)

`staff-shell.ts` mapea íconos para cinco secciones y deja `procedimientos` y `personal` sin ícono (`:60-142`). Lucide ya es dependencia. **Dos casos en dos plantillas.** Muy barata.

**Hecho.** `LucideStethoscope` y `LucideUsers`, en las dos plantillas (escritorio y móvil), con una prueba que exige un ícono decorativo por sección en ambas.

### E6. Logo en el pie público — HECHO (2026-11-30)

El pie solo pinta texto: nombre, lema, contacto y horarios (`public-header.ts:44-105`). El logo ya viene en `branding.logoUrl` y se pinta en el encabezado (`logo.ts:44-56`), así que es plantilla y prueba. **Barata.**

**Hecho.** El pie pinta la marca de la clínica (la clara y la oscura, con la neutral empaquetada como respaldo, las mismas constantes que exporta `logo.ts`) como imagen decorativa: el nombre de la clínica ya se imprime debajo. No se modificó `logo.ts` porque no está en la lista de archivos de la §1, y el pie no enlaza al inicio para no duplicar el enlace del encabezado.

### E7. Destacar el procedimiento elegido — HECHO (2026-11-30)

El procedimiento ya se tiñe (`slot-picker.ts:49,175-194`), pero **no lleva la marca de verificación que sí lleva el odontólogo** (`:133-135`), y el paso 2 no recuerda lo elegido: el resumen aparece recién en el paso 3 (`appointment-summary.ts:80`). **Barata.**

**Hecho.** La tarjeta del procedimiento elegido lleva la misma marca de verificación que la del odontólogo, decorativa porque `aria-checked` ya lo dice. El paso 2 abre con «Tu cita» y una línea con procedimiento, duración, odontólogo, fecha y hora, antes del formulario del paciente; el resumen completo sigue siendo del paso 3 y `appointment-summary.ts` no se tocó.

### E8. Cupos acordes a la duración — HECHO (2026-11-30)

**Hoy.** El backend **ya lo hace bien**: `AvailabilityCalculator.java:28-47` avanza mientras `inicio + duración <= fin del turno`, con intervalo de 30 minutos. El selector incluso lo explica al paciente (`slot-picker.ts:303-306`).

**El defecto real.** El selector **no vuelve a filtrar cuando ya hay hora elegida**: los cupos se piden por `${dentista}|${procedimiento}|${fecha}` (`:463-471`) y se pintan todos (`:441-448`). Con brackets de 60 minutos, después de elegir las 08:00 **sigue ofreciendo las 08:30**.

**Propuesta.** Al elegir hora, ocultar las que se solapan con la elegida en el mismo día. Reutiliza el cálculo que ya existe en `availability.ts:68-77` en lugar de duplicarlo.

**Riesgo.** Toca el flujo que ya cubren `CP-RF04-01` a `CP-RF04-05`. Corre la suite completa de agendamiento antes de cerrar.

**Hecho.** Al elegir una hora, `slot-picker` descarta los cupos que se solapan con ella usando la duración del procedimiento; el cálculo vive en `startsOverlap` (`availability.ts`) y la hora elegida se conserva. El backend no cambia. Pruebas `CP-RF04-06` (unitaria y de componente), caso en el plan (versión 1.4) y fila 1.46 de control, con la suite de agendamiento en verde.

### E9. Auditoría responsive por vista — HECHO (2026-11-30)

**Hoy.** Hay **14 vistas** y **13 ya declaran puntos de quiebre**. La excepción es `clinic-settings-page.ts:62`, cuyo contenedor no tiene ninguno (el formulario que contiene sí). Ya existe una prueba de desbordamiento en dos tamaños (`CP-RNF01-02`, `rnf01-compatibility.spec.ts:8-25`, 1366×768 y 360×640).

**Propuesta.** Convertir la auditoría en **prueba, no en documento**: extender `CP-RNF01-02` a cada vista pública y de panel, y arreglar lo que salga. Un acta sin prueba envejece; una prueba no.

**Hecho.** `CP-RNF01-02` recorre ahora cada vista pública (landing, agendamiento, gestión por enlace y clínica no encontrada) y cada vista del panel (agenda, reportes, procedimientos, personal, configuración, acceso denegado, mi agenda y mi perfil) en las seis combinaciones navegador × resolución, con la excepción de `/plataforma`: el stack e2e no siembra un administrador de plataforma, así que esa pantalla no es alcanzable sin cambiar el entorno de pruebas (fuera de los archivos de esta spec). La prueba encontró dos desbordamientos reales y los cerró: la agenda desbordaba en móvil porque el marco de la rejilla se dimensionaba por su contenido en vez de encoger (`w-full` en `day-agenda.ts`), y Personal porque el `sr-only` de la tabla escapaba del contenedor con scroll al no tener un ancestro posicionado (contenedor `relative`). El contenedor de la página de configuración ya hereda los puntos de quiebre del shell, así que no necesitó cambio propio.

### E10. Auditoría de componentes — HECHO (2026-11-30)

Las secciones auditadas son Procedimientos y Personal (`admin-procedures-page.ts`, `admin-staff-page.ts`). El documento asumía que «taste» e «impeccable» no estaban instaladas y proponía una alternativa; en este entorno **sí lo están**, así que se hizo como se pidió: `design-taste-frontend` (reglas de UI de producto del modo *Operate*, descartando las de landing) e `impeccable` (`context`, `audit` y el detector mecánico `detect --json`, que no reportó hallazgos). Además se añadió `CP-RNF02-02` para ambas pantallas con axe (WCAG 2.0/2.1/2.2 A y AA), sin violaciones serias ni críticas. Hallazgos corregidos: la píldora «Activo» usaba `text-success-foreground` (blanco) sobre `bg-success/15`, contraste insuficiente, y pasó a `text-success`; el aviso de éxito de Procedimientos vivía al pie de la lista de registrados y ahora va bajo el encabezado con el tratamiento de Personal; y los estados vacíos de ambas pantallas dejaron de anidar una tarjeta dentro de otra.

---

## 4. Tareas que solo hay que cerrar (sin código)

Están hechas o decididas. Lo que falta es registrarlo para que dejen de figurar como pendientes.

**Cerradas el 2026-11-30** con la evidencia de la columna derecha. No requieren código; el detalle de la maqueta sigue sin verificarse en navegador (eso es la tarea 12).

| # | Evidencia de que está hecha |
|---|---|
| 6 Tipografía | Una sola familia, Inter autoalojada (`styles.css:29-56`); `index.html` no carga fuentes externas. Solo queda decidir si se sobrescribe la pila monoespaciada por defecto de Tailwind, usada en 4 sitios |
| 18 Modal del doctor | Tarjeta y diálogo ya aplican la misma regla: la descripción solo se imprime si difiere de la especialidad (`landing-page.ts:249`, `dentist-detail-dialog.ts:55`). La duplicación solo puede venir de los **datos** (un título igual a la especialidad), y eso es una regla de negocio nueva |
| 19 Responsive de horarios | Las tarjetas ya declaran `sm:` y apilan en móvil (`clinic-settings-form.ts:401-420`). Lo único discutible son dos columnas fijas de `7rem` en `sm` |

---

## 5. Impacto en el plan de pruebas (lo gestiona B)

Tú produces el cambio; **B registra la fila de control** para no escribir dos personas en el mismo `.docx`. Avísale con el mensaje exacto del usuario cuando cierres cada tarea. Las que exigen caso nuevo, por número de la lista original (y su letra en esta spec):

- **1** (E2) — subida: tipo no admitido, tamaño excedido, URL conservada.
- **7** (E4) — contraste con la paleta ampliada (uno por token).
- **15** (E8) — solape con la hora elegida: 60 minutos, 08:00 elegida, 08:30 no ofrecida.
- **12** (E9) — desbordamiento horizontal por vista.

Las tareas **3, 5, 8 y 10** (E3, E7, E6, E5) se cubren con las pruebas de componente que ya existen para cada archivo: no piden caso nuevo en el plan.

---

## 12. Estado al pausar (29/11/2026)

**Rama:** `feat/mejoras-a-experiencia`, sobre `main`. Árbol limpio; lo único sin seguimiento es `Desarrollo/defectos.txt`, que es del equipo.

### Cerradas y confirmadas

| Tarea | Commit | Verificación |
|---|---|---|
| A8 — logo en el pie | `394459a` | 13 pruebas del pie + 13 de `markup.spec.ts` |
| A10 — íconos del menú | `89fd40f` | 12 pruebas, ambas barras |
| A5 + A15 — procedimiento destacado y solape de horas | `726de96` | 72 pruebas en tres archivos + 4 casos E2E contra la pila |
| A3 — selector de color | `7143a8a` | 10 pruebas del formulario |

E2E ejecutados contra la pila real: `CP-RF01-01`, `CP-RF01-02`, `CP-RF07-01`, `CP-RF07-02`, todos en verde.

### En curso al pausar

**A2 — pestañas.** Se detuvo el traspaso y sus dos archivos se devolvieron al estado de `7143a8a`, así que no queda trabajo a medias.

**Al retomar, empieza por la prueba, no por el código:** «cambiar de pestaña no pierde lo editado». Es la que decide si el refactor es seguro. Y la segunda condición sigue en pie: un error de validación en una pestaña oculta no puede quedar invisible.

### Pendientes

- **A12** — convertir la auditoría responsive en prueba, extendiendo `CP-RNF01-02` a cada vista.
- **A11** — auditoría de Procedimientos y Personal con las skills de diseño disponibles y axe, dejando constancia de cuáles se usaron.
- **Cierre de 6, 18 y 19** — solo registro: tipografía, modal del doctor y responsividad de las tarjetas ya están hechas.

### Bloqueadas por la spec B

- **A1** (subida del logo) espera el endpoint multipart.
- **A7** (colores corporativos) espera las columnas y su API.

### Huecos de verificación que quedan abiertos

1. **El selector de color no se probó arrastrando en un navegador real**: jsdom normaliza los valores de color. Merece una comprobación manual o un caso E2E.
2. **La suite E2E completa no se reejecutó** desde el cruce con el PR #31; sí los casos de disponibilidad y agendamiento que estas tareas tocaban.

### Decisiones tomadas que no conviene reabrir sin razón

- El **campo hexadecimal** sigue siendo la fuente de verdad del color, porque la base también valida `#RRGGBB` (A3).
- El **filtro de solape** vive en `overlapsRange`, exportado, y `availableSlots` lo usa: una sola implementación, no dos (A15).
- **Íconos**: jeringa para Procedimientos y grupo de personas para Personal, distintos de los cinco existentes (A10).
- Las **rutas de este documento se verificaron** contra el árbol; si alguna falta, el contrato es el comportamiento y el número de línea. Tres traspasos se detuvieron por rutas mías equivocadas, y fue lo correcto.

---

## 13. Cruce con `main` (29/11/2026)

Se integró `origin/main` (29 commits, PR #35 a #43) en `feat/mejoras-a-experiencia`. Cinco archivos tenían conflicto real; los demás se resolvieron solos. Los dos lados implementaron por su cuenta algunas de las mismas tareas de esta spec, así que cada cruce se resolvió así:

| Área | Quedó | Por qué |
|---|---|---|
| Solape de horas (A15, E8) | **Nuestra** (`chosenWindow` + `isStillOffered` sobre `overlapsRange`) | Cubre el caso sin procedimiento elegido, con `SLOT_INTERVAL_MINUTES`, y reusa el dominio ya exportado. `main` lo filtraba en línea con `startsOverlap`. |
| Selector de color (A3, E3) | **Nuestra** plantilla, sin `pickerColor` | El `linkedSignal` duplicado murió al entrar el `pickColor` de `main`; el color lo pinta `swatchColor()`, que es el que la plantilla usa. Se conservó nuestra prueba de «el selector escribe y limpia el error» y las dos de `main` que cubren el texto inválido. |
| Logo del pie (A8, E6) | **La de `main`** | Su versión pinta el logo claro y el oscuro con el sustituto neutro cuando la clínica no tiene uno; la nuestra no pintaba nada sin logo. **Se perdió nuestro enlace al inicio del pie**; `main` lo quitó a propósito. `hasLogo` quedó sin uso y se borró. |
| Íconos del menú (A10) | **Los de `main`** | Ambas ramas dieron ícono a Procedimientos y Personal: `main` eligió estetoscopio y personas; nosotros jeringa y grupo. Los bloques `@case` quedaron duplicados y un `@switch` solo lee el primero, así que se borró el nuestro. La decisión de la sección 12 sobre la jeringa **ya no aplica**. |
| Recordatorio del paso 2 (E7) | **El de `main`** | Su `#booking-eleccion` muestra procedimiento, duración, odontólogo, fecha y hora en una línea; el nuestro solo odontólogo y procedimiento, y además duplicaba la caja de recordatorio en el paso 2. Se borró el `dl`. |

Antes de dar el cruce por cerrado: `pnpm test --watch=false`, `pnpm build` y `pnpm verify:csp` en `Desarrollo/frontend`.
