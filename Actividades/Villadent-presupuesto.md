# Villadent — presupuesto actualizado (COP)

**Previsión hasta el 21/12/2026: 26.092.937 COP**, incluidos honorarios y operación. Corte de evidencia: 02/12/2026. No son facturas, horas medidas ni una cotización.

## Cobertura de especificaciones

| Especificación | Aplicación |
| --- | --- |
| S1–S2 | Se conserva la línea base y se compara con la previsión del POD reabierto, incluida la infraestructura identificada en el repositorio. |
| S3 | Se mantienen las tres personas, la tarifa de 80.000 COP/h, la base doméstica de Cúcuta (estrato 3) y la separación de honorarios y operación. |

## Método

Se aplica el criterio **Esfuerzo equivalente** (Log L5). Las analogías y las horas de base del trabajo ejecutado representan **esfuerzo equivalente estimado (sin IA)**, registrado en las notas de las tareas, sin carga ni costo. Solo se valoran las horas humanas históricas estimadas dentro de cada ventana real y las horas humanas del plan restante, a **80.000 COP/h**. La diferencia representa, para este modelo, productividad atribuida al uso de IA; no mide un ahorro causal, horas efectivamente trabajadas ni la contribución de cada herramienta. Los ciclos de suscripción se cargan completos en el mes del alta o la renovación estimada; no se prorratean y no se cargan dos veces por atravesar un fin de mes. Las fechas de facturación no se pudieron comprobar.

## Honorarios

| Integrante | Base h | Equivalente sin IA h | Humanas históricas h | Diferencia h | Humanas restantes h | Total humano h | Honorarios COP |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Diego Becerra | 176 | 240 | 36,75 | 203,25 | 40 | 76,75 | 6.140.000 |
| Josue Rangel | 208 | 680 | 78 | 602 | 48 | 126 | 10.080.000 |
| Jesus Leal | 200 | 48 | 24 | 24 | 8 | 32 | 2.560.000 |
| **Total** | 584 | 968 | 138,75 | 829,25 | 96 | 234,75 | 18.780.000 |

## Operación mensual

| Rubro (COP, equipo) | Sep. 2026 | Oct. 2026 | Nov. 2026 | Dic. 2026 |
| --- | ---: | ---: | ---: | ---: |
| Energía doméstica | 554.880 | 554.880 | 554.880 | 554.880 |
| Agua y alcantarillado | 255.000 | 255.000 | 255.000 | 255.000 |
| Internet fijo | 300.000 | 300.000 | 300.000 | 300.000 |
| Datos móviles | 69.000 | 69.000 | 69.000 | 69.000 |
| Depreciación y mantenimiento | 300.000 | 300.000 | 300.000 | 300.000 |
| OpenCode Go | 0 | 34.906 | 34.906 | 34.906 |
| Codex (ChatGPT Plus) | 0 | 69.812 | 69.812 | 69.812 |
| Claude Code (Claude Pro) | 0 | 69.812 | 69.812 | 69.812 |
| Vercel Pro | 0 | 0 | 69.812 | 0 |
| Raspberry Pi (energía incremental) | 0 | 0 | 1.160 | 3.481 |
| Tailscale Funnel / Standard | 0 | 0 | 0 | 27.925 |
| Oracle Cloud Always Free (VM Ampere A1) | 0 | 0 | 0 | 0 |
| Oracle Cloud Always Free (PostgreSQL en Docker) | 0 | 0 | 0 | 0 |
| Oracle Cloud Always Free (almacenamiento y egreso) | 0 | 0 | 0 | 0 |
| Cloudinary Free | 0 | 0 | 0 | 0 |
| SMTP preexistente | 0 | 0 | 0 | 0 |
| WhatsApp Cloud API | 0 | 0 | 279 | 1.675 |
| Reserva anual .co | 0 | 0 | 104.683 | 0 |
| Subtotal | 1.478.880 | 1.653.410 | 1.829.344 | 1.686.491 |
| Contingencia (10 %) | 147.888 | 165.341 | 182.934 | 168.649 |
| **Total actualizado** | 1.626.768 | 1.818.751 | 2.012.278 | 1.855.140 |
| Línea base (anterior) | 1.626.768 | 1.742.217 | 1.846.121 | 0 |

