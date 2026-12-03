# Villadent — cronograma histórico y previsión de cierre

**Corte: 02/12/2026. El motor de ProjectLibre proyecta «Sistema operativo en producción» para el 21/12/2026, cuatro días laborables después del límite del 15/12.** La línea base preveía el 16/11/2026; ninguna de esas fechas acredita una puesta en marcha.

## Cobertura de especificaciones

| Especificación | Aplicación |
| --- | --- |
| S1 | Se actualizan el cronograma y el presupuesto del POD. |
| S2 | Se integra la línea base 0, las fechas comprobables y la ampliación RF11–RF15. Se distinguen lo integrado, lo parcial y lo no acreditado. |
| S3 | Tres recursos a 80.000 COP/h; sin sobreasignación en el histórico ni en la previsión pendiente. Se informa el desfase sin recortar duraciones. Los costos operativos se detallan en el [presupuesto](Villadent-presupuesto.md). |

## Método

1. Se abrió la versión `d8d79c6` mediante `LocalFileImporter`; antes de adaptar el plan se guardó y reabrió una copia de trabajo con el snapshot interno de **línea base 0**. El POD final conserva los 57 registros de referencia, incluidos los costos fijos anteriores en el snapshot. La conciliación sigue cada fila original en el snapshot; los IDs visibles cambian al insertar filas.
2. Se cruzó el primer commit pertinente (fecha de autor de `git log --date=short`) con el último merge correspondiente de GitHub, en fecha civil. Si la integración fue directa en `main`, se usa el último commit pertinente; para el prototipo solo se dispone del registro de cambios. Los merges sirven como evidencia de integración, no de actividad continua ni de aceptación clínica.
3. Se aplica **Esfuerzo equivalente** (Log L5). Se mantienen las estimaciones de la línea base para las actividades ejecutadas y las analogías del alcance nuevo como **esfuerzo equivalente estimado (sin IA)**, en las **notas** de la tarea de ProjectLibre: el texto no genera carga ni costo. Se asigna solo el esfuerzo humano estimado. Dentro de cada ventana se reparte un cuarto de hora por día laborable a la vez, priorizando el paquete con menor proporción humana respecto de su equivalente (desempate por orden de referencia). El incremento se admite solo si no rebasa el equivalente de la tarea ni las 8 h del responsable en ninguno de los días de la ventana. La carga de cada tarea queda uniforme; pueden quedar horas libres en días aislados, y la asignación no representa un parte horario. La diferencia se interpreta como productividad atribuida a la asistencia con IA en este modelo, no como una medición independiente de su impacto.
4. El 100 % de una porción histórica indica que se cerró su contabilización, no que se completó el requisito. En las pruebas históricas solo se valora lo registrado; la matriz final y el 503 siguen pendientes en actividades explícitas. P8 y RF15 se dividen entre implementación observada y revisión/merge por ejecutar; ambos siguen abiertos en el plan, y las horas equivalentes de implementación no se usan como porcentaje de aceptación. No se imputan horas a tareas sin evidencia o reemplazadas. El calendario incluye 24/10, 28/11 y 29/11 como excepciones históricas y excluye el festivo del 08/12 del plan restante.

## Honorarios y capacidad

| Integrante | Base h | Equivalente sin IA h | Humanas históricas h | Diferencia h | Humanas restantes h | Total humano h | Honorarios COP |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Diego Becerra | 176 | 240 | 36,75 | 203,25 | 40 | 76,75 | 6.140.000 |
| Josue Rangel | 208 | 680 | 78 | 602 | 48 | 126 | 10.080.000 |
| Jesus Leal | 200 | 48 | 24 | 24 | 8 | 32 | 2.560.000 |
| **Total** | 584 | 968 | 138,75 | 829,25 | 96 | 234,75 | 18.780.000 |

## Trabajo restante y límite de entrega

