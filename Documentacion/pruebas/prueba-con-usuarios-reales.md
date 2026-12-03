# Prueba con usuarios reales (evidencia 3)

**Proyecto:** Villadent — sistema de agendamiento odontológico
**Documento:** guion, consentimiento, instrumentos y reporte de la prueba de aceptación con usuarios reales
**Versión:** 1.0 (borrador para ejecutar)
**Fecha de ejecución:** ____ / ____ / ______ (diligenciar)
**Responsable de la sesión:** ____________________________
**Ambiente:** producción `https://villadent.agendapro.co` o el ambiente desplegado vigente: ____________________

> Este documento es la evidencia 3 solicitada por el curso («evidencia de que se probó el sistema con un usuario real»). Se apoya en la estrategia de aceptación del plan de pruebas ISO/IEC/IEEE 29119-3 del proyecto, que prevé validación «por la auxiliar y la doctora según los criterios de aceptación de cada RF: UAT, alfa, beta, contractual, regulatoria» (`Documentacion/pruebas/Actividad módulo 2_Plan de pruebas.docx`, sección 6). No modifica el plan ni la tabla de control de cambios.

---

## 1. Objetivo

Comprobar, con las personas que usarán el sistema en la clínica, que los flujos de su rol se completan sin ayuda y con los resultados que exige el plan de pruebas. La sesión produce evidencia verificable: consentimientos firmados, hojas de observación, capturas sin datos de pacientes y el cuestionario SUS.

Objetivos específicos:

1. Verificar la aceptación de cada RF incluido en el guion, con los casos `CP-RFxx-nn` del plan.
2. Medir el éxito de tarea y el tiempo por tarea; contrastar el flujo público con el límite de tres pasos de RNF02 (`CP-RNF02-01`).
3. Recoger hallazgos que se conviertan en defectos u observaciones con el proceso de la sección 12.3 del plan.

## 2. Alcance

Incluye los flujos de los roles `auxiliar`, `odontólogo` y `administrador de plataforma`, y el flujo público del paciente. El paciente **no inicia sesión** (decisión de control de cambios 1.3): agenda desde el sitio público y gestiona su cita con un enlace personal enviado por WhatsApp.

No incluye: pruebas de carga, pruebas de penetración, migraciones de datos ni cambios de configuración en producción. Las tareas de plataforma que dependan de credenciales de Meta se ejecutan solo si el responsable las habilita; si no, se registran como «no ejecutada» y se justifica.

## 3. Participantes

Se registran **roles, no nombres** en este documento. Los nombres y las firmas viven únicamente en los consentimientos diligenciados.

| Código | Rol | Uso del sistema | Participación |
|---|---|---|---|
| P1 | Auxiliar administrativa | Cuenta real de personal (rol `auxiliar`) | Ejecuta las tareas de auxiliar |
| P2 | Odontóloga | Cuenta real de personal (rol `odontólogo`) | Ejecuta las tareas de odontólogo |
| P3 | Miembro del equipo (rol de paciente) | Su propio celular y número de teléfono del equipo | Ejecuta el flujo público como paciente ficticio |
| P4 | Administrador de plataforma (equipo) | Cuenta interna de plataforma | Ejecuta las tareas de plataforma, si aplica |
| F1 | Facilitador / observador | — | Explica, cronometra, toma notas y capturas |
| F2 | Segundo observador (opcional) | — | Registra tiempos y evita pérdida de evidencia |

**Supuesto:** el equipo dispone de al menos una auxiliar y una odontóloga reales de Villadent y de un miembro del equipo con celular propio. Si no hay odontóloga disponible, se registra la limitación y se cubre su parte con el administrador de plataforma o se reprograma.

## 4. Ambiente y duración

