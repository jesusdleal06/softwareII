#!/usr/bin/env bash
#
# Daily logical backup of the production PostgreSQL database.
#
# bootstrap-vm.sh installs a systemd timer that runs this script every day at
# 03:15 UTC. The deploy workflow copies it to /opt/agendapro/backup-db.sh.
#
# Dumps are written to /opt/agendapro/backups as custom-format files
# (pg_dump -Fc) and files older than KEEP_DAYS (default 7) are deleted. The
# off-VM copy is a documented manual step; see Desarrollo/docs/pipeline-ci-cd.md
# for the restore command.
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/agendapro}"
BACKUP_DIR="${BACKUP_DIR:-$APP_DIR/backups}"
KEEP_DAYS="${KEEP_DAYS:-7}"
COMPOSE_FILE="$APP_DIR/docker-compose.prod.yml"
ENV_FILE="$APP_DIR/.env"
DB_ENV_FILE="${DB_ENV_FILE:-$APP_DIR/db.env}"

umask 077
mkdir -p "$BACKUP_DIR"

if [ ! -f "$COMPOSE_FILE" ] || [ ! -f "$ENV_FILE" ] || [ ! -f "$DB_ENV_FILE" ]; then
	printf 'Compose or environment files are missing; backup skipped.\n' >&2
	exit 0
fi

if ! docker compose -f "$COMPOSE_FILE" \
		--env-file "$ENV_FILE" \
		--env-file "$DB_ENV_FILE" \
		ps --status running --services 2>/dev/null | grep -qx db; then
	printf 'Database service is not running; backup skipped.\n' >&2
	exit 0
fi

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
file="$BACKUP_DIR/db-$stamp.dump"

# The variables expand inside the db container, not on the VM host.
# shellcheck disable=SC2016
docker compose -f "$COMPOSE_FILE" \
	--env-file "$ENV_FILE" \
	--env-file "$DB_ENV_FILE" \
	exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$file"

chmod 600 "$file"
find "$BACKUP_DIR" -type f -name 'db-*.dump' -mtime "+$((KEEP_DAYS - 1))" -delete
printf 'Backup written to %s\n' "$file"