- **Base doméstica:** se conservan tres facturas completas, también en diciembre, porque no se dispone de facturas desagregadas ni se prevé cancelar los servicios al entregar. Energía: 200 kWh por hogar, 173 × 903,282 + 27 × 1.062,6847, redondeado por hogar. Agua e internet: 85.000 y 100.000 por hogar, estimaciones sin factura; móvil: 23.000 por línea; equipos: reserva de 100.000 por persona al mes. Se aplica 10 % al subtotal mensual redondeado al peso.
- **IA:** se presupuesta una cuenta de cada plan por ciclo (USD 10 / 20 / 20). Reparto sin comprobar: Diego, OpenCode Go; Josue, Codex con ChatGPT Plus; Jesus, Claude Code con Claude Pro. Se supone alta el 14/10 (primeros commits del frontend) y renovaciones el 14/11 y 14/12. No se presuponen recargas, consumo de API ni un número fijo de tokens.
- **Vercel:** Hobby solo para uso personal no comercial. Para el SaaS en producción clínica, se provisiona Pro con un puesto (USD 20 por ciclo, supuesto alta 24/11, primera configuración versionada del proxy). La siguiente renovación, 24/12, queda después del cierre previsto; no es confirmación del plan activo ni de la fecha de pago.
- **Raspberry Pi y Tailscale:** equipo existente; no se vuelve a comprar. Potencia de planificación 5–8 W, punto medio 6,5 W: 0,0065 kW × 24 h × días (7 en noviembre desde el 24 y 21 en diciembre por el cierre previsto) × tarifa marginal CENS de 1.062,6847 COP/kWh. El Funnel no tiene cargo separado. Personal (USD 0) se supone para la etapa académica; se reserva Standard (USD 8 por un usuario operador) desde diciembre para producción. Confirmar plan y número de usuarios de la red. Estos valores se mantienen como costo **hasta la fecha de migración** al nuevo destino de producción.
- **Oracle Cloud Always Free:** el backend y PostgreSQL 16 pasan a una VM Ampere A1 (ARM64, Ubuntu 24.04) y a un contenedor en esa misma VM, dentro de los límites Always Free. Se provisionan en 0 COP porque la oferta no cobra dentro de sus límites y no se incluye consumo por encima de ellos. La tarjeta solo se usa para verificar identidad, no como gasto. El total mensual no cambia: las filas nuevas son 0 y las de Raspberry Pi/Tailscale siguen contando hasta la migración. Verificar vigencia de la oferta y capacidad de la región al desplegar.
- **Cloudinary y SMTP:** Cloudinary Free, USD 0 si se respetan sus 25 créditos mensuales; verificar el consumo conjunto de imágenes, PDF y transferencia. El SMTP de la plataforma apunta por defecto a Gmail; se asume reutilizar la cuenta SaaS existente sin costo incremental. No se confirmó plan, cuota ni facturación.
- **WhatsApp Cloud API:** tarifa de lista para Colombia, USD 0,0008 por mensaje entregado, tanto utilidad como autenticación. Provisión de 100 plantillas equivalentes en noviembre y 600 en diciembre (300 citas × una confirmación y un recordatorio). La verificación actual la inicia el paciente; no se presupone un OTP saliente ni se cuentan mensajes recibidos como plantillas. Si se vuelve a usar una plantilla de autenticación, cada envío entregado se añade a esa tarifa. No se descuentan ventanas gratuitas ni se imputan cargos de un intermediario. La cifra de noviembre es reserva de pruebas, no consumo certificado.
- **Dominio:** la documentación y la configuración indican `agendapro.co`, `admin.agendapro.co` y comodín. Se reserva un solo registro anual .co, USD 29,99, en noviembre como supuesto; referencia de renovación USD 24,80, no sumada. No se verificó registrador, fecha de compra ni titularidad. No incluye dominios comprados por las clínicas.
- **Al 15/12:** no se reduce diciembre a media mensualidad. Solo para compararlo con el límite, manteniendo los demás supuestos y el volumen reservado, 15 en vez de 21 días de Raspberry Pi reduce diciembre en **1.093 COP** con contingencia. La tabla financia el cierre previsto, no una operación posterior.