| Elemento | Detalle |
|---|---|
| URL | `https://villadent.agendapro.co` o el ambiente desplegado: ____________________ |
| Equipo de la clínica | Computador de la clínica con Chrome o Edge actualizado; sin instalar software (RNF01, `CP-RNF01-01`) |
| Celular | Celular del miembro del equipo con WhatsApp y su propia línea |
| Resolución | Escritorio 1366×768 y, si es posible, ventana móvil 360×640 (RNF01, `CP-RNF01-02`) |
| Cuentas | Una cuenta `auxiliar`, una `odontólogo` y una `PLATAFORMA`, activas y con MFA configurado |
| Duración estimada | 60 a 90 minutos por sesión |
| Fecha y hora | ____ / ____ / ______, ____:____ |
| Lugar | ____________________________ |

**Supuesto:** las plantillas de WhatsApp de la clínica ya están aprobadas por Meta y el número de WhatsApp de la clínica está conectado. Si no lo están, las tareas que dependen de mensajes se marcan como bloqueadas y se reportan como hallazgo.

## 5. Precondiciones

- [ ] Cuenta `auxiliar` activa; la persona conoce su correo y puede completar MFA.
- [ ] Cuenta `odontólogo` activa con perfil y foto cargados (RF11).
- [ ] Cuenta `PLATAFORMA` activa, solo si se ejecutarán tareas de plataforma.
- [ ] Clínica activa, con horario, procedimientos y odontólogos configurados.
- [ ] Plantillas de WhatsApp aprobadas y número de la clínica conectado (RF05, RF14).
- [ ] Celular del equipo con WhatsApp y línea activa; número anotado solo en la hoja de evidencias, nunca en este documento.
- [ ] Datos de pacientes **ficticios** preparados (nombre y celular del equipo). Prohibido usar datos de pacientes reales.
- [ ] Consentimientos impresos (sección 6), hojas de observación (sección 8) y cuestionarios SUS (sección 9).
- [ ] Carpeta de evidencias creada en `Documentacion/EVIDENCIAS/` (sección 13).

## 6. Consentimiento informado

> **Texto para leer y firmar antes de la sesión.**
>
> Usted participa voluntariamente en una prueba de aceptación del sistema de agendamiento Villadent. La sesión busca comprobar que el sistema es usable para su trabajo; **no evalúa su desempeño**.
>
> Durante la sesión se registrarán tiempos, observaciones y capturas de pantalla. También se podrán tomar fotografías de la sesión. **No se capturarán datos de pacientes reales**: las citas y los pacientes usados son ficticios y los teléfonos corresponden al equipo. Si alguna captura llegara a mostrar un dato real, será eliminada.
>
> Usted puede detener la sesión en cualquier momento, negarse a una tarea o pedir que se borre una evidencia, sin consecuencia alguna. Los resultados se reportan por rol y de forma agregada; su nombre no aparece en el informe.
>
> El tratamiento de datos personales se menciona solo como contexto: la Ley 1581 de 2012 regula la protección de datos en Colombia. **El alcance de esta prueba y el texto de este consentimiento están por validar con asesoría legal** antes de su uso definitivo.
>
> Declaro que leí o me leyeron este texto, que entiendo el alcance y que acepto participar.

| | Participante | Facilitador |
|---|---|---|
| Nombre | | |
| Rol | | |
| Firma | | |
| Fecha | | |

## 7. Guion de tareas por rol

Cada tarea indica el RF, los casos del plan que la cubren y el texto real de la interfaz (tomado de las plantillas del frontend) para que la persona reconozca los botones. Los tiempos son **descriptivos**: RNF02 fija el límite de tres pasos y la ayuda requerida, no una duración en segundos; el umbral de tiempo de respuesta se contrasta con RNF04 (`CP-RNF04-01` a `CP-RNF04-06`, < 2 s).

### 7.1 Auxiliar administrativa (P1)

