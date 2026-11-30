# Informe de trabajo — SaaS multi-clínica (frontend, integraciones y correcciones)

**Fecha:** 29 de noviembre de 2026
**Repositorio:** `softwareII`
**Rama principal:** `main` en `3956cc5`
**Estado:** árbol limpio, todo integrado y subido

---

## 1. Lo que se arregló en esta sesión

| # | Defecto encontrado | Qué se hizo | Fila |
|---|---|---|---|
| 1 | Las pantallas de administración de plataforma empezaban pegadas al borde de la ventana | Relleno horizontal propio: 16 px en móvil, 24 px en tableta, 32 px desde escritorio | — |
| 2 | La tarjeta «Próximos horarios» decía «no hay cupos» a una clínica recién creada | Muestra los horarios de atención de la clínica, con el mismo formato y título de la tarjeta de siempre | 1.34 |
| 3 | El teléfono que se configuraba nunca aparecía en el sitio público | El pie publica una línea «Teléfono», y la omite cuando coincide con el WhatsApp | 1.36 |
| 4 | Ningún paciente podía agendar en una clínica nueva: la sección «Elige la hora» salía vacía | El odontólogo creado sin horario propio hereda el de su clínica; los dos odontólogos que ya existían se rellenaron a mano, como decisión de negocio (ver V18), no por código | 1.35 |
| 5 | El backend no arrancaba si una clínica cerraba sábado o domingo | El sembrador de demostración respeta los días que la clínica no atiende | 1.37 |
| 6 | «La clínica no abre los sábados» para cualquier día cerrado | El aviso nombra el día real que la clínica cierra, con un solo ayudante compartido | 1.38 |
| 7 | La especialidad del odontólogo aparecía dos veces en su tarjeta | La descripción solo se imprime cuando dice algo distinto de la especialidad | 1.38 |
| 8 | El mensaje de alta de una clínica no decía dónde entrar | El mensaje incluye la dirección pública del sitio nuevo | 1.38 |

### Arreglos previos de la misma tanda

- **Acceso al panel de plataforma**: las pantallas existían pero no se podían abrir desde su host, porque el frontend pedía una clínica que ahí no existe y la tomaba por inexistente.
- **CORS**: el navegador recibía `403` al iniciar sesión desde cualquier host de clínica; la pantalla lo mostraba como «Correo o contraseña incorrectos». Se acepta un host de clínica local cuando el dominio de plataforma es de bucle.
- **Arnés de extremo a extremo**: contaba semanas desde la fecha de la cita en lugar de desde la semana que el selector muestra, así que fallaba según el calendario.
- **Documentación del entorno local**: roles de desarrollo, permiso de CORS y variables de la cuenta de plataforma.

---

## 2. Verificación

| Suite | Resultado |
|---|---|
| Frontend (Vitest) | 70 archivos, **681 pruebas**, 0 fallos |
| Frontend (build + `verify:csp`) | correctos; todos los hashes del CSP declarados |
| Backend (`./gradlew test`) | **483 pruebas**, 0 fallos, 0 errores (eran 481 antes de los dos casos añadidos el 29/11) |
| Backend (`./gradlew check`) | no se re-ejecutó; `test` pasa y genera el reporte de cobertura (`jacocoTestReport`) |
| Extremo a extremo (pila completa) | 30 pasadas, 0 fallidas, 6 omitidas en `run.sh`; las 2 de WebKit pasan con `e2e/webkit.sh` |

Las 6 omitidas no son WebKit: son los seis casos de `e2e/security-headers.spec.ts`, que solo aplican contra el sitio desplegado. WebKit no arranca en este equipo por ICU 74 —el informe acierta en la causa— y por eso el repositorio lo corre en la imagen oficial de Playwright mediante `e2e/webkit.sh`, que es lo que da las 2 pasadas de arriba.

Comprobado además en navegador real: entrada al panel de plataforma, lista de clínicas, marcado de una clínica como inactiva y su reflejo en el sitio público, agendamiento con odontólogo y procedimiento, y las tarjetas del odontólogo ya sin la especialidad repetida.

---

## 3. Lo que falta por revisar

### Decisiones tuyas en la clínica de prueba

1. **`prueba-e2e-01` quedó contaminada.** El perfil `demo` del backend le añadió personal de demostración (Laura, Andrés, Camila), procedimientos de ejemplo y hasta horario de domingo que nadie configuró, y dejó abierto el sábado y el domingo. Sirve para probar, no para presentar.
2. **El odontólogo Josue no está vinculado al procedimiento «Blanqueamiento»**, así que no aparece al elegirlo. Se arregla en el panel, en la pantalla de Procedimientos.

### Pendientes de decisión