| ID POD | Actividad | Responsable | Inicio–fin | Trabajo | Predecesor fin–comienzo |
| ---: | --- | --- | --- | ---: | ---: | --- |
| 78 | Revisión y merge del PR #70 con CI en verde | Josue Rangel | 2026-12-04 – 2026-12-07 | 16 h | 76 |
| 79 | Revisión y merge de RF15 con CI en verde | Josue Rangel | 2026-12-09 – 2026-12-10 | 16 h | 77; 78 |
| 80 | Corregir el 503 de verificación telefónica en E2E y repetir CI | Josue Rangel | 2026-12-11 – 2026-12-14 | 16 h | 79 |
| 30 | Completar ejecución y evidencias de la matriz QA | Diego Becerra | 2026-12-15 – 2026-12-17 | 24 h | 80 |
| 29 | HITO: Software verificado y métrica aprobada | — | 2026-12-17 – 2026-12-17 | 0 h | 30 |
| 33 | Capacitación al personal del Centro Odontológico | Diego Becerra | 2026-12-18 – 2026-12-21 | 16 h | 29 |
| 34 | Puesta en marcha en infraestructura real | Jesus Leal | 2026-12-18 – 2026-12-18 | 8 h | 29; 36 |
| 35 | HITO: Sistema operativo en producción | — | 2026-12-21 – 2026-12-21 | 0 h | 33; 34 |

La cadena Josue → QA → capacitación exige **11 jornadas de 8 h** desde el 04/12: seis de revisión, integración y reparación, tres de QA y dos de capacitación. Hasta el 15/12 inclusive hay **7 jornadas** desde el 04/12 (se excluye el festivo del 08/12). La puesta en marcha se solapa con la capacitación porque la asume Jesus; el hito exige ambas. No se incluyó B13 (WhatsApp Embedded Signup): queda para después de la entrega. La matriz QA debe dejar resultado y evidencia en las secciones 13/14; la reparación del 503 en `POST /api/v1/public/phone-verifications` se planifica, no se ejecutó en esta entrega.

## Verificación

| Comprobación | Resultado observado |
| --- | --- |
| Apertura nativa sin GUI | `LocalFileImporter` reabrió el candidato. De 57 a 84 filas (de 33 a 56 filas de cronograma, más 28 filas de presupuesto). Nueva fase «Ampliación SaaS y seguridad»; infraestructura real bajo transición. |
| Línea base 0 | 57 filas con inicio de base: 584 h de hojas, 46.720.000 COP de honorarios y 5.215.106 COP de costos fijos de base. |
| Terminación | ID 35 el 21/12/2026, duración 0; desfase de cuatro días laborables. |
| Lista de solapamientos | Suma diaria del trabajo de todas las asignaciones simultáneas leídas del POD reabierto: máximo 8 h (100 %) por persona tanto en el histórico como en el plan restante. Ningún día supera el tope. |
| Horas y costos | 234,75 h × 80.000 COP/h = 18.780.000 COP; fijos 7.312.937 COP; total 26.092.937 COP conciliado con el presupuesto. |
| Segundo ciclo de guardado/apertura | Misma estructura de filas, fechas, avances, enlaces, línea base, notas de esfuerzo equivalente, asignaciones, carga diaria, trabajo y costos. No se exige identidad binaria del serializado. |
| Interfaz gráfica | No se comprobó visualmente: `xvfb-run` no está disponible. |

## Fuentes