| # | RF / casos del plan | Tarea | Pasos y textos de la interfaz | Resultado esperado |
|---|---|---|---|---|
| A1 | RF09, RF15 · `CP-RF09-01`, `CP-RF09-02`, `CP-RF15-08` | Iniciar sesión con MFA | Abrir la URL, pulsar **Ingresar**, escribir correo y contraseña, completar el segundo factor. | Entra al panel; ve solo funciones de auxiliar. Una contraseña incorrecta muestra «Correo o contraseña incorrectos. Verifica tus datos e intenta de nuevo.» |
| A2 | RF02, RF08 · `CP-RF02-01`, `CP-RF02-02`, `CP-RF02-03`, `CP-RF08-01`, `CP-RF08-03` | Registrar un paciente ficticio y una cita manual | En **Agenda**, crear cita; escribir nombre y celular del equipo; elegir procedimiento, odontólogo, día y hora; confirmar. | La cita aparece en la agenda y en la web pública. Sin celular, el sistema muestra «El número de celular es obligatorio.»; un formato inválido se rechaza con el mensaje del plan. |
| A3 | RF03, RF07, RF08 · `CP-RF03-01`, `CP-RF03-02`, `CP-RF07-04`, `CP-RF07-05`, `CP-RF08-02` | Intentar un cruce de horario | Repetir la reserva en una franja ya ocupada y luego fuera del horario de la clínica. | El cruce se rechaza. Fuera de jornada se muestra el aviso que nombra día y jornada (el plan lo exige en `CP-RF07-04`). |
| A4 | RF01, RF08 · `CP-RF01-01`, `CP-RF01-03`, `CP-RF08-01` | Consultar la agenda y cambiar el estado de una cita | Abrir **Agenda**, usar **Ver día completo** y **Ocultar horas vacías**; abrir una cita y confirmar o cancelar. | La franja ocupada se oculta; al cancelar se libera el cupo; la web refleja el cambio. |
| A5 | RF12 · `CP-RF12-01` a `CP-RF12-08` | Configurar un procedimiento y su duración | En **Procedimientos**, crear o editar uno; escribir nombre y duración; seleccionar al menos un odontólogo; guardar. | Se guarda con «Procedimiento guardado.»; duración fuera de 5–480 y falta de odontólogos muestran los mensajes del plan. |
| A6 | RF13 · `CP-RF13-01` a `CP-RF13-08` | Gestionar personal | En **Personal**, agregar un odontólogo ficticio, editarlo, desactivarlo y reactivarlo. | Se crea y edita; al desactivar un odontólogo con citas futuras aparece el mensaje del plan; no se puede desactivar la cuenta propia. |
| A7 | RF10 · `CP-RF10-01`, `CP-RF10-02`, `CP-RF10-05`, `CP-RF10-09`, `CP-RF10-12` | Generar un reporte y descargarlo | En **Reportes**, elegir **Esta semana** o **Este mes**, filtrar por odontólogo, pulsar **Generar**, **Exportar** y **Descargar PDF**. | El reporte se muestra en menos de 2 s (RNF04); el PDF se descarga y queda en el historial. Repetir la descarga funciona. |
| A8 | RF05, RF06 · `CP-RF05-07`, `CP-RF06-05` | Verificar el enlace de gestión de una cita | Abrir el enlace recibido en el WhatsApp del equipo (sección 7.3) y comprobar que muestra los detalles de la cita. | El enlace válido muestra la cita; un enlace alterado no revela datos. |
| A9 | RF14 (si aplica) · `CP-RF14-14` | Ver la marca de la clínica | Abrir el sitio público y el panel de la clínica. | Se ve el nombre/logo de la clínica configurada, no la marca de otra clínica. |

### 7.2 Odontóloga (P2)

| # | RF / casos del plan | Tarea | Pasos y textos de la interfaz | Resultado esperado |
|---|---|---|---|---|
| O1 | RF09 · `CP-RF09-01`, `CP-RF09-03` | Iniciar sesión y comprobar el rol | Pulsar **Ingresar** y entrar con la cuenta `odontólogo`. Intentar abrir **Reportes** escribiendo la ruta o usando un enlace. | Solo ve su agenda y su perfil. El acceso a reportes se rechaza: el frontend redirige y el backend responde 403 (`CP-RF09-03`). |
| O2 | RF11 · `CP-RF11-01` a `CP-RF11-07` | Editar el perfil y la foto | En **Mi perfil**, completar nombres, títulos y descripción; subir una foto JPG/PNG/WebP menor de 5 MB; guardar. | El perfil se guarda y se ve en el sitio público (`CP-RF11-09`). Un archivo inválido o mayor de 5 MB muestra el mensaje del plan. |
| O3 | RF01, RF08 · `CP-RF01-01`, `CP-RF08-01` | Consultar la agenda propia | Abrir **Mi agenda** y revisar un día con citas. | Se ven solo las citas propias; una cita manual creada por la auxiliar aparece aquí. |
| O4 | RF06, RF08 · `CP-RF06-01`, `CP-RF06-02`, `CP-RF06-03` | Cambiar el estado de una cita | Abrir una cita y marcarla como atendida, confirmada o cancelada según las acciones disponibles. | El cambio se refleja en la agenda de la auxiliar y en la vista del paciente. |