3. **Contaminación del sembrador de demostración.** Siembra datos en *todas* las clínicas activas, no solo en las de ejemplo. El arreglo aplicado evita que reviente, no que contamine; acotarlo es una decisión de A. Para presentar, arrancar el backend sin `SPRING_PROFILES_ACTIVE=demo`.
4. **Entrega del código de WhatsApp (503).** Dejado fuera por decisión expresa. Consecuencia: en este entorno no se puede completar una reserva de paciente, ni en la clínica nueva ni en Villadent, porque el envío intenta ir a la API real de Meta con un token de demostración.
5. **Sin cambio ni recuperación de contraseña** desde la interfaz. Si el auxiliar olvida su contraseña, la clínica queda bloqueada. Es funcionalidad nueva y exige decidir si el restablecimiento va por correo o lo hace el administrador de plataforma.
6. **El teléfono se publica como texto, no como enlace `tel:`**. Además, una clínica sin WhatsApp publica su número pero sin ningún enlace de contacto.
7. **La dirección del sitio no se muestra para clínicas con dominio propio** en el mensaje de alta: se calcula desde el host de plataforma, que cubre el caso normal, pero un dominio propio ya verificado no aparece ahí.

### Riesgo que conviene que revise otra persona

8. **Dos archivos del carril de A tienen cambios míos**, autorizados expresamente:
   - `shared/security/SecurityConfig.java` — origen permitido para hosts de clínica locales.
   - `shared/demo/DemoDataSeeder.java` — respeto por los días cerrados al sembrar.

   Ambos están cubiertos por pruebas, pero ninguno ha pasado por revisión de otra persona.

---

## 4. Cómo levantar el entorno

```bash
# Base de datos
cd Desarrollo/backend && docker compose up -d postgres

# Backend (cuenta de plataforma incluida)
export SPRING_PROFILES_ACTIVE=demo
export APP_PLATFORM_DOMAIN=localhost
export BOOTSTRAP_PLATFORM_EMAIL='plataforma@agendapro.co'
export BOOTSTRAP_PLATFORM_PASSWORD='<contraseña fuerte>'
./gradlew bootRun

# Frontend
cd Desarrollo/frontend && corepack pnpm exec ng serve --host 0.0.0.0 --port 4200
```

| Qué | Dónde | Cuenta |
|---|---|---|
| Sitio de una clínica | `http://<slug>.localhost:4200` | pública |
| Panel del personal | `http://<slug>.localhost:4200/ingreso` | `ana@villadent.co` / `villadent2024` |
| Administración de plataforma | `http://admin.localhost:4200/plataforma` | `plataforma@agendapro.co` |

Notas de entorno:

- `APP_PLATFORM_DOMAIN=localhost` es imprescindible en local: sin él, el navegador recibe `403 Invalid CORS request` al iniciar sesión desde un host de clínica.
- `pnpm` no funciona en este equipo por el shim de mise; usar `corepack pnpm` o el binario de pnpm 11.28.5.
- Si el volumen de PostgreSQL ya existía, los roles de desarrollo se crean ejecutando `scripts/db/dev-roles.sql` una vez.

---

## 5. Registro de versiones en la tabla de control de cambios

| Versión | Fecha | Qué registra |
|---|---|---|
| 1.31 | 29/11/2026 | Hito: frontend e integraciones como SaaS multi-clínica |
| 1.32 | 29/11/2026 | Acceso al panel de plataforma desde su host |
| 1.33 | 29/11/2026 | Orígenes de clínica local aceptados (CORS) |
| 1.34 | 29/11/2026 | Horarios de atención visibles en la portada |
| 1.35 | 29/11/2026 | El odontólogo hereda el horario de su clínica |
| 1.36 | 29/11/2026 | Teléfono publicado en el sitio público |
| 1.37 | 29/11/2026 | Arranque del entorno con clínicas que cierran fin de semana |
| 1.38 | 29/11/2026 | Día cerrado real, especialidad sin duplicar, dirección del sitio en el alta |

---

## 6. Actualización del 29/11 (sesión posterior)

Revisión de este informe contra el código, con las suites corridas de nuevo. Lo que cambió después de escribirlo:

