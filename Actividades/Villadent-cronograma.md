# Villadent — cronograma revisado (solo fechas, enlaces y asignaciones)

**Alcance:** corrección de secuencia, hitos y asignaciones del proyecto `Actividades/Villadent.pod` con ProjectLibre (aplicación y librerías originales). El POD integra las 33 tareas de la planificación revisada y las filas de presupuesto. Se conservaron las duraciones del trabajo; los hitos tienen duración cero.

## Cobertura de especificaciones

| Spec | Cómo se cumple |
| --- | --- |
| S5 | Se corrigen los hitos incoherentes: los cinco `HITO` son hitos reales de duración 0 y cierran su fase con enlaces FS. Se sustituyen las restricciones sintéticas `SNLT` por `ASAP` y se crean los enlaces predecesor reales (antes: cero enlaces). |
| S6 | Cierre del cronograma el **2026-11-16**, antes del límite del **2026-12-15**. Ninguna duración se acortó: 584 h de esfuerzo, idénticas a la línea base. Las pruebas se solapan en paralelo con el desarrollo de forma incremental. |
| S7 | Distribución propuesta entre los tres integrantes (Diego Becerra, Josue Rangel, Jesus Leal), sin sobreasignación: ninguna persona tiene dos tareas con fechas cruzadas. |
| S8 | Se entregan las fechas de activación de IA y nube para contar ciclos por fecha de alta (ver «Fechas para facturación»), no por meses de calendario tocados. |

## Método

1. Se abrió el POD original con `LocalFileImporter` de ProjectLibre (sin GUI, sin modificar el archivo fuente).
2. Se ajustaron restricciones, enlaces y asignaciones sobre la estructura nativa y se recalculó con el algoritmo del propio ProjectLibre (`CriticalPath`).
3. Se exportó un POD nuevo y se **reabrió** con `LocalFileImporter` para leer las fechas, horas y costos derivados por el motor de ProjectLibre (no por datos en caché de asignaciones).
4. Se reexportó el POD revisado y se volvió a comparar: tareas, duraciones, fechas, predecesores, responsables, trabajo y costo son idénticos (`ROUNDTRIP_EQUAL=true`, 203.225 bytes en ambos ciclos).

## Distribución de personas (S7)

| Integrante | Rol en el cronograma | Tareas | Horas | Honorarios a 80.000 COP/h |
| --- | --- | ---: | ---: | ---: |
| Diego Becerra | Análisis, arquitectura y QA | 10 | 176 | 14.080.000 |
| Josue Rangel | Desarrollo backend | 6 | 208 | 16.640.000 |
| Jesus Leal | Prototipos/UX, frontend y DevOps | 7 | 200 | 16.000.000 |
| **Total** | | **23 hojas** | **584** | **46.720.000** |

Las cinco tareas resumen (IDs 1, 6, 12, 24, 29) no llevan responsable: no se asignan resúmenes ni hitos.

## Cronograma derivado por ProjectLibre

Fechas calculadas al reabrir el POD revisado. «Predecesores» se expresa por ID de tarea, todos fin-comienzo (FS) sin retardo. Los nombres son los que guarda el POD; solo se completaron dos rótulos que el archivo trae truncados («Figm», «Auxiliar») para que la tabla se lea, sin cambiar el POD.

