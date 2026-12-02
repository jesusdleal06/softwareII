# App

Codigo fuente de la aplicacion.

- `backend/` - API / servicios
- `frontend/` - interfaz de usuario
- `scripts/` - scripts de automatizacion y utilidades

## Documentacion

- `docs/despliegue-dns.md` - dominios: comodin de la plataforma, dominio propio de cada clinica, registros DNS, cuando se acepta un dominio y como comprobarlo.
- `docs/saas-multi-tenant-spec.md` - especificacion multi-clinica (la seccion 7 cubre la infraestructura).

## Entorno local con hosts de clinica

El frontend deduce la clinica del nombre del host, asi que en local se trabaja con
`*.localhost`: `villadent.localhost:4200` y `demo.localhost:4200` sirven cada una su
sitio, y `admin.localhost:4200` es el host de administracion de la plataforma (no tiene
clinica y por eso no pide ninguna).

1. Base de datos: `cd backend && docker compose up -d postgres`. La primera vez, el
   volumen vacio crea los roles de desarrollo con `scripts/db/dev-roles.sql`; si el
   volumen ya existia de antes, ejecuta ese mismo archivo a mano una vez o el arranque
   fallara con `Unable to determine Dialect without JDBC metadata`.
2. Backend, con la cuenta de plataforma si quieres administrar clinicas (se crea al
   arrancar y solo inicia sesion en el host de administracion):

   ```bash
   cd backend
   export SPRING_PROFILES_ACTIVE=demo
   export APP_DEMO_CLINIC_SLUGS=demo,villadent
   export BOOTSTRAP_PLATFORM_EMAIL='plataforma@agendapro.co'
   export BOOTSTRAP_PLATFORM_PASSWORD='<una contrasena fuerte>'
   ./gradlew bootRun
   ```

   **CORS en local**: el backend acepta `http://localhost:*`, `http://127.0.0.1:*`,
   `https://<dominio de plataforma>`, `https://*.<dominio>` y los dominios propios ya
   verificados. Un host de clinica en local solo se acepta si el dominio de plataforma
   es a su vez un dominio de bucle, asi que exporta tambien:

   ```bash
   export APP_PLATFORM_DOMAIN=localhost
   ```

   Sin eso, el navegador recibe `403 Invalid CORS request` al iniciar sesion desde
   `villadent.localhost:4200` o `admin.localhost:4200`, y la pantalla lo presenta como
   «Correo o contraseña incorrectos». En produccion no hace falta: ahi el dominio es real
   y los origenes se aceptan por `https`.

3. Frontend: `cd frontend && pnpm start -- --host 0.0.0.0`, para que el servidor atienda
   tambien las peticiones dirigidas a `*.localhost` y no solo a `localhost`.
4. Personal de ejemplo en cada clinica: `ana@villadent.co` (auxiliar) y
   `laura@villadent.co` (odontologa), contrasena `villadent2024`. El login es por
   `(clinica, correo)`, asi que la misma cuenta en dos hosts son dos sesiones distintas.
