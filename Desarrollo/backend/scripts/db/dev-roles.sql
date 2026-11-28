-- Local development only. The compose postgres mounts this file as an init
-- script, so `docker compose up` on a fresh volume creates the two runtime
-- roles with development passwords. Init scripts run only when the data volume
-- is empty: after pulling this change run `docker compose down -v` once.
--
-- Production and any shared database use scripts/db/create-roles.sql instead,
-- which takes the passwords from psql variables.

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

ALTER ROLE agendapro_app WITH LOGIN PASSWORD 'dev-app-password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
ALTER ROLE agendapro_platform WITH LOGIN PASSWORD 'dev-platform-password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION BYPASSRLS;

GRANT USAGE ON SCHEMA public TO agendapro_app, agendapro_platform;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public
    TO agendapro_app, agendapro_platform;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public
    TO agendapro_app, agendapro_platform;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO agendapro_app, agendapro_platform;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO agendapro_app, agendapro_platform;