| ID | Tarea | Tipo | Inicio – Fin | Duración | Predecesores | Responsable |
| ---: | --- | --- | --- | ---: | --- | --- |
| 1 | Identificar requerimientos | resumen | 2026-09-18 – 2026-09-22 | — | — | — |
| 2 | Entrevista en Villadent | tarea | 2026-09-18 – 2026-09-18 | 8 h | — | Diego Becerra |
| 3 | Especificacion de requerimientos RF y RNF | tarea | 2026-09-21 – 2026-09-21 | 8 h | 2 | Diego Becerra |
| 4 | Product Backtlog e historias en Jira | tarea | 2026-09-22 – 2026-09-22 | 8 h | 3 | Diego Becerra |
| 5 | Documento de requisitos aprobado | hito | 2026-09-22 – 2026-09-22 | 0 h | 4 | — |
| 6 | Diseñar la arquitectura del sistema y modelo de datos | resumen | 2026-09-21 – 2026-10-01 | — | — | — |
| 7 | Prototipos de interfaz UX/UI en Figma | tarea | 2026-09-21 – 2026-09-25 | 40 h | 2 | Jesus Leal |
| 8 | Definición de la arquitectura de 3 capas | tarea | 2026-09-23 – 2026-09-25 | 24 h | 4 | Diego Becerra |
| 9 | Modelado de BD PostgreSQL (MER) y Clases | tarea | 2026-09-28 – 2026-10-01 | 32 h | 8 | Diego Becerra |
| 10 | Validación de prototipos con personal (Timeboxing) | tarea | 2026-09-28 – 2026-09-29 | 16 h | 7 | Jesus Leal |
| 11 | HITO: Arquitectura y Prototipos Base Validados | hito | 2026-10-01 – 2026-10-01 | 0 h | 9; 10 | — |
| 12 | Desarrollar la aplicación y módulos del sistema (RAD) | resumen | 2026-09-30 – 2026-11-06 | — | — | — |
| 13 | Configurar repositorio GitHub y ramas de trabajo | tarea | 2026-09-30 – 2026-09-30 | 8 h | 10 | Jesus Leal |
| 14 | Aprovisionamiento de BD en Neon Cloud | tarea | 2026-10-02 – 2026-10-07 | 32 h | 9; 13 | Jesus Leal |
| 15 | Módulo de autenticación JWT y control de acceso por rol | tarea | 2026-10-02 – 2026-10-07 | 32 h | 11 | Josue Rangel |
| 16 | Módulo de agendas independientes por odontólogo | tarea | 2026-10-08 – 2026-10-13 | 32 h | 15 | Josue Rangel |
| 17 | Configuración de duración según procedimiento | tarea | 2026-10-14 – 2026-10-16 | 24 h | 16 | Josue Rangel |
| 18 | Portal web de auto-agendamiento para pacientes | tarea | 2026-10-08 – 2026-10-15 | 48 h | 11; 14 | Jesus Leal |
| 19 | Vista unificada de agenda y registro manual (Auxiliar) | tarea | 2026-10-16 – 2026-10-22 | 40 h | 18 | Jesus Leal |
| 20 | Integración API WhatsApp para recordatorios | tarea | 2026-10-19 – 2026-10-26 | 48 h | 17 | Josue Rangel |
| 21 | Lógica de confirmación/cancelación vía Webhook | tarea | 2026-10-27 – 2026-11-02 | 40 h | 20 | Josue Rangel |
| 22 | Módulo de generación de reportes administrativos | tarea | 2026-11-03 – 2026-11-06 | 32 h | 21 | Josue Rangel |
| 23 | HITO: Aplicación Desarrollada e Integrada | hito | 2026-11-06 – 2026-11-06 | 0 h | 19; 22 | — |
| 24 | Ejecutar pruebas y aseguramiento de calidad (QA) | resumen | 2026-10-23 – 2026-11-11 | — | — | — |
| 25 | Pruebas funcionales contra Criterios de Aceptación | tarea | 2026-10-23 – 2026-10-28 | 32 h | 9; 17; 19 | Diego Becerra |
| 26 | Pruebas de estrés transaccional y concurrencia | tarea | 2026-11-03 – 2026-11-04 | 16 h | 21; 25 | Diego Becerra |
| 27 | Medición y corrección de defectos (Métrica EED) | tarea | 2026-11-09 – 2026-11-11 | 24 h | 22; 26 | Diego Becerra |
| 28 | HITO: Software Verificado y Métrica Aprobada | hito | 2026-11-11 – 2026-11-11 | 0 h | 23; 27 | — |
| 29 | Desplegar el sistema en la nube y realizar la transición | resumen | 2026-11-09 – 2026-11-16 | — | — | — |
| 30 | Configurar CI/CD y despliegue en Vercel, Render y Neon | tarea | 2026-11-09 – 2026-11-10 | 16 h | 23 | Jesus Leal |
| 31 | Capacitación al personal del Centro Odontológico | tarea | 2026-11-12 – 2026-11-13 | 16 h | 28 | Diego Becerra |
| 32 | Puesta en marcha en entorno de producción real | tarea | 2026-11-16 – 2026-11-16 | 8 h | 30; 31 | Diego Becerra |
| 33 | HITO: Sistema Operativo en Producción | hito | 2026-11-16 – 2026-11-16 | 0 h | 32 | — |

## Arquitectura de la secuencia

- **Requisitos → arquitectura → desarrollo.** Cada fase arranca con su hito de cierre como predecesor: el hito 11 libera el desarrollo y el hito 23 cierra la integración.
- **Trabajo en paralelo desde el día 2.** Mientras Diego especifica requisitos y modela la base de datos, Jesus produce los prototipos y valida con el personal, y Josue espera el hito de arquitectura; después backend y frontend avanzan en dos cadenas simultáneas.
- **QA incremental solapada.** Las pruebas funcionales (25) empiezan el 2026-10-23, cuando ya existen autenticación, agendas, configuración de duración y la vista unificada, sin esperar al cierre del desarrollo; las de estrés (26) se enlazan al webhook (21) y la corrección de defectos (27) cierra después de la última tarea de desarrollo (22).
- **Integración y verificación antes de desplegar.** El hito 28 exige a la vez el hito de aplicación integrada (23) y la corrección de defectos (27); CI/CD (30) sale del hito 23.
- **Despliegue, capacitación y producción.** La puesta en marcha (32) depende de CI/CD (30) y de la capacitación (31); el hito 33 cierra el proyecto el 2026-11-16.

## Factibilidad frente al 15/12/2026

