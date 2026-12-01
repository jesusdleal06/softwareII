# Villadent — presupuesto operativo mensual (COP)

**Escenario de referencia:** tres integrantes, tres facturas domésticas completas en Cúcuta (estrato 3), un despliegue compartido y tres licencias individuales de OpenCode Go. Precios consultados el 30/11/2026. Son estimaciones de planificación, no facturas ni una cotización con impuestos incluidos.

| Rubro | Base de cálculo mensual | Equipo (COP) |
|---|---|---:|
| Energía | 200 kWh por hogar como supuesto: 173 × 903,282 + 27 × 1.062,6847 = 184.960 COP por hogar (redondeado). Tarifa CENS de noviembre; no incluye alumbrado público, aseo ni otros conceptos municipales no conocidos. | 554.880 |
| Agua y alcantarillado | 85.000 por hogar. Estimación aportada, no tarifa verificada: reemplazar por el total de la factura. | 255.000 |
| Internet fijo | 100.000 por hogar. Estimación aportada: la consulta pública no confirmó precio final por dirección. | 300.000 |
| Datos móviles de respaldo | 23.000 por línea; plan Virgin Mobile de un mes, sin descontar promociones de suscripción. Confirmar cobertura en los tres domicilios. | 69.000 |
| Infraestructura compartida | Vercel Pro (1 puesto de despliegue, USD 20) + Render (1 instancia de 512 MB, USD 7) + Neon Free (USD 0 dentro de cuota): USD 27, no tres despliegues. | 94.458 |
| Depreciación y mantenimiento | Reserva estimada, no factura: 100.000 por equipo; equivale, por ejemplo, a reservar el valor de un equipo de 3.600.000 durante 36 meses. No sumar otra depreciación por el mismo activo. | 300.000 |
| IA de desarrollo: OpenCode Go | 3 suscripciones individuales × USD 10. Tokens dentro de los límites del plan, sin recargas ni API adicional. | 104.954 |
| **Subtotal** | | **1.678.292** |
| Contingencia | 10 % del subtotal, redondeado al peso. Es reserva, no gasto ya causado. | 167.829 |
| **Total mensual** | **615.374 COP por integrante en promedio** (no multiplicar el promedio redondeado). | **1.846.121** |

**Comparación:** 348.379 COP/mes menos que los 2.194.500 originales, aun incluyendo IA. **7.384.484 COP** es el escenario en que **todos** los rubros se mantienen durante cuatro mensualidades completas, no el costo confirmado del cronograma. La decisión de cubrir tres facturas domésticas completas no fija la fecha de alta de la nube ni de las licencias. Para el cronograma ajustado con cierre máximo el 15/12/2026, OpenCode Go se presupuesta desde el inicio del desarrollo y cada servicio de nube desde su aprovisionamiento. Una activación a mitad de mes no genera automáticamente dos cargos por cruzar al mes siguiente: se contarán los ciclos desde el alta y se distinguirán de la facturación por uso. Para el cierre, contar los ciclos de cada proveedor desde su activación, sustituir las estimaciones domésticas por los totales facturados (incluidos los cargos adicionales) y recalcular la reserva sobre la nueva base. No sumar esta provisión a los importes facturados. No incluye honorarios ni margen de ganancia.

### Presupuesto incorporado al Gantt revisado

| Mes | Criterio | COP, con contingencia |
|---|---|---:|
| Septiembre | Base doméstica y equipos | 1.626.768 |
| Octubre | Base y primer ciclo de IA desde 02/10; Neon Free desde 02/10 | 1.742.217 |
| Noviembre | Base, segundo ciclo de IA y provisión de un ciclo de Vercel/Render desde CI/CD (09/11) | 1.846.121 |
| **Operación hasta entrega** | **Cierre previsto 16/11; sin operación posterior ni factura de diciembre** | **5.215.106** |

Honorarios previstos: **46.720.000 COP** por 584 horas. Total de planificación, sin margen comercial: **51.935.106 COP**. Las filas son provisiones, no facturas. Si se mantiene el financiamiento doméstico en diciembre, reservar fuera del cronograma otros 1.626.768 COP con contingencia. La atención de producción después del cierre requiere su propio presupuesto.

### Fuentes y límites

- [CENS, tarifas por mes](https://www.cens.com.co/clientes-y-usuarios/tarifas-de-energia), [boletín de noviembre de 2026](https://www.cens.com.co/Portals/cens/clientes-y-usuarios/Tarifas-de-energia/T2026/Tarifas_CENS_202611_.pdf): estrato 3, umbral de 173 kWh para municipios por debajo de 1.000 m. El consumo supuesto no es una media estadística. Para conciliar facturas completas hay que sustituir la estimación por el importe real con sus cargos adicionales.
- [Aguas Kpital Cúcuta](https://www.akc.com.co/): el sitio impidió la consulta automatizada (403). [Claro Colombia, internet hogar](https://www.claro.com.co/personas/servicios/servicios-hogar/internet/): planes publicados, sin importe verificable para los domicilios. No presentar estos dos rubros como precios de mercado comprobados.
- [Virgin Mobile Colombia](https://www.virginmobile.co/): precio base publicado de 23.000 COP por un mes.
- [Vercel](https://vercel.com/pricing), [Render](https://render.com/pricing), [Neon](https://neon.com/pricing): escenario mínimo, no dimensionamiento de producción. Neon Free incluye 100 CU-h por proyecto y mes; revisar almacenamiento, transferencia, disponibilidad y copias antes de producción. Añadir puestos Vercel solo si más personas requieren acceso de pago. No incluye dominio propio ni tráfico facturable de WhatsApp: cotizar al conocer dominio y volumen de mensajes.
- [OpenCode Go](https://opencode.ai/go), [límites de consumo](https://opencode.ai/docs/go/): el consumo incluido depende del modelo; no equivale a un número fijo de tokens. Evitar excedentes facturables o registrarlos por separado si se autorizan.
- [TRM oficial en Datos Abiertos Colombia](https://www.datos.gov.co/resource/32sa-8pi3.json?%24where=vigenciadesde%3D%272026-11-28T00%3A00%3A00.000%27): 3.498,46 COP/USD, vigente del 28 al 30/11/2026. Redondeo por rubro de equipo al peso. Revisar TRM, impuestos aplicables, comisión de tarjeta y consumo al recibir las facturas.