### 7.3 Paciente (P3, miembro del equipo con su propio celular)

| # | RF / casos del plan | Tarea | Pasos y textos de la interfaz | Resultado esperado |
|---|---|---|---|---|
| U1 | RF01, RNF02 · `CP-RF01-01`, `CP-RNF02-01` | Consultar disponibilidad y agendar en máximo tres pasos | Abrir el sitio público, elegir procedimiento, odontólogo, día y hora; pulsar **Elige tu horario**; completar **Tus datos**; llegar a **Confirma tu cita**. | El flujo se completa sin ayuda y en no más de tres pasos; no se ofrecen franjas ocupadas ni huecos insuficientes (RF01, RF04). |
| U2 | RF02 · `CP-RF02-02`, `CP-RF02-03`, `CP-RF02-04`, `CP-RF02-05`, `CP-RF02-07`, `CP-RF02-09`, `CP-RF02-10` | Verificar el celular por WhatsApp | En **Tus datos**, escribir el celular del equipo; pulsar **Verificar por WhatsApp**; leer «Verifica tu número de celular para confirmar la cita.» y enviar el mensaje desde el celular; volver a la web y pulsar **Confirmar cita**. | La web muestra el paso de espera y luego **Número verificado**; sin verificación no se confirma (`CP-RF02-09`); un código incorrecto o vencido muestra el mensaje del plan. |
| U3 | RF05 · `CP-RF05-07`, `CP-RF05-01`, `CP-RF05-02` | Recibir la confirmación y el recordatorio | Revisar el WhatsApp del equipo después de agendar y, si la sesión lo permite, esperar el recordatorio de las 18:00 del día anterior o de las 8:00 del mismo día. | Llega la confirmación al agendar y el recordatorio en la ventana configurada. |
| U4 | RF06 · `CP-RF06-01`, `CP-RF06-02`, `CP-RF06-03`, `CP-RF06-05` | Gestionar la cita desde el enlace | Abrir el enlace personal recibido por WhatsApp, pulsar **Confirmar asistencia**, luego **Reprogramar**, y finalmente **Cancelar**. | La cita pasa a **Confirmada**, se reprograma con **Elige tu nuevo horario** o se cancela con «Tu cita fue cancelada.»; el enlace alterado no muestra datos. |
| U5 | RF06, RF07 · `CP-RF06-06`, `CP-RF06-07`, `CP-RF07-02` | Intentar una segunda cita activa | Con una cita activa, intentar agendar otra desde el sitio público. | El sistema bloquea la segunda cita activa (`CP-RF07-02`) y avisa si el nuevo horario se ocupa. |

### 7.4 Administrador de plataforma (P4, solo si aplica)