- **El aviso del día cerrado ya no dice siempre «sábados» también en el backend.** El arreglo del 1.38 solo cubría el frontend; `Schedule.java` conservaba un mensaje fijo de sábado para cualquier día cerrado. Ahora nombra el día real y hay prueba que lo fija para lunes, miércoles y domingo.
- **El sembrador de citas de demostración respeta el horario de la clínica.** Antes reservaba por desplazamiento fijo desde el lunes, así que una clínica cerrada un miércoles recibía igualmente citas ese día. Ahora lee el horario de la clínica y omite los turnos que no cubre; Villadent sigue sembrando 51 citas.
- **`CP-RF01-02` vuelve a pasar.** El caso seguía siendo válido —el plan pide un odontólogo sin agenda *el día seleccionado*—, pero la prueba lo modelaba como un odontólogo sin ninguna agenda, estado que el 1.35 eliminó al heredar el horario de la clínica. La prueba ahora crea el odontólogo con una sola ventana en otro día abierto. No hubo cambio de requisitos.
- **`DemoAppointmentSeederTest` dejó de fallar por la tarde.** Comparaba la fecha en UTC contra la fecha en la zona de la clínica, así que fallaba todos los días entre las 19:00 y las 23:59 hora de Bogotá.

Lo que **no** cambió, y conviene dejar sentado:

- **El relleno de los horarios de los odontólogos que ya existían sigue sin estar en el código, a propósito.** La migración V18 dispone que corregir esas filas «es una decisión de negocio, no una limpieza», así que una migración que las rellene reabriría esa decisión. En una base nueva no hace falta porque el odontólogo hereda el horario al crearse; en una base existente hay que decidirlo clínica por clínica.

### Faltantes de la sección 3 que también quedaron resueltos

- **El dominio de plataforma ya no está fijado en el frontend.** El backend publica sus dominios en `GET /api/v1/public/platform`, y el frontend los carga una vez al arrancar, antes de la primera petición; si esa carga falla, conserva los valores anteriores como respaldo. El endpoint se exime de resolución de inquilino en `TenantResolutionFilter`, con el mismo mecanismo que ya eximía al webhook de WhatsApp.
- **El alta de una clínica siempre dice dónde entrar.** Cuando el host no permite reescribir la etiqueta (`localhost` pelado, una dirección IP), el aviso nombra el identificador de la clínica en lugar de quedarse sin dirección.
- **La tarjeta y el diálogo del odontólogo aplican la misma regla**: la descripción solo se imprime cuando dice algo distinto de la especialidad.
- **El teléfono se publica como enlace `tel:`**, y una clínica sin WhatsApp conserva ese enlace de contacto, sin dejar un enlace vacío a `wa.me`.

### Para quien revise

- `shared/tenancy/TenantResolutionFilter.java` pasa a ser el **tercer archivo de carril compartido** intervenido, junto a `SecurityConfig` y `DemoDataSeeder`. El cambio es una constante y una cláusula en `shouldNotFilter`, con prueba de integración que lo cubre.
- **El plan de pruebas no tiene caso para `/api/v1/public/platform`**: es un endpoint interno que sostiene RF14 y sus pruebas usan `DisplayName` descriptivo. Conviene que QA lo refleje en la sección 12.

### El alta de citas valida contra la jornada (`CP-RF07-04`)

El plan no tenía caso para rechazar una cita cuya hora quedara fuera de la jornada, así que se agregó `CP-RF07-04` (nivel `U, I`, versión 1.41) y, por separado, su código y su mensaje exactos (versión 1.42). La escritura valida ahora contra la misma disponibilidad efectiva que la lectura, extraída a `EffectiveAvailability`, así que el alta pública, la manual y las reprogramaciones no pueden volver a discrepar con lo que se ofrece. El rechazo responde `OUTSIDE_CLINIC_HOURS` con un aviso que nombra el día y la jornada real de la clínica; un horario realmente ocupado conserva `SLOT_TAKEN`.

Los dos huecos que quedaron abiertos se cerraron después con su propio caso: la **reprogramación** a una hora fuera de jornada (`CP-RF06-07`, versión 1.43) ya no informa que el horario está ocupado, y la cita en un **día que la clínica no abre** (`CP-RF07-05`, versión 1.44) tiene código y aviso propios (`CLINIC_CLOSED`), con la misma frase que el selector muestra al paciente.

### Verificación al cierre

| Suite | Resultado |
|---|---|
| Backend (`./gradlew test`) | 512 pruebas, 0 fallos, 0 errores |
| Extremo a extremo, flujos tocados (`CP-RF01-01/02`, `CP-RF06-03/05`, `CP-RF07-01/02`, `CP-RF08-01/03`) | 8 pasadas, con los tres rechazos ya en su sitio |
| Extremo a extremo completo (`e2e/run.sh`) | 30 pasadas, 0 fallidas, 6 omitidas (corrida previa a `CP-RF07-04`) |
| Extremo a extremo WebKit (`e2e/webkit.sh`) | 2 pasadas (corrida previa a `CP-RF07-04`) |
| Frontend (Vitest) | 72 archivos, 712 pruebas, 0 fallos |