| Comprobación | Resultado |
| --- | --- |
| Inicio real del cronograma | 2026-09-18 (se fija el campo «comienzo» del proyecto en la fecha de la primera actividad; antes decía 2026-09-30) |
| Fin derivado por ProjectLibre | 2026-11-16 |
| Días hábiles entre el fin y el límite | 21 (2026-11-17 a 2026-12-15, sin festivos en el calendario) |
| Capacidad disponible (63 días hábiles × 3 personas × 8 h) | 1.512 h |
| Esfuerzo planificado | 584 h (38,6 % de la capacidad) |

El margen es deliberado: absorbe la curva de aprendizaje del cliente y deja 21 días hábiles de contingencia antes del límite, sin recortar duraciones.

## Verificación de totales, asignaciones y costos

- **Horas:** 176 + 208 + 200 = **584 h**, la suma de las duraciones originales de las 23 tareas hoja. Ninguna duración cambió.
- **Costo del cronograma:** 584 h × 80.000 COP/h = **46.720.000 COP** (cupo de honorarios). El coste por tarea lo calcula ProjectLibre con la tarifa de cada recurso: 8 h ⇒ 640.000; 32 h ⇒ 2.560.000; 48 h ⇒ 3.840.000.
- **Tarifas:** las tres personas conservan `80,000/hour` y el recurso sin nombre sigue en cero. No se creó ni renombró ningún recurso.
- **Sobreasignación:** comprobación por persona tras reabrir el POD; la lista de asignaciones de cada integrante está ordenada por fecha y ninguna se cruza (`overlaps=none`).
- **Separación de costos:** honorarios por asignación y gastos operativos como costos fijos separados. Ver `Villadent-presupuesto.md`.

## Fechas para facturación de IA y nube (S8)

| Servicio | Activación en el cronograma | Fin en el cronograma | Ciclos a contar desde el alta |
| --- | --- | --- | --- |
| IA de desarrollo (licencias/tokens) | 2026-10-02 (primera tarea de desarrollo con código: 15) | 2026-11-11 (cierre de corrección de defectos: 27) | 2 ciclos mensuales desde el 2026-10-02 (uno completo y el segundo parcial), no 3 por tocar octubre y noviembre del calendario |
| Neon | 2026-10-02 (tarea 14) | 2026-11-16 | Free dentro de cuota: cero COP |
| Vercel y Render | 2026-11-09 (tarea 30) | 2026-11-16 | Reserva de un ciclo; no se cuenta operación posterior a la entrega |

Las licencias de IA se activan con el desarrollo y cada servicio de nube desde su aprovisionamiento, como pide la especificación. Si el alta real se retrasa, el conteo empieza en la fecha de alta y el cronograma no cambia.

## Correcciones aplicadas al POD (solo cronograma)

1. **Restricciones:** las 33 tareas estaban con `SNLT` («comenzar no más tarde de») y fechas fijas del 2026-09-18 al 2026-12-15. Se pasaron a `ASAP` para que las fechas se deriven de los enlaces.
2. **Enlaces:** se crearon 37 predecesores FS (antes no había ninguno), encadenando tanto la lógica del proyecto como la disponibilidad de cada persona, de modo que ninguna persona quede con dos tareas vivas a la vez.
3. **Hitos:** los cinco `HITO` quedaron con duración 0. La tarea 33 tenía una duración corrupta (1,28 × 10¹² h) y ahora es un hito real; la 29 (resumen) tenía una duración corrupta y ahora se calcula desde sus hijas (48 h de extensión).
4. **Asignaciones:** las 23 hojas tenían una asignación de relleno sin persona (`-1`). Se reemplazaron por el responsable real al 100 %, con el trabajo igual a la duración original. Las asignaciones de relleno de las cinco tareas resumen se dejaron intactas para no alterar su metadato.
5. **Campo «comienzo» del proyecto:** se fijó en 2026-09-18, la fecha de la primera actividad (antes 2026-09-30, incoherente con las tareas).

## Entrega

`Actividades/Villadent.pod` reúne cronograma y presupuesto. Las asignaciones son propuestas de planificación, no horas ejecutadas.

## Supuestos y riesgos

- **Calendario:** se mantiene el calendario base original `Estandar` (lunes a viernes, 8 h/día), sin festivos colombianos. Si se agregan los festivos colombianos que caen dentro del tramo planificado (2026-10-12, 2026-11-02 y 2026-11-16; el 2026-12-08 queda después del cierre), el cierre se corre unos 3 días hábiles, a alrededor del 2026-11-19, todavía por delante del límite.
- **Identificadores únicos de ProjectLibre:** no son estables entre guardar y abrir (el POD original guarda uid 23/25/27/31 para las tareas 1–4 y las carga como 18/20/30/42; el revisado guarda 18/20/30/42 y carga 95/97/…). Las claves estables son el **ID de tarea** y el nombre. Cualquier conciliación con la copia de presupuesto debe usar ID/nombre, no `UniqueID`.
- **Utilización:** 38,6 % de la capacidad de tres personas. Es consecuencia de conservar las duraciones originales; el tiempo libre es contingencia, no trabajo no planificado.
- **Fechas de facturación:** dependen de las fechas de alta reales de las licencias y de la nube; si cambian, se recalculan los ciclos sin tocar el cronograma.
