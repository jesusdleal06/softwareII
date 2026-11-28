-- Test database roles. Testcontainers runs this script as the container
-- superuser on a fresh database, so the roles are created once and the
-- application DataSource can connect as agendapro_app with row level security
-- really enforced (the container user owns the tables, and FORCE keeps the
-- policies applied even for the owner).
--
-- Keep these passwords in sync with TestcontainersConfiguration.

CREATE ROLE agendapro_app LOGIN PASSWORD 'test-app-password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
CREATE ROLE agendapro_platform LOGIN PASSWORD 'test-platform-password'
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