| # | RF / casos del plan | Tarea | Pasos y textos de la interfaz | Resultado esperado |
|---|---|---|---|---|
| P1 | RF14 · `CP-RF14-12`, `CP-RF14-13` | Crear una clínica y su primer auxiliar | En el panel de plataforma, crear una clínica ficticia, asignar dominio y crear la cuenta del primer auxiliar; intentar la misma operación con una cuenta `auxiliar` en otra sesión. | La clínica se crea; la cuenta `auxiliar` recibe 403 en `/api/v1/platform/**` (`CP-RF14-13`). |
| P2 | RF14 · `CP-RF14-20`, `CP-RF14-21` | Gestionar el dominio propio | Asignar y liberar un dominio propio; abrir el sitio con el dominio asignado. | El dominio se guarda y se libera; el sitio resuelve la clínica correcta por `X-Clinic-Host`. |
| P3 | RF14 · `CP-RF14-22` a `CP-RF14-29` | Conectar WhatsApp (si Meta está disponible) | Iniciar la conexión embebida con Meta, completar el flujo y verificar el número y la plantilla. | La conexión queda asociada a la clínica; un PIN inválido, una intención vencida o un número de otra clínica se rechazan con el mensaje del plan. |
| P4 | RF14, RF15 · `CP-RF14-14`, `CP-RF15-09`, `CP-RF15-10` | Restablecer la contraseña temporal de un auxiliar | Desde la administración de la clínica, generar una contraseña temporal para el auxiliar ficticio; iniciar sesión con ella. | El auxiliar debe cambiar la contraseña temporal antes de usar el sistema («Debes cambiar tu contraseña temporal.»). |

## 8. Hoja de observación por tarea

Una hoja por tarea y participante. El facilitador no ayuda salvo para registrar un bloqueo; toda ayuda se anota.

| Campo | Registro |
|---|---|
| Sesión / fecha | |
| Participante (código) | P1 / P2 / P3 / P4 |
| Tarea | A1…A9 / O1…O4 / U1…U5 / P1…P4 |
| RF y casos del plan | |
| ¿Completada? | Sí / No / Parcial |
| Tiempo (mm:ss) | |
| ¿Necesitó ayuda? | No / Sí: ____________________ |
| Errores observados | |
| Mensajes vistos en pantalla | |
| Comentarios de la persona | |
| Evidencia | Foto: ____ / Captura: ____ / Mensaje WhatsApp: ____ |
| Observaciones del facilitador | |

## 9. Cuestionario de satisfacción (SUS)

Escala: 1 = totalmente en desacuerdo, 5 = totalmente de acuerdo. Marcar un valor por afirmación.

| # | Afirmación | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|---|
| 1 | Creo que me gustaría usar este sistema con frecuencia. | | | | | |
| 2 | Encontré el sistema innecesariamente complejo. | | | | | |
| 3 | Pensé que el sistema era fácil de usar. | | | | | |
| 4 | Creo que necesitaría apoyo técnico para poder usar este sistema. | | | | | |
| 5 | Encontré las distintas funciones del sistema bien integradas. | | | | | |
| 6 | Pensé que había demasiada inconsistencia en el sistema. | | | | | |
| 7 | Imagino que la mayoría de la gente aprendería a usar este sistema muy rápidamente. | | | | | |
| 8 | Encontré el sistema muy difícil de usar. | | | | | |
| 9 | Me sentí muy seguro/a al usar el sistema. | | | | | |
| 10 | Necesité aprender muchas cosas antes de poder empezar a usar el sistema. | | | | | |

**Fuente:** System Usability Scale (SUS), John Brooke, 1996. Se usa la traducción al español de uso común; **supuesto:** la traducción debe validarse con el equipo antes de aplicarla como instrumento formal.

**Preguntas abiertas:**

1. ¿Qué fue lo más difícil o confuso de la tarea?
2. ¿Qué cambiaría del sistema para que su trabajo sea más rápido o seguro?
3. ¿Qué le dio confianza o desconfianza al usar el sistema?

**Cálculo del SUS:** para los ítems impares se resta 1 a la respuesta; para los pares se resta la respuesta a 5. Se suman los diez valores y se multiplica por 2,5. El resultado va de 0 a 100. Como referencia, una puntuación superior a 68 se considera por encima del promedio (Bangor, Kortum y Miller, 2009).

## 10. Cómo calcular y reportar los resultados

