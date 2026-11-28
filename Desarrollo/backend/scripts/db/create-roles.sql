-- Creates the two runtime database roles of the multi-tenant model (spec 7).
--
-- Run it once per database, as the database owner, before starting the
-- application:
--
--   psql "$DATABASE_URL" \
--     -v app_password='...' \
--     -v platform_password='...' \
--     -f scripts/db/create-roles.sql
--
-- agendapro_app is the connection the application uses. It cannot bypass row
-- level security, so every clinic table is filtered by app.clinic_id.
-- agendapro_platform bypasses RLS and is used only by platform processes
-- (platform login, per-IP verification counters, manage links, scheduler).
--
-- The script is idempotent: run it again to rotate passwords or to reapply the
-- grants after new migrations.
--
-- Owner requirements:
--   * A superuser can run it as-is.
--   * A non-superuser owner must have CREATEROLE and BYPASSRLS (for example
--     `CREATE ROLE deployer LOGIN CREATEROLE BYPASSRLS`). PostgreSQL only lets a
--     role change an attribute it holds itself, so this script never touches
--     SUPERUSER/CREATEDB/REPLICATION when the owner is not a superuser.
--   * Managed PostgreSQL (Neon, RDS, ...): if the owner cannot be given
--     BYPASSRLS, run this script as a role that has it (the provider console or
--     support can grant it), otherwise agendapro_platform would silently stop
--     bypassing RLS and the platform endpoints would return nothing. The script
--     fails with an explicit message instead of granting a broken platform role.

-- The owner must be able to grant BYPASSRLS to agendapro_platform.
DO $$
BEGIN
    IF current_setting('is_superuser') <> 'on'
            AND NOT (SELECT rolbypassrls FROM pg_roles WHERE rolname = current_user) THEN
        RAISE EXCEPTION
            'The database owner must have BYPASSRLS (and CREATEROLE) to run create-roles.sql. '
            'On Neon ask the provider to grant BYPASSRLS to the owner, or run the script as a role that has it.';
    END IF;
END
$$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'agendapro_app') THEN
        EXECUTE 'CREATE ROLE agendapro_app';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'agendapro_platform') THEN
        EXECUTE 'CREATE ROLE agendapro_platform';
    END IF;
END
$$;

-- A superuser may set every attribute. A non-superuser owner may only set the
-- attributes it holds, so the non-superuser branch omits SUPERUSER/CREATEDB/
-- REPLICATION: a freshly created role already has NOSUPERUSER NOCREATEDB
-- NOREPLICATION, and touching them would fail with "permission denied".
SELECT current_setting('is_superuser') AS is_super \gset

\if :is_super
ALTER ROLE agendapro_app WITH LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
ALTER ROLE agendapro_platform WITH LOGIN PASSWORD :'platform_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION BYPASSRLS;
\else
ALTER ROLE agendapro_app WITH LOGIN PASSWORD :'app_password'
    NOCREATEROLE NOBYPASSRLS;
ALTER ROLE agendapro_platform WITH LOGIN PASSWORD :'platform_password'
    NOCREATEROLE BYPASSRLS;
\endif

GRANT USAGE ON SCHEMA public TO agendapro_app, agendapro_platform;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public
    TO agendapro_app, agendapro_platform;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public
    TO agendapro_app, agendapro_platform;

-- Flyway creates the schema as the owner; these defaults keep both roles able
-- to read and write the tables and sequences it creates later.
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO agendapro_app, agendapro_platform;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO agendapro_app, agendapro_platform;

-- The application role must never write the migration ledger or the role
-- catalog: both are owned by the migration/owner path. It keeps SELECT so the
-- role can still introspect them. Guarded because a fresh database may run this
-- script before Flyway has created them.
DO $$
BEGIN
    IF to_regclass('public.flyway_schema_history') IS NOT NULL THEN
        EXECUTE 'REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM agendapro_app';
    END IF;
    IF to_regclass('public.roles') IS NOT NULL THEN
        EXECUTE 'REVOKE INSERT, UPDATE, DELETE ON public.roles FROM agendapro_app';
    END IF;
END
$$;
