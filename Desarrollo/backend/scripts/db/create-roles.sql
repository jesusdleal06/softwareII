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

ALTER ROLE agendapro_app WITH LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
ALTER ROLE agendapro_platform WITH LOGIN PASSWORD :'platform_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION BYPASSRLS;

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