| Métrica | Fórmula | Fuente |
|---|---|---|
| Tasa de éxito por tarea | tareas completadas sin ayuda / tareas intentadas × 100 | Hojas de observación |
| Tasa de éxito global | tareas completadas / tareas totales × 100 | Hojas de observación |
| Tiempo promedio por tarea | suma de tiempos / tareas completadas | Hojas de observación |
| Cumplimiento de RNF02 | ¿la tarea pública se completó en ≤ 3 pasos y sin ayuda? (`CP-RNF02-01`) | Observación U1 |
| Tiempo de respuesta | comparar las acciones medidas con el umbral de 2 s de RNF04 (`CP-RNF04-01` a `CP-RNF04-06`) | Observación y cronómetro |
| SUS | fórmula de la sección 9 | Cuestionarios |
| Hallazgos | defectos y observaciones abiertos, por severidad | Proceso de la sección 12.3 del plan |

**Aclaración de verdad:** el plan no fija un tiempo máximo por tarea en RNF02; fija el límite de tres pasos y la ausencia de ayuda. Por eso el tiempo por tarea se reporta como dato descriptivo y el contraste temporal se hace contra RNF04 (< 2 s). No se debe presentar un tiempo promedio como «cumple RNF02» si no se midió el criterio de pasos y ayuda.

### 10.1 Plantilla de resumen de resultados

| Tarea | Participante | ¿Completada? | Tiempo | Ayuda | Hallazgo (ID) |
|---|---|---|---|---|---|
| A1 | P1 | | | | |
| … | | | | | |

| Indicador | Resultado | Umbral / referencia | ¿Cumple? |
|---|---|---|---|
| Tasa de éxito global | | — | — |
| Tareas públicas en ≤ 3 pasos | | RNF02 (`CP-RNF02-01`) | |
| Tiempo de respuesta | | RNF04 (< 2 s) | |
| SUS | | > 68 referencia | |
| Defectos críticos/altos abiertos | | 0 (criterio de salida del plan) | |

**Conclusión de la sesión:** ____________________________________________________________

## 11. De los hallazgos al proceso de defectos

Todo hallazgo se registra en Jira con el formato de la sección 12.3 del plan: ID (`DEF-007`), caso relacionado (`CP-RFxx-nn`), título, severidad (Crítica/Alta/Media/Baja), prioridad, pasos para reproducir, resultado esperado y obtenido, ambiente (navegador, sistema operativo, build), evidencia adjunta, estado (Nuevo → Asignado → Corregido → Verificado → Cerrado o Reabierto) y responsable. Un defecto solo se cierra cuando QA vuelve a ejecutar el caso y pasa. La tabla de control de cambios y las secciones 13 y 14 del plan no se editan en esta sesión.

**Severidad según el plan:** Crítica = bloquea una función principal o expone datos de pacientes; Alta = no cumple un criterio de aceptación; Media = falla con alternativa o en un caso poco frecuente; Baja = error visual o de texto.

**Supuesto:** el equipo usa el Jira del curso. Si no está disponible, se registra el mismo formato en una hoja de cálculo y se migra después.

## 12. Lista de verificación de evidencias

- [ ] Consentimientos firmados por cada participante.
- [ ] Fotografías de la sesión **sin datos de pacientes reales**.
- [ ] Capturas de pantalla de cada tarea, nombradas `A1_P1_2026-12-__.png`.
- [ ] Mensajes de WhatsApp recibidos en los celulares del equipo (captura con número del equipo, sin pacientes reales).
- [ ] Hojas de observación diligenciadas.
- [ ] Cuestionarios SUS diligenciados.
- [ ] Registro de defectos y observaciones.
- [ ] Resumen de resultados (sección 10.1).

**Almacenamiento:** `Documentacion/EVIDENCIAS/` (ya contiene la entrevista de 2026-09: `Audio_Entrevista.ogg` y `Preguntas_Entrevista.pdf`). **Supuesto:** para esta sesión se crea la subcarpeta `Documentacion/EVIDENCIAS/2026-12-uat/` con las cuatro subcarpetas `consentimientos/`, `capturas/`, `hojas/` y `cuestionarios/`; si el equipo prefiere otra organización, se ajusta antes de ejecutar. No se elimina ni se sobrescribe la evidencia existente.
