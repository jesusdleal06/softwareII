#!/usr/bin/env bash
#
# First-start initialization for the production PostgreSQL container.
#
# The official postgres image runs every /docker-entrypoint-initdb.d/*.sh only
# when the data volume is empty. It creates the two runtime roles the backend
# expects, mirroring Desarrollo/backend/scripts/db/dev-roles.sql:
#
#   agendapro_app       NOBYPASSRLS  the application connection (RLS applies)
#   agendapro_platform  BYPASSRLS    platform/administration connection
#   $POSTGRES_USER                  schema owner; Flyway migrates with it
#
# Passwords come from /opt/agendapro/db.env:
#   POSTGRES_PASSWORD, APP_DB_PASSWORD, PLATFORM_DB_PASSWORD
#
# The script is idempotent: running it against an existing database rotates the
# role passwords and reapplies the grants.
set -euo pipefail

: "${POSTGRES_DB:?POSTGRES_DB is required}"
: "${POSTGRES_USER:?POSTGRES_USER is required}"
: "${APP_DB_PASSWORD:?APP_DB_PASSWORD is required}"
: "${PLATFORM_DB_PASSWORD:?PLATFORM_DB_PASSWORD is required}"

psql -v ON_ERROR_STOP=1 \
	--username "$POSTGRES_USER" \
	--dbname "$POSTGRES_DB" \
	-v app_password="$APP_DB_PASSWORD" \
	-v platform_password="$PLATFORM_DB_PASSWORD" <<'EOSQL'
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

-- The application role must not write the migration ledger or the role
-- catalog. Guarded because a fresh database runs this before Flyway creates
-- the tables; re-running the script after the first migration applies the
-- revoke.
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
EOSQL
