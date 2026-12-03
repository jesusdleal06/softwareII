# Propuesta de pruebas en la nube

Este documento responde a la evidencia «investigación y propuesta para pruebas
de aplicación o plataformas en la nube». Propone qué probar en la nube, con qué
herramientas y en qué orden, reutilizando lo que ya existe en el repositorio.
No sustituye al plan de pruebas: lo complementa.

## Conclusión

Para este proyecto alcanza con tres capas: un **smoke test** no destructivo tras
cada despliegue, la **suite E2E de Playwright** contra un entorno de pruebas
aislado y las **pruebas de carga k6** que ya existen para RNF04. Las herramientas
gratuitas cubren el curso; los servicios de pago (Azure Load Testing, navegadores
en la nube, Playwright Workspaces) son opcionales y quedan fuera del alcance
mientras no se active el crédito de estudiante de Azure.

La plataforma de despliegue elegida es **Oracle Cloud Always Free**, porque la
suscripción de Azure for Students no se pudo activar. El entorno de pruebas vive
en la misma nube que producción, en una instancia separada.

Nunca se ejecutan pruebas de carga, estrés, volumen o soak contra producción: el
plan las ubica en el entorno de pruebas y prohíbe pruebas destructivas en
producción (secciones 4.2 y 8 del plan).

## Qué significa probar en la nube

| Tipo | Qué valida | Ejemplo en este proyecto |
| --- | --- | --- |
| Despliegue y smoke | Que el sistema quedó arriba y responde lo básico | `Desarrollo/deploy/smoke-test.sh` |
| Funcional E2E | Flujos completos contra una URL desplegada | Playwright en `Desarrollo/frontend/e2e` |
| Carga, estrés y picos | Comportamiento bajo concurrencia | k6 CP-RNF04-02, 03 y 04 |
| Volumen | Rendimiento con muchos datos | k6 CP-RNF04-05 |
| Soak | Estabilidad en el tiempo | k6 CP-RNF04-06 |
| Seguridad dinámica (DAST) | Cabeceras, CORS, configuraciones expuestas | OWASP ZAP baseline |
| Seguridad estática (SAST) | Código y dependencias | Semgrep, Dependency-Check, `pnpm audit` |
| Compatibilidad | Navegadores y tamaños | Playwright + servicios de navegadores |
| Resiliencia | Copias, restauración y caídas | Prueba de restauración de PostgreSQL |
| Observabilidad y costo | Salud, errores, recordatorios, gasto | OCI Monitoring, logs de Docker y Caddy |

## Plataforma de despliegue elegida