Consultadas el **02/12/2026**: `git log origin/main` (corte `21bf0b0`), [PR del repositorio](https://github.com/jesusdleal06/softwareII/pulls?q=is%3Apr+is%3Amerged) (69 fusionados al corte de la consulta), [PR #70](https://github.com/jesusdleal06/softwareII/pull/70) y [control de cambios y versiones](../Documentacion/pruebas/Actividad%20módulo%202_Tabla%20Control%20de%20cambios%20y%20versiones.docx). V0.x/V1.x son versiones de ese documento; V22/V23/V25 son migraciones. Se atribuye por autor de commit y se contrasta con el registro documental; el fork no identifica autoría. Equivalencias: `josuerangel2005` / Yenderson Josué Rangel Martínez = Josue Rangel; `DiegoAndres4` / Diego Becerra = Diego Becerra; `jesusdleal06` = Jesus Leal.

## Apéndice — cronología por paquete

En P8 y RF15 la última evidencia cierra solo la porción de implementación observada; no certifica el merge. En QA, la evidencia histórica no sustituye la ejecución final de la matriz. Los IDs de referencia son los de la línea base; los IDs de las nuevas filas son los del POD reabierto.

| Referencia | Paquete | Inicio / última evidencia | Responsable | Avance | Equivalente / humanas h | Evidencia o pregunta abierta |
| ---: | --- | --- | --- | ---: | ---: | --- |
| 1 | Identificar requerimientos | — | — | — | — | Resumen sin asignación; se deriva de las filas hijas. |
| 2 | Entrevista en Villadent | — | — | 0 % | — | No se encontró acta ni fecha de entrevista. |
| 3 | Especificacion de requerimientos RF y RNF | 2026-09-10 / 2026-10-06 | Josue Rangel | 100 % | 8 / 4,75 | a24e761; 3fe49e5; V0.1–0.4; sin PR para la especificación inicial. Jesus y Diego figuran también en el control documental. |
| 4 | Product Backtlog e historias en Jira | — | — | 0 % | — | No se encontró evidencia del backlog en Jira. |
| 5 | Documento de requisitos aprobado | — | — | 0 % | — | No se encontró aprobación formal del documento. |
| 6 | Diseñar la arquitectura del sistema y modelo de datos | — | — | — | — | Resumen sin asignación; se deriva de las filas hijas. |
| 7 | Prototipos de interfaz UX/UI en Figm | — | — | 0 % | — | Se acredita un prototipo web en V0.5, no un entregable de Figma. |
| 8 | Definición de la arquitectura de 3 capas | 2026-10-19 / 2026-10-23 | Josue Rangel | 100 % | 24 / 2,5 | 77a83ea–98428e9; V1.5; integración directa en main. |
| 9 | Modelado de BD PostgreSQL (MER) y Clases | 2026-10-22 / 2026-10-23 | Josue Rangel | 100 % | 32 / 2 | 22fd075–e73bfff; V1.5–1.6; se comprueba el esquema, no la aprobación de un MER. |
| 10 | Validación de prototipos con personal (Timeboxing) | — | — | 0 % | — | No se encontró validación con el personal. |
| 11 | HITO: Arquitectura y Prototipos Base Validados | — | — | 0 % | — | No se encontró aprobación formal de arquitectura y prototipos. |
| 12 | Desarrollar la aplicación y módulos del sistema (RAD) | — | — | — | — | Resumen sin asignación; se deriva de las filas hijas. |
| 13 | Configurar repositorio GitHub y ramas de trabajo | 2026-09-09 / 2026-09-09 | Jesus Leal | 100 % | 8 / 8 | 828655f; commit inicial, sin PR para la creación. |
| 14 | Aprovisionamiento de BD en Neon Cloud | — | — | 0 % | — | No ejecutado: sustituido por PostgreSQL en infraestructura propia. |
| 15 | Módulo de autenticación JWT y control de acceso por rol | 2026-10-23 / 2026-10-23 | Josue Rangel | 100 % | 32 / 2 | 4a08a88; V1.5; integración directa en main. |
| 16 | Módulo de agendas independientes por odontólogo | 2026-10-23 / 2026-10-23 | Josue Rangel | 100 % | 32 / 2 | 172737e; V1.6; integración directa en main. |
| 17 | Configuración de duración según procedimiento | 2026-10-23 / 2026-10-23 | Josue Rangel | 100 % | 24 / 1,5 | e73bfff; V1.5–1.6; integración directa en main. |
| 18 | Portal web de auto-agendamiento para pacientes | 2026-10-14 / 2026-10-24 | Josue Rangel | 100 % | 48 / 4,5 | 9e80c13, 2460cac; #1 y V0.5, V1.9. V0.5 acredita el prototipo a Jesus; la integración corresponde a Josue. |
| 19 | Vista unificada de agenda y registro manual (Auxiliar | 2026-10-23 / 2026-12-02 | Diego Becerra | 100 % | 40 / 8 | c18e57d (Josue), b353ed2 (Diego); #14, #64–65; V1.6, V1.56–1.60. Se modela a Diego como responsable del cierre. |
| 20 | Integración API WhatsApp para recordatorios | 2026-10-23 / 2026-11-28 | Josue Rangel | 100 % | 48 / 7 | ed45511, f5d0f25, 71344bc; #20, V1.7. Las mejoras SaaS y posteriores se separan. |
| 21 | Lógica de confirmación/cancelación vía Webhook | — | — | 0 % | — | No ejecutado como se planteó: V1.7 y ed45511/f5d0f25 acreditan un enlace de gestión en el paquete de recordatorios, no el webhook original. La confirmación posterior se estima aparte. |
| 22 | Módulo de generación de reportes administrativos | 2026-10-23 / 2026-11-29 | Josue Rangel | 100 % | 32 / 7,25 | 764b61d, 04a2419; #5–6, #29; V1.8, V1.16. |
| 23 | HITO: Aplicación Desarrollada e Integrada | 2026-10-24 / 2026-10-24 | — | 100 % | — | 2460cac; V1.9, integración inicial; no certifica producción. |
| 24 | Ejecutar pruebas y aseguramiento de calidad (QA) | — | — | — | — | Resumen sin asignación; se deriva de las filas hijas. |
| 25 | Pruebas funcionales contra Criterios de Aceptación | 2026-11-26 / 2026-11-27 | Josue Rangel | 100 % | 32 / 2 | c7294a3; #7 y V1.17; automatización parcial, no equivale a ejecución completa de la matriz. |
| 26 | Pruebas de estrés transaccional y concurrencia | 2026-11-26 / 2026-11-27 | Josue Rangel | 100 % | 16 / 1 | a9e8c8d y otros commits del bloque no funcional; #8, #12; V1.18; alcance de la ejecución no funcional según registro, sin certificación independiente del estrés productivo. |
| 27 | Medición y corrección de defectos (Métrica EED) | 2026-11-26 / 2026-11-27 | Josue Rangel | 100 % | 24 / 1,5 | 128839e; #8–9, #12; correcciones documentadas; no consta aprobación EED. |
| 28 | HITO: Software verificado y métrica aprobada | — | — | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| 29 | Desplegar el sistema en la nube y realizar la transición | — | — | — | — | Resumen sin asignación; se deriva de las filas hijas. |
| 30 | Configurar CI/CD y despliegue en Vercel, Render y Neon | — | — | 0 % | — | No ejecutado como se planteó: Vercel sí; Render y Neon no. Véase la tarea de infraestructura real. |
| 31 | Capacitación al personal del Centro Odontológico | — | Diego Becerra | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| 32 | Puesta en marcha en infraestructura real | — | Jesus Leal | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| 33 | HITO: Sistema operativo en producción | — | — | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| Nuevo 62 | Ampliación SaaS y seguridad | — | — | — | — | Resumen sin asignación; se deriva de las filas hijas. |
| Nuevo 63 | RF11 · Perfil del odontólogo | 2026-11-26 / 2026-11-27 | Josue Rangel | 100 % | 32 / 2 | #4, #16, #18; V1.15, V1.21–1.22. |
| Nuevo 64 | RF11 · Perfil de la auxiliar | 2026-12-01 / 2026-12-02 | Diego Becerra | 100 % | 16 / 3 | #51, #66–67; V1.61–1.63; #51 es antecedente del odontólogo y no fija inicio de auxiliar. |
| Nuevo 65 | RF12 · Gestión de procedimientos | 2026-11-27 / 2026-11-27 | Josue Rangel | 100 % | 24 / 1,5 | 559e346; #19; V1.23. |
| Nuevo 66 | RF13 · Gestión del personal | 2026-11-27 / 2026-11-27 | Josue Rangel | 100 % | 32 / 2 | 1889292; #19; V1.23. |
| Nuevo 67 | RF14 · Núcleo y aislamiento multi-clínica | 2026-11-28 / 2026-11-28 | Josue Rangel | 100 % | 48 / 7 | 1d7850d, 021c4b7; #22–23; V1.25–1.30. |
| Nuevo 68 | RF14 · Frontend multi-clínica | 2026-11-28 / 2026-11-29 | Diego Becerra | 100 % | 48 / 8 | 6807e3f; V1.31; integración directa, no se identificó PR independiente. |
| Nuevo 69 | RF14 · Integraciones multi-clínica | 2026-11-29 / 2026-12-01 | Diego Becerra | 100 % | 48 / 6,75 | 0066319, ea3e86f, 9a86a08; #41, #43, #54; V1.31. Josue también intervino en #24, #27–28. |
| Nuevo 70 | RF14 · Correcciones P7–P12 | 2026-11-29 / 2026-11-30 | Diego Becerra | 100 % | 24 / 3 | 8ac656a; #31, #33, #39–40; V1.32–1.38; Josue participó en #30 y #36. |
| Nuevo 71 | RF14 · Panel de plataforma | 2026-11-30 / 2026-12-02 | Josue Rangel | 100 % | 40 / 4,5 | #50, #52, #59, #69; V1.52, V1.65. |
| Nuevo 72 | Segundo factor TOTP del personal | 2026-11-30 / 2026-12-01 | Diego Becerra | 100 % | 32 / 4 | 3af0f51; #46; migración V23. |
| Nuevo 73 | Verificación del correo del personal | 2026-11-30 / 2026-12-01 | Diego Becerra | 100 % | 32 / 4 | 600f641, 410cb08, e614616; #44, #49, #55; migración V22. |
| Nuevo 74 | Verificación telefónica por WhatsApp entrante | 2026-11-27 / 2026-12-02 | Josue Rangel | 100 % | 40 / 3 | 16f3842; #62–63, #68; V1.55, V1.64; migración V25. |
| Nuevo 75 | Confirmación y recordatorio por WhatsApp | 2026-12-01 / 2026-12-01 | Josue Rangel | 100 % | 24 / 6 | 06a193c; #61; V1.54. |
| Nuevo 76 | P8 · Dominios personalizados (#70): implementación observada | 2026-12-02 / 2026-12-02 | Josue Rangel | 100 % | 24 / 2,5 | 8f8d699, 6b06bfc, 173c4a4; #70 abierto. |
| Nuevo 77 | RF15 · Recuperación de contraseña: implementación observada | 2026-12-02 / 2026-12-02 | Josue Rangel | 100 % | 32 / 3,5 | 3fdb709, f754050, 3a6d3ab; referencia local feat/staff-password-recovery; sin merge. |
| Nuevo 36 | Vercel y Raspberry Pi con Tailscale Funnel | 2026-11-24 / 2026-11-27 | Josue Rangel | 100 % | 16 / 1 | 006541f, bfcd539; #9/#12; V1.19; configuración versionada, no acta de alta ni salida a producción. |
| Nuevo 37 | PostgreSQL en infraestructura propia | 2026-10-19 / 2026-10-19 | Josue Rangel | 100 % | 16 / 7 | 92cc2cf; PostgreSQL local; posteriormente se mantiene PostgreSQL en infraestructura propia. No se usó Neon. |
| Nuevo 78 | Revisión y merge del PR #70 con CI en verde | — | Josue Rangel | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| Nuevo 79 | Revisión y merge de RF15 con CI en verde | — | Josue Rangel | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| Nuevo 80 | Corregir el 503 de verificación telefónica en E2E y repetir CI | — | Josue Rangel | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| Nuevo 81 | Despliegue del backend y la base en Oracle Cloud | — | Josue Rangel | 0 % | — | Pendiente; se corresponde con la tarea 30 (CI/CD y despliegue). Sustituye Render/Neon por Oracle Cloud. |
| Nuevo 30 | Completar ejecución y evidencias de la matriz QA | — | Diego Becerra | 0 % | — | Pendiente; fechas previstas en la tabla anterior. |
| Nuevo 12 | Prototipo web y ajustes iniciales de accesibilidad | 2026-10-14 / 2026-10-15 | Jesus Leal | 100 % | 40 / 16 | V0.5–0.6 acreditan prototipo y ajustes a Jesus. Fechas del registro, no se identificó su primer commit para el prototipo separado; #1 contiene la posterior reconstrucción de Josue. |

## Esfuerzo equivalente estimado (sin IA) de las tareas nuevas

Las referencias en esta tabla son IDs de la línea base. Las horas de implementación de P8 y RF15 no incluyen las revisiones y merges, que conservan sus 16 h por separado en el plan de cierre.

| Paquete | Referencia de línea base | Horas equivalentes | Razón de la analogía |
| --- | --- | ---: | --- |
| RF11 · Perfil del odontólogo | 15 · Módulo de autenticación JWT y control de acceso por rol | 32 | Perfil de odontólogo con APIs por rol, persistencia, foto y edición; comparable al módulo de acceso por rol. |
| RF11 · Perfil de la auxiliar | 10 · Validación de prototipos con personal (Timeboxing) | 16 | Ampliación del perfil existente a un actor y su ficha pública; comparable a un ajuste de interfaz acotado. |
| RF12 · Gestión de procedimientos | 17 · Configuración de duración según procedimiento | 24 | Catálogo CRUD de procedimientos, reglas de duración y vínculo con odontólogos; comparable a configurar duración por procedimiento. |
| RF13 · Gestión del personal | 15 · Módulo de autenticación JWT y control de acceso por rol | 32 | Administración de personal, permisos y ciclo de altas; comparable al módulo de acceso por rol. |
| RF14 · Núcleo y aislamiento multi-clínica | 20 · Integración API WhatsApp para recordatorios | 48 | Aislamiento de datos más reglas y API de plataforma; comparable a la integración transversal de WhatsApp, con datos y lógica en varias capas. |
| RF14 · Frontend multi-clínica | 18 · Portal web de auto-agendamiento para pacientes | 48 | Adaptación del flujo público y personal al contexto de clínica; comparable a entregar el portal web de agendamiento. |
| RF14 · Integraciones multi-clínica | 20 · Integración API WhatsApp para recordatorios | 48 | Integración por clínica de correo, WhatsApp, webhook y activos; comparable a la integración original de recordatorios entre servicios. |
| RF14 · Correcciones P7–P12 | 27 · Medición y corrección de defectos (Métrica EED) | 24 | Lote de correcciones verificables de comportamiento y consistencia; comparable a la corrección de defectos prevista. |
| RF14 · Panel de plataforma | 19 · Vista unificada de agenda y registro manual (Auxiliar | 40 | Nuevo panel con navegación y operaciones administrativas; comparable a la vista unificada de agenda y registro. |
| Segundo factor TOTP del personal | 15 · Módulo de autenticación JWT y control de acceso por rol | 32 | TOTP, alta del factor y validación en el ingreso; comparable al módulo de autenticación. |
| Verificación del correo del personal | 15 · Módulo de autenticación JWT y control de acceso por rol | 32 | Verificación del correo con restricciones de ingreso, invitación y reemisión; comparable al módulo de autenticación. |
| Verificación telefónica por WhatsApp entrante | 21 · Lógica de confirmación/cancelación vía Webhook | 40 | Flujo entrante, correlación de mensajes y verificación; comparable al procesamiento de eventos por webhook. |
| Confirmación y recordatorio por WhatsApp | 17 · Configuración de duración según procedimiento | 24 | Extensión de reglas de un flujo existente con confirmación y aviso; comparable a añadir reglas por procedimiento, sin reconstruir la integración. |
| P8 · Dominios personalizados (#70): implementación observada | 27 · Medición y corrección de defectos (Métrica EED) | 24 | Cambios de validación y enrutamiento DNS/host observados en el PR abierto; comparable al lote de correcciones. Solo implementación observada, sin revisión ni merge. |
| RF15 · Recuperación de contraseña: implementación observada | 15 · Módulo de autenticación JWT y control de acceso por rol | 32 | Flujos de recuperación, cambio y reinicio de credenciales observados; comparable al módulo de autenticación. Solo implementación observada, sin revisión ni merge. |
| Vercel y Raspberry Pi con Tailscale Funnel | 30 · Configurar CI/CD y despliegue en Vercel, Render y Neon | 16 | Configuración del proxy Vercel y backend propio; reemplaza el paquete de despliegue, de tamaño comparable. |
| PostgreSQL en infraestructura propia | 30 · Configurar CI/CD y despliegue en Vercel, Render y Neon | 16 | Preparar PostgreSQL reutilizando configuración y Docker en infraestructura propia; comparable a la preparación de despliegue, menor que un aprovisionamiento Neon nuevo. |
| Prototipo web y ajustes iniciales de accesibilidad | 7 · Prototipos de interfaz UX/UI en Figm | 40 | Prototipo frontend funcional y accesibilidad inicial; sustituye como entregable de diseño al prototipo previsto y toma sus horas como analogía. |

## Preguntas abiertas

- No constan actas de entrevista, aprobaciones formales, validación presencial del prototipo ni evidencias de Jira/Figma. El prototipo acreditado es web. No se debe interpretar el cierre de integración como aceptación clínica.
- El PR #70 estaba abierto y la consulta no devolvió checks; RF15 se observó en una referencia local aún no fusionada. Confirmar revisión y CI en verde antes del cierre.
- Validar con el equipo las horas estimadas, fecha de alta y plan de los servicios, titularidad del dominio y fecha efectiva de go-live. La configuración versionada no acredita por sí sola un despliegue aceptado.
