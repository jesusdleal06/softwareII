# AgendaPro

[![CI](https://github.com/josuerangel2005/AgendaPro/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/josuerangel2005/AgendaPro/actions/workflows/ci.yml)

AgendaPro es una plataforma SaaS multiclínica de agendamiento odontológico y recordatorios por WhatsApp. Centro Odontológico Villadent es la [primera clínica](Desarrollo/backend/src/main/resources/db/migration/V10__clinics.sql), no el producto completo. El proyecto se desarrolla en Ingeniería de Software II, Universidad de Pamplona.

## Integrantes y Roles

| Nombre                              | Código     | Rol en el Proyecto                                                                                               |
| ----------------------------------- | ---------- | ---------------------------------------------------------------------------------------------------------------- |
| **Rangel Martínez Yenderson Josué** | 1127045112 | **Frontend & Backend Developer** - Arquitectura, API Spring Boot, modelo de datos y lógica de agenda             |
| **Becerra Bonilla Diego Andrés**    | 1127046551 | **Líder Técnico & UI/UX** - Interfaz Angular, experiencia de paciente (3 pasos) y prototipos RAD                 |
| **Leal Espinel Jesús David**        | 1094047490 | **DevOps, QA & Gestión de Configuración** - Despliegue (Vercel/AWS), pruebas funcionales y documentación |

**Docente:** Fanny Casadiego Chiquillo  
**Programa:** Ingeniería de Sistemas - Facultad de Ingenierías y Arquitectura  
**Sede:** Villa del Rosario - 2026

## Producto

- Los pacientes consultan disponibilidad y reservan sin iniciar sesión. Gestionan su cita mediante un enlace personal recibido por WhatsApp.
- El personal inicia sesión como auxiliar u odontólogo; el administrador de plataforma gestiona las clínicas. Véanse los [roles y endpoints](Desarrollo/backend/README.md).
- Cada clínica usa `{slug}.{dominio-de-plataforma}` o un dominio propio verificado. La API publica el dominio configurado en `APP_PLATFORM_DOMAIN` mediante [`GET /api/v1/public/platform`](Desarrollo/backend/src/main/java/co/edu/unipamplona/villadent/modules/clinics/infrastructure/web/PublicPlatformController.java). Véase la [guía de dominios](Desarrollo/docs/despliegue-dns.md).

## Clientes

- **Primera clínica:** Centro Odontológico Villadent (Villa del Rosario): auxiliares y odontólogos que operan la agenda.
- **Pacientes:** reservan y gestionan su cita sin cuenta.
- **Cliente académico:** Universidad de Pamplona, Ingeniería de Software II.

## Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| [Desarrollo/frontend](Desarrollo/frontend/README.md) | Angular, pnpm y Vitest. |
| [Desarrollo/backend](Desarrollo/backend/README.md) | API Spring Boot con arquitectura hexagonal, PostgreSQL con RLS y migraciones Flyway. |
| [Desarrollo/e2e](Desarrollo/e2e/README.md) | Pruebas de extremo a extremo con Playwright. |
| [Actividades](Actividades/README.md) y [Documentación](Documentacion/README.md) | Entregas académicas y documentación técnica. |

## Integración y despliegue continuo

- [CI](.github/workflows/ci.yml) ejecuta Backend, Frontend y E2E en los PR y en los pushes a `main`.
- Tras una CI exitosa de un push a `main`, [CD](.github/workflows/deploy.yml) despliega el frontend en Vercel y publica la imagen ARM64 del API en GHCR. [Vercel](Desarrollo/frontend/vercel.json) reenvía las solicitudes a `/api`.
- La [plantilla de AWS](Desarrollo/deploy/aws/agendapro-free-tier.yaml) define una EC2 `t4g.small` para el Free plan en `us-east-2`. En esa VM, el [Compose de producción](Desarrollo/deploy/docker-compose.prod.yml) ejecuta el API, PostgreSQL y Caddy. El temporizador `agendapro-auto-deploy` consulta el registro cada cinco minutos; valida la salud, ejecuta la prueba de humo cuando está configurada y revierte la imagen del API si falla y hay una versión anterior.

Véanse la [guía del pipeline](Desarrollo/docs/pipeline-ci-cd.md) y la [guía de AWS](Desarrollo/deploy/aws/README.md).

## Flujo de trabajo

`main` es la única rama de integración. Los cambios entran por PR con Backend, Frontend y E2E en verde, según el [flujo Git](CLAUDE.md#git-workflow) y la [configuración de protección de rama](Desarrollo/docs/pipeline-ci-cd.md#configuración-única-del-propietario).
