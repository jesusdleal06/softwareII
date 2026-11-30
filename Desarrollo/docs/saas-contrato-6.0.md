# Contrato §6.0 — perfil público de la clínica

Acuerdo entre los dos desarrolladores sobre la forma exacta del JSON que el frontend consume. Se escribió leyendo el código de `main` en `f540b59`, no de memoria.

Estado: **borrador pendiente de acuerdo**. Falta que B revise y firme.

## 1. Endpoints del contrato

| Método | Ruta | Acceso | Devuelve |
|---|---|---|---|
| `GET` | `/api/v1/public/clinic` | público | `PublicClinicResponse` |
| `GET` | `/api/v1/clinic/settings` | `AUXILIAR` | `ClinicSettingsResponse` |
| `PUT` | `/api/v1/clinic/settings` | `AUXILIAR` | `ClinicSettingsResponse` |

La clínica se resuelve por `Host` o por `X-Clinic-Slug`, nunca por un parámetro de la ruta.

## 2. Forma de `GET /api/v1/public/clinic`

```json
{
  "slug": "villadent",
  "name": "Centro Odontológico Villadent",
  "shortName": "Villadent",
  "address": "Cra. 10 #21-14, Villa Del Rosario, Norte de Santander, Colombia",
  "phone": "+57 314 4223133",
  "whatsapp": "+57 314 4223133",
  "timeZone": "America/Bogota",
  "countryCode": "57",
  "schedule": [
    { "dayOfWeek": 1, "shifts": [
        { "name": "Mañana", "start": "08:00", "end": "12:00" },
        { "name": "Tarde", "start": "14:00", "end": "18:00" } ] },
    { "dayOfWeek": 6, "shifts": [] },
    { "dayOfWeek": 7, "shifts": [ { "name": "Mañana", "start": "08:00", "end": "13:00" } ] }
  ],
  "branding": {
    "logoUrl": "/brand/villadent-logo.png",
    "logoDarkUrl": "/brand/villadent-logo-dark.png",
    "primaryColor": "#0E7490",
    "accentColor": "#F59E0B",
    "siteDescription": "Odontología integral para toda la familia en Villa del Rosario."
  },
  "privacyPolicy": "# Política de privacidad…"
}
```

Los valores de este ejemplo salen de la respuesta real, no de una idea previa. El cuerpo completo, verbatim, está en la sección 2.1.

Reglas que el backend ya garantiza:

- `dayOfWeek` usa 1 = lunes … 7 = domingo.
- `shifts` vacío significa día cerrado.
- `start` y `end` son **texto** `HH:mm`.
- `branding.accentColor` es `#rrggbb` o `null`; el frontend lo aplica solo si alcanza contraste AA con blanco o con la tinta de la paleta, y el tema oscuro lo ignora.
- `branding.logoUrl` es una ruta del sitio (`/…`) o una URL `https://`; nunca una URL relativa a protocolo.
- `privacyPolicy` puede ser `null` si la clínica no la configuró.

### 2.1 Respuesta real capturada

Tomada de `GET /api/v1/public/clinic` con `X-Clinic-Slug: villadent` contra Testcontainers. La prueba `PublicClinicContractTest` falla si esta forma cambia:

```json
{"slug":"villadent","name":"Centro Odontológico Villadent","shortName":"Villadent","address":"Cra. 10 #21-14, Villa Del Rosario, Norte de Santander, Colombia","phone":"+57 314 4223133","whatsapp":"+57 314 4223133","timeZone":"America/Bogota","countryCode":"57","schedule":[{"dayOfWeek":1,"shifts":[{"name":"Mañana","start":"08:00","end":"12:00"},{"name":"Tarde","start":"14:00","end":"18:00"}]},{"dayOfWeek":6,"shifts":[]},{"dayOfWeek":7,"shifts":[{"name":"Mañana","start":"08:00","end":"13:00"}]}],"branding":{"logoUrl":"/brand/villadent-logo.png","logoDarkUrl":"/brand/villadent-logo-dark.png","primaryColor":"#0E7490","accentColor":null,"siteDescription":"Odontología integral para toda la familia en Villa del Rosario."},"privacyPolicy":"# Política de privacidad…"}
```

Dos datos que corrigen la idea previa: `countryCode` es `"57"` (código telefónico, no ISO de país) y `primaryColor` llega en mayúsculas, `#0E7490`. El sábado viaja con `shifts` vacío, que significa cerrado.

`GET /api/v1/clinic/settings` devuelve los mismos campos más `reminderTimes` (`dayBefore`, `sameDay`, en `HH:mm`). `PUT` acepta el mismo objeto y responde igual.

## 3. Tipo actual del frontend

`frontend/src/app/core/models/clinic.model.ts`:

```ts
export interface Clinic { name; shortName; address; phone; whatsapp }
export interface Shift { name: string; start: number; end: number }   // minutos desde medianoche
```

Y `frontend/src/app/core/config/clinic.ts` mantiene las ventanas de atención compiladas (`WEEKDAY_WINDOWS`, `SUNDAY_WINDOWS`, `WINDOWS_BY_DAY`).

## 4. Diferencias reales que hay que resolver

| # | Backend | Frontend hoy | Decisión propuesta |
|---|---|---|---|
| 1 | `shifts[].start` = `"08:00"` | `Shift.start` = `480` (minutos) | B convierte en su capa de mapeo con `fromDateKey`/`toMinutes` equivalentes. No se cambia el backend: el formato ISO `HH:mm` es el del §9 de la guía de backend. |
| 2 | `schedule`, `branding`, `timeZone`, `countryCode`, `privacyPolicy` | no existen en `Clinic` | B amplía el modelo con esos campos; el backend ya los envía. |
| 3 | `branding.primaryColor` y `branding.accentColor` = `#rrggbb` (el acento puede ser `null`) | color por constantes | B los usa como variables CSS de la clínica. |
| 4 | `logoUrl` puede ser ruta del sitio | assets fijos | B resuelve la ruta contra el origen actual. |
| 5 | `dayOfWeek` 1–7 | `getDay()` 0 = domingo | B mapea `dayOfWeek` a índice del arreglo, sin usar `getDay()` directo. |
| 6 | `reminderTimes` solo en `/clinic/settings` | no existe | B lo agrega a la pantalla de configuración; no al sitio público. |

Ninguna diferencia obliga a cambiar el backend. Si B prefiere minutos numéricos en el JSON, eso sí es un cambio de contrato: se decide aquí antes de tocar código.

## 5. Criterios para cerrar el ítem

- [ ] B confirma cada fila de la tabla 4, o propone otra cosa y se acuerda.
- [x] Una petición real a `GET /api/v1/public/clinic` devuelve exactamente estos campos y tipos; la salida está en la sección 2.1 y la fija `PublicClinicContractTest`.
- [ ] El frontend deja de usar `WINDOWS_BY_DAY` como fuente de verdad y toma el horario del endpoint.
- [ ] `Clinic` en el frontend incluye marca, zona horaria y política de privacidad.
- [ ] El ítem queda marcado el mismo día en `saas-tareas-dev-a-backend.md` y `saas-tareas-dev-b-frontend-integraciones.md`.

## 6. Firma

| Rol | Nombre | Fecha |
|---|---|---|
| Desarrollador A (backend) | Yenderson Josué Rangel Martínez | 2026-11-28 |
| Desarrollador B (frontend) | pendiente | — |