| Plataforma | Qué ofrece | Por qué se eligió o no |
| --- | --- | --- |
| Oracle Cloud Always Free | 2 OCPU / 12 GB Ampere A1, PostgreSQL propio en Docker, 10 TB de salida | **Elegida.** Cabe en 0 USD, no duerme y permite los tres roles de la RLS. |
| Azure for Students | 100 USD por 12 meses y servicios gratuitos | No se pudo activar la suscripción. Queda como alternativa evaluada (`Desarrollo/docs/despliegue-produccion.md`, anexo). |
| Heroku Student Pack + Neon | 13 USD/mes durante 24 meses | Postgres Essential solo entrega la credencial `owner`; sin roles adicionales no se puede montar la RLS ([credenciales](https://devcenter.heroku.com/articles/heroku-postgresql-credentials), [planes](https://devcenter.heroku.com/articles/heroku-postgres-plans)). |
| Render gratuito | Servicio web y Postgres gratuitos | El servicio se duerme a los 15 minutos sin tráfico ([render.com/docs/free](https://render.com/docs/free)); el recordatorio de las 18:00 (RF05) no se ejecutaría. |
| Google Compute Engine e2-micro | Instancia gratuita en regiones limitadas | 1 GB de RAM compartida para JVM, PostgreSQL y Caddy; la cuota depende de la región y del disco. No se evaluó a fondo. |
| Raspberry Pi + Tailscale | Hardware propio actual | Depende de la red doméstica y de un túnel; el objetivo es dejar de depender de ella. |

## Comparativa de herramientas

| Herramienta | Qué hace | Costo y plan gratuito | Encaje |
| --- | --- | --- | --- |
| k6 (OSS) | Carga con scripts JavaScript | Software libre, licencia AGPL-3.0; se ejecuta local o en CI sin costo ([github.com/grafana/k6](https://github.com/grafana/k6)) | Alto: los scripts de `Desarrollo/perf` ya existen |
| Grafana Cloud k6 | k6 gestionado con dashboards | 500 horas de usuario virtual al mes sin tarjeta; Pro desde 19 USD/mes; fórmula `(VUs máximos × minutos) / 60` ([precios](https://grafana.com/pricing/), [medición](https://grafana.com/docs/grafana-cloud/platform/pricing-and-usage/performance-testing/)) | Medio: útil si se quiere historial sin montar infraestructura |
| Azure Load Testing | Carga gestionada en Azure | Consumo por hora de usuario virtual; sin cargo mensual de recurso desde marzo de 2025; mínimo de 10 VUs por motor y, si la prueba dura menos de 10 minutos, se cobran 10 minutos ([precios](https://azure.microsoft.com/en-us/pricing/details/app-testing/), [anuncio](https://techcommunity.microsoft.com/blog/appsonazureblog/azure-load-testing-price-drop-and-usage-limits-to-supercharge-your-testing/4388534)) | Medio: se paga con el crédito; los importes de la página no se citan aquí |
| Playwright (OSS) | E2E en Chromium, Firefox y WebKit | Software libre; los navegadores se instalan localmente ([playwright.dev](https://playwright.dev/)) | Alto: la suite ya está en el repositorio |
| Playwright Workspaces (Azure App Testing) | Navegadores gestionados | Prueba de 30 días con 100 minutos de navegador y un workspace; después se paga por minuto ([prueba gratuita](https://learn.microsoft.com/en-us/azure/app-testing/playwright-workspaces/how-to-try-playwright-workspaces-free), [precios](https://azure.microsoft.com/en-us/pricing/details/app-testing/)) | Bajo: opcional. Microsoft Playwright Testing fue retirado el 8 de marzo de 2026 ([API](https://learn.microsoft.com/en-us/rest/api/playwright/)) |
| OWASP ZAP | DAST; el repositorio usa el baseline pasivo | Software libre ([zaproxy.org](https://www.zaproxy.org/)) | Alto: `Desarrollo/security/zap` ya lo usa |
| Semgrep, Dependency-Check, `pnpm audit` | SAST y dependencias | Gratuitos para el uso del repositorio ([semgrep.dev](https://semgrep.dev/), [owasp.org](https://owasp.org/www-project-dependency-check/)) | Alto: `Desarrollo/security/sast` ya lo usa |
| BrowserStack | Navegadores reales en la nube | Plan Automate Mobile gratis por un año con el Student Developer Pack ([browserstack.com/github-students](https://www.browserstack.com/github-students), [education.github.com/pack](https://education.github.com/pack)) | Medio: útil para CP-RNF01-02 si se quiere ampliar |
| LambdaTest / TestMu AI | Navegadores reales en la nube | Plan Live gratis por un año con el pack ([testmuai.com/github-students](https://www.testmuai.com/github-students/), [education.github.com/pack](https://education.github.com/pack)) | Medio: alternativa a BrowserStack |
| GitHub Actions | Ejecuta smoke, E2E, SAST y k6 en CI | Gratis para repositorios públicos y para runners autoalojados ([facturación](https://docs.github.com/en/actions/concepts/billing-and-usage), [uso incluido](https://docs.github.com/en/billing/reference/product-usage-included)) | Alto: automatiza la evidencia |
| OCI Monitoring y logs de Docker/Caddy | Métricas, logs y alertas | Incluido en Always Free; el agente de Compute Monitoring no genera costo dentro de los límites ([OCI Monitoring](https://docs.oracle.com/en-us/iaas/Content/Monitoring/home.htm), [Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)) | Alto: cierra el ciclo de observabilidad sin costo |

## Entorno de pruebas en la nube

No se prueba contra producción. Se levanta un **entorno separado en Oracle Cloud**
—por ejemplo otra instancia Ampere A1 Always Free, o un compartment con su propia
VM— con su propio PostgreSQL y un frontend de vista previa de Vercel. Reglas:

- Solo datos ficticios y teléfonos del equipo; nunca datos de pacientes reales.
- El perfil `demo,e2e` solo se activa en este entorno aislado y con acceso
  restringido, porque habilita endpoints de prueba y reemplaza WhatsApp por un
  emisor en memoria (`Desarrollo/e2e/README.md`). **Nunca en producción.**
- El smoke test es no destructivo y puede correr también contra producción; las
  pruebas de carga y los escenarios E2E que crean citas, no.
- La instancia de pruebas se destruye al terminar para no consumir cuota ni
  arriesgar la recuperación por inactividad.

## Cómo ejecutar cada prueba

### Smoke test

```bash
Desarrollo/deploy/smoke-test.sh \
  https://api.staging.agendapro.co \
  https://staging.agendapro.co \
  "/tmp/smoke-$(date +%Y%m%dT%H%M%S).txt"
```

### E2E con Playwright

La suite lee `E2E_BASE_URL` (`Desarrollo/frontend/e2e/support`). Contra staging:

```bash
cd Desarrollo/frontend
E2E_BASE_URL=https://staging.agendapro.co npx playwright test --project=chromium-desktop
```

Los escenarios que dependen del perfil `e2e` (enlaces de gestión, correo de
Mailpit) solo funcionan en el entorno aislado con ese perfil. Para CP-RNF01-02
se ejecutan los cuatro proyectos de navegador en escritorio y móvil, como pide
el plan.

### Carga con k6

Los scripts de `Desarrollo/perf` fijan `http://127.0.0.1:8092/api/v1` y
`http://127.0.0.1:4292` en `common.js`. Para lanzarlos contra staging sin tocar
código, abrir un túnel SSH que publique la API de staging en el puerto 8092 y
servir el frontend de staging en 4292; si se prefiere evitar esa fragilidad, la
mejora pendiente es parametrizar `common.js` con variables de entorno.

```bash
ssh -N -L 8092:127.0.0.1:8080 ubuntu@<IP_STAGING>
Desarrollo/perf/run.sh CP-RNF04-02
```

Los criterios medibles salen del plan (sección 12):

| Caso | Criterio |
| --- | --- |
| CP-RNF04-02 | 20 usuarios concurrentes durante 10 minutos consultando disponibilidad y reservando; **p95 < 2 s y cero peticiones fallidas**. |
| CP-RNF04-03 | Rampa de 20 a 200 usuarios en 5 minutos; se busca el punto donde se superan los 2 s, sin citas duplicadas ni perdidas; un minuto después la respuesta vuelve a < 2 s. |
| CP-RNF04-04 | De 1 a 45 usuarios en 10 segundos abriendo el enlace de gestión y confirmando, como el pico de recordatorios de las 18:00; cero fallos y p95 < 2 s. |
| CP-RNF04-05 | 4.000 citas ficticias en el año, 15 por día; agenda del día e informe anual < 2 s. |
| CP-RNF04-06 | 5 usuarios concurrentes durante 2 horas; p95 del último bloque de 10 minutos ≤ primer bloque + 20 %, sin errores y sin crecimiento sostenido de memoria. |

### Seguridad

```bash
Desarrollo/security/sast/run.sh          # Semgrep, Dependency-Check, pnpm audit
Desarrollo/security/zap/run.sh           # baseline pasivo contra un stack aislado
```

El baseline de ZAP no es un escaneo activo y por sí solo no cierra
CP-RNF03-03; se complementa con las cabeceras y el CORS del smoke test y con la
revisión de `actuator`.

## Cronograma

| Semana | Actividad | Evidencia |
| --- | --- | --- |
| 1 | Levantar staging y ejecutar smoke | Reporte del script |
| 2 | E2E funcional y compatibilidad | Salida de Playwright por navegador |
| 3 | Carga CP-RNF04-02 y 03 | JSON y texto de k6 |
| 4 | Pico CP-RNF04-04, volumen 05 y soak 06 | Reportes de k6 |
| 5 | SAST, ZAP y restauración de copia | Reportes de seguridad y de restauración |

## Plantilla de evidencia

| Fecha | Ambiente | Commit | Prueba | Resultado | Evidencia |
| --- | --- | --- | --- | --- | --- |
| | | | | | |

## Puntos por verificar

- Los importes de Azure Load Testing se publican en la página de precios y no se
  copian aquí; confirmarlos antes de presupuestar.
- La vigencia exacta de los planes gratuitos de BrowserStack y LambdaTest se
  confirma en `education.github.com/pack`.
- El precio de Vercel Pro y el costo de los recursos fuera de Always Free se
  consultan en las páginas oficiales de Oracle y Vercel.
- Confirmar la disponibilidad de la forma Ampere A1 en la región elegida al
  crear la cuenta; es un supuesto de la propuesta.
- La fecha de retiro de Microsoft Playwright Testing se verificó en la
  documentación de la API; conviene revisarla antes de adoptar Playwright
  Workspaces.
