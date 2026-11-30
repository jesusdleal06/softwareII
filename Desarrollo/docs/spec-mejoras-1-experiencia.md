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
Desarrollo/frontend/src/app/features/staff/layout/staff-shell.ts                           (+ .spec)
Desarrollo/frontend/src/app/shared/booking/slot-picker.ts                            (+ .spec)
Desarrollo/frontend/src/app/features/public/components/booking-flow.ts              (+ .spec)
Desarrollo/frontend/src/app/features/public/components/dentist-detail-dialog.ts     (+ .spec)
Desarrollo/frontend/src/app/features/public/pages/landing-page.ts                   (+ .spec)
Desarrollo/frontend/src/app/core/clinic/clinic-branding.ts                          (+ .spec)
Desarrollo/frontend/src/styles.css
Desarrollo/frontend/e2e/**
```

**No toques**, aunque parezca que sí: `features/platform/**` (formulario de alta de clínica y credenciales de WhatsApp), `core/api/clinic-api.ts`, `index.html`, `app.ts`, `build.gradle`, `application.properties`, ni nada bajo `Desarrollo/backend/`. Son de la spec B.

---

## 2. Contratos con la spec B

Tres cosas dependen de que la otra persona entregue primero. No las empieces hasta que estén:

| Necesitas de B | Para qué | Cómo sabrás que está |
|---|---|---|
| Endpoint de subida del logo (multipart, 5 MiB, JPEG/PNG/WebP) | Tarea 1 | La ruta responde 200 con la URL y B lo avisa |
| Columnas nuevas de color y su API | Tarea 7 | Migración aplicada y `GET /api/v1/clinic/settings` las devuelve |
| El `favicon` en la respuesta de marca | Nada tuyo: lo consume B | — |

Si B tarda, **avanza con 2, 3, 5, 8, 10, 15 y 12**, que no dependen de nada.

---

## 3. Tareas, en orden de ataque

### E1. Pestañas en la configuración de la clínica — AUSENTE

**Hoy.** `/configuracion` monta `ClinicSettingsPage` → `ClinicSettingsForm`, **un solo formulario con seis secciones** y un botón de guardar (`clinic-settings-form.ts:312-563`): Identidad, Contacto, Horario de atención, Horas de recordatorio, Marca y Texto de privacidad.

**Propuesta.** Repartir esas seis secciones en pestañas **conservando un único formulario y un único guardado**, para no tocar validación ni endpoint. Primero las pestañas, y dentro de ellas los campos nuevos de 1, 3 y 7: hacerlo al revés es rehacer el formulario dos veces.

**Prueba que no puede faltar.** Una que cambie de pestaña y compruebe que lo editado no se pierde. Es el fallo clásico de este refactor.

### E2. Subida del logo — AUSENTE en el cliente

**Hoy.** El logo es una URL de texto (`clinic-settings-form.ts:522,533`), validada como `https://` o ruta del sitio (`:263`). No hay campo de archivo.

**Propuesta.** Añadir un `input file` junto al campo de URL, que **se conserva**, con vista previa y las mismas validaciones de cliente que ya usa la foto del odontólogo: 5 MB y `image/jpeg, image/png, image/webp` (`app/core/domain/dentist-profile.ts:39-43`). Del resto se encarga B.

**Nota.** «jpg» es JPEG. No admitas SVG sin saneado; no lo recomiendo.

### E3. Selector de color con hexadecimal — PARCIAL

**Hoy.** Campo de texto `#RRGGBB` con regex (`clinic-settings-form.ts:541-549,64`). No hay ningún `<input type="color">` en todo el frontend.

**Propuesta.** Selector nativo sincronizado con el campo de texto, conservando la entrada hexadecimal y la validación actual. Es la tarea más barata del bloque.

### E4. Colores corporativos — PARCIAL, y la más delicada del bloque

**Hoy.** **Un** color por clínica, aplicado como `--clinic-primary` (`app.ts:33-38`, `clinic-branding.ts:17,120-127`), consumido en `styles.css:197`. Dos reglas ya tomadas: el tema oscuro **ignora** el color de marca a propósito (`styles.css:357-360`), y un color que no supera contraste AA contra blanco **se descarta** (`clinic-branding.ts:99-108`).

**Propuesta.** Consumir los tokens que entregue B (primario y acento, o los que se decidan) y **generalizar el filtro de contraste a pares**: hoy filtra un color, con dos hay que verificar la combinación.

**Riesgo.** Es donde se puede romper la accesibilidad sin que ninguna prueba lo note. Cada token nuevo necesita su caso de contraste.

### E5. Íconos en el navbar — PARCIAL

`staff-shell.ts` mapea íconos para cinco secciones y deja `procedimientos` y `personal` sin ícono (`:60-142`). Lucide ya es dependencia. **Dos casos en dos plantillas.** Muy barata.

### E6. Logo en el pie público — AUSENTE

El pie solo pinta texto: nombre, lema, contacto y horarios (`public-header.ts:44-105`). El logo ya viene en `branding.logoUrl` y se pinta en el encabezado (`logo.ts:44-56`), así que es plantilla y prueba. **Barata.**

### E7. Destacar el procedimiento elegido — PARCIAL

El procedimiento ya se tiñe (`slot-picker.ts:49,175-194`), pero **no lleva la marca de verificación que sí lleva el odontólogo** (`:133-135`), y el paso 2 no recuerda lo elegido: el resumen aparece recién en el paso 3 (`appointment-summary.ts:80`). **Barata.**

### E8. Cupos acordes a la duración — PARCIAL, y es la de mayor riesgo

**Hoy.** El backend **ya lo hace bien**: `AvailabilityCalculator.java:28-47` avanza mientras `inicio + duración <= fin del turno`, con intervalo de 30 minutos. El selector incluso lo explica al paciente (`slot-picker.ts:303-306`).

**El defecto real.** El selector **no vuelve a filtrar cuando ya hay hora elegida**: los cupos se piden por `${dentista}|${procedimiento}|${fecha}` (`:463-471`) y se pintan todos (`:441-448`). Con brackets de 60 minutos, después de elegir las 08:00 **sigue ofreciendo las 08:30**.

**Propuesta.** Al elegir hora, ocultar las que se solapan con la elegida en el mismo día. Reutiliza el cálculo que ya existe en `availability.ts:68-77` en lugar de duplicarlo.

**Riesgo.** Toca el flujo que ya cubren `CP-RF04-01` a `CP-RF04-05`. Corre la suite completa de agendamiento antes de cerrar.

### E9. Auditoría responsive por vista — PARCIAL

**Hoy.** Hay **14 vistas** y **13 ya declaran puntos de quiebre**. La excepción es `clinic-settings-page.ts:62`, cuyo contenedor no tiene ninguno (el formulario que contiene sí). Ya existe una prueba de desbordamiento en dos tamaños (`CP-RNF01-02`, `rnf01-compatibility.spec.ts:8-25`, 1366×768 y 360×640).

**Propuesta.** Convertir la auditoría en **prueba, no en documento**: extender `CP-RNF01-02` a cada vista pública y de panel, y arreglar lo que salga. Un acta sin prueba envejece; una prueba no.

### E10. Auditoría de componentes — NO APLICA como se pidió

«taste» e «impeccable» **no están instaladas** en este entorno. Alternativa útil: auditar con las skills disponibles (`gentle-design`, `gentle-ui-design`) más axe, que ya corre en `CP-RNF02-02`, y dejar constancia de qué se usó. Las secciones a auditar son Procedimientos y Personal (`admin-procedures-page.ts`, `admin-staff-page.ts`).

---

## 4. Tareas que solo hay que cerrar (sin código)

Están hechas o decididas. Lo que falta es registrarlo para que dejen de figurar como pendientes.

| # | Evidencia de que está hecha |
|---|---|
| 6 Tipografía | Una sola familia, Inter autoalojada (`styles.css:29-56`); `index.html` no carga fuentes externas. Solo queda decidir si se sobrescribe la pila monoespaciada por defecto de Tailwind, usada en 4 sitios |
| 18 Modal del doctor | Tarjeta y diálogo ya aplican la misma regla: la descripción solo se imprime si difiere de la especialidad (`landing-page.ts:249`, `dentist-detail-dialog.ts:55`). La duplicación solo puede venir de los **datos** (un título igual a la especialidad), y eso es una regla de negocio nueva |
| 19 Responsive de horarios | Las tarjetas ya declaran `sm:` y apilan en móvil (`clinic-settings-form.ts:401-420`). Lo único discutible son dos columnas fijas de `7rem` en `sm` |

---

## 5. Impacto en el plan de pruebas (lo gestiona B)

Tú produces el cambio; **B registra la fila de control** para no escribir dos personas en el mismo `.docx`. Avísale con el mensaje exacto del usuario cuando cierres cada tarea. Las que exigen caso nuevo:

- **1** — subida: tipo no admitido, tamaño excedido, URL conservada.
- **7** — contraste con la paleta ampliada (uno por token).
- **15** — solape con la hora elegida: 60 minutos, 08:00 elegida, 08:30 no ofrecida.
- **12** — desbordamiento horizontal por vista.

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