## Conciliación y verificación

| Concepto | Línea base (COP) | Histórico estimado + previsión (COP) |
| --- | ---: | ---: |
| Honorarios | 46.720.000 | 18.780.000 |
| Operación | 5.215.106 | 7.312.937 |
| **Total** | **51.935.106** | **26.092.937** |

- **POD reabierto:** 138,75 h humanas históricas estimadas + 96 h humanas restantes = 234,75 h; cuatro costos fijos mensuales ascienden a 7.312.937 COP, sin asignaciones ni trabajo. Las antiguas filas conservan los costos de línea base, no se duplican en la previsión.
- **Segundo ciclo guardar/reabrir:** los valores de línea base, notas, fechas, carga diaria, asignaciones, trabajo y costos no cambiaron. El máximo reabierto fue de 8 h por persona y día, tanto en el histórico como en lo restante.

## Fuentes y límites

Consulta: **02/12/2026**. Conversión al peso con la [TRM del Banco de la República](https://totoro.banrep.gov.co/estadisticas-economicas/faces/pages/Buscador.xhtml), **3.490,60 COP/USD** para ese día. No se imputan IVA, comisiones, exceso de cuota ni diferencia cambiaria; sustituir las provisiones al disponer de facturas.

- Base heredada de [la versión del 01/12](https://github.com/jesusdleal06/softwareII/blob/d8d79c6/Actividades/Villadent-presupuesto.md): [CENS, boletín de noviembre](https://www.cens.com.co/Portals/cens/clientes-y-usuarios/Tarifas-de-energia/T2026/Tarifas_CENS_202611_.pdf), [Aguas Kpital](https://www.akc.com.co/), [Claro Hogar](https://www.claro.com.co/personas/servicios/servicios-hogar/internet/), [Virgin Mobile](https://www.virginmobile.co/). Se reutiliza la tarifa de noviembre como aproximación, no como tarifa observada en todos los meses.
- IA: [OpenCode Go](https://opencode.ai/go), [precio ChatGPT Plus](https://help.openai.com/en/articles/6950777-what-is-chatgpt-plus), [acceso a Codex](https://help.openai.com/en/articles/11369540-using-codex-with-your-chatgpt-plan), [Claude Pro y Claude Code](https://support.claude.com/en/articles/8325606-what-is-the-pro-plan).
- Infraestructura: [Vercel](https://vercel.com/pricing), [reglas de Hobby](https://vercel.com/docs/plans/hobby), [dominios](https://vercel.com/domains/pricing), [Tailscale](https://tailscale.com/pricing), [disponibilidad de Funnel](https://tailscale.com/docs/features/tailscale-funnel), [Cloudinary](https://cloudinary.com/pricing), [Gmail](https://support.google.com/mail/answer/185833), [precios de Meta](https://business.whatsapp.com/products/platform-pricing) y [tarifario Meta en USD de octubre, copia PDF](https://www.gupshup.ai/resources/wp-content/uploads/2026/11/USD_Oct2026.pdf).
- Oracle Cloud: [Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm), [Free Tier](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier.htm) y [lista de precios](https://www.oracle.com/cloud/price-list/).
- Evidencia local: [configuración de Vercel](../Desarrollo/frontend/vercel.json), [propiedades del backend](../Desarrollo/backend/src/main/resources/application.properties), [guía DNS](../Desarrollo/docs/despliegue-dns.md), [PR #61](https://github.com/jesusdleal06/softwareII/pull/61) y [PR #62](https://github.com/jesusdleal06/softwareII/pull/62).
