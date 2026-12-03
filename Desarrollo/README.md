# Desarrollo de AgendaPro

- [Backend](backend/README.md): API, base de datos y datos de demostración.
- [Frontend](frontend/README.md): aplicación Angular y pruebas unitarias.
- [E2E](e2e/README.md): pruebas Playwright con un stack aislado.
- [Despliegue](docs/pipeline-ci-cd.md): CI/CD y operación de la VM.

## Entorno local con hosts de clínica

Desde `Desarrollo/`, inicia el backend con el [Compose de desarrollo](backend/docker-compose.yml):

```bash
(cd backend && APP_PLATFORM_DOMAIN=localhost docker compose up -d)
(cd frontend && pnpm install && pnpm start --host 0.0.0.0)
```

Los hosts locales `villadent.localhost:4200` y `demo.localhost:4200` identifican
las clínicas de demostración. `admin.localhost:4200` sirve la administración de
plataforma; para crear su primera cuenta, consulta el [bootstrap del backend](backend/README.md#inicio-de-sesión-del-administrador-de-plataforma).

`APP_PLATFORM_DOMAIN=localhost` permite los orígenes de clínica locales en CORS.
Si ejecutas el backend fuera de Docker, sigue la [configuración local](backend/README.md#alternativa-la-aplicación-en-tu-máquina).

## Documentación

- [Dominios de plataforma y de clínica](docs/despliegue-dns.md).
- [Especificación multiclínica](docs/saas-multi-tenant-spec.md).
