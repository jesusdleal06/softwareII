#!/usr/bin/env bash
#
# Idempotent deployment for the Villadent AgendaPro API on the production VM
# (AWS Free plan, EC2 t4g.small / arm64).
#
#   ./deploy.sh <tag>        deploy the given image tag
#   ./deploy.sh --rollback   deploy the previously healthy tag
#
# It keeps the previous healthy tag in state/previous_tag, takes a logical
# database snapshot, pulls the image, brings the stack up, waits for the API
# health endpoint (Flyway migrations run at startup) and rolls back the API
# image tag automatically when the new tag never becomes healthy.
#
# The rollback restores ONLY the previous API tag. It never drops or restores
# the database: Flyway migrations are forward-only and the pre-deploy dump is
# the manual recovery path (see Desarrollo/docs/pipeline-ci-cd.md).
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/agendapro}"
COMPOSE_FILE="$APP_DIR/docker-compose.prod.yml"
ENV_FILE="$APP_DIR/.env"
DB_ENV_FILE="${DB_ENV_FILE:-$APP_DIR/db.env}"
BACKUP_DIR="${BACKUP_DIR:-$APP_DIR/backups}"
STATE_DIR="$APP_DIR/state"
CURRENT_TAG_FILE="$STATE_DIR/current_tag"
PREVIOUS_TAG_FILE="$STATE_DIR/previous_tag"
HEALTH_URL="${HEALTH_URL:-http://127.0.0.1:8080/actuator/health}"
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-240}"
# always (default): pull the tag from the registry. never: use an image already
# present on the VM (for example one built on it before the registry has it).
DEPLOY_PULL="${DEPLOY_PULL:-always}"
DEFAULT_IMAGE="ghcr.io/josuerangel2005/agendapro/api"

usage() {
	printf 'Usage: %s <tag> | --rollback\n' "$0" >&2
}

if [ ! -d "$APP_DIR" ]; then
	printf 'Application directory not found: %s\n' "$APP_DIR" >&2
	exit 1
fi

mkdir -p "$STATE_DIR"
cd "$APP_DIR"

if [ ! -f "$COMPOSE_FILE" ]; then
	printf 'Compose file not found: %s\n' "$COMPOSE_FILE" >&2
	exit 1
fi

if [ ! -f "$ENV_FILE" ]; then
	printf 'Environment file not found: %s (run bootstrap-vm.sh first)\n' "$ENV_FILE" >&2
	exit 1
fi

if [ ! -f "$DB_ENV_FILE" ]; then
	printf 'Database environment file not found: %s (run bootstrap-vm.sh first)\n' "$DB_ENV_FILE" >&2
	exit 1
fi

TAG=""
MODE="${1:-}"
case "$MODE" in
	--rollback)
		if [ ! -s "$PREVIOUS_TAG_FILE" ]; then
			printf 'No previous tag recorded; nothing to roll back to.\n' >&2
			exit 1
		fi
		TAG="$(cat "$PREVIOUS_TAG_FILE")"
		;;
	"" | --help | -h)
		usage
		exit 2
		;;
	*)
		TAG="$MODE"
		;;
esac

if ! printf '%s' "$TAG" | grep -Eq '^[A-Za-z0-9._-]+$'; then
	printf 'Invalid image tag: %s\n' "$TAG" >&2
	exit 1
fi

IMAGE="$(grep -E '^API_IMAGE=' "$ENV_FILE" 2>/dev/null | tail -n 1 | cut -d= -f2- || true)"
IMAGE="${IMAGE:-$DEFAULT_IMAGE}"

compose() {
	docker compose -f "$COMPOSE_FILE" \
		--env-file "$ENV_FILE" \
		--env-file "$DB_ENV_FILE" \
		"$@"
}

# Replace the API_TAG line while keeping the rest of .env (API_IMAGE,
# API_DOMAIN) untouched.
set_tag() {
	local tag="$1"
	if grep -q '^API_TAG=' "$ENV_FILE"; then
		sed -i "s|^API_TAG=.*|API_TAG=${tag}|" "$ENV_FILE"
	else
		printf 'API_TAG=%s\n' "$tag" >> "$ENV_FILE"
	fi
}

# Keep seven days of snapshots. A first deploy has no running database.
snapshot_db() {
	local tag="$1" stamp file running
	running="$(API_TAG="$tag" compose ps --status running --services)" || return 1
	if ! grep -qx db <<< "$running"; then
		printf 'Database service is not running; skipping the pre-deploy snapshot.\n' >&2
		return 0
	fi
	mkdir -p "$BACKUP_DIR" || return 1
	stamp="$(date -u +%Y%m%dT%H%M%SZ)" || return 1
	file="$BACKUP_DIR/db-${tag}-${stamp}.dump"
	# The variables expand inside the db container, not on the VM host.
	# shellcheck disable=SC2016
	if API_TAG="$tag" compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$file"; then
		chmod 600 "$file" || return 1
		printf 'Database snapshot written to %s\n' "$file"
		find "$BACKUP_DIR" -type f -name 'db-*.dump' -mtime +6 -delete || return 1
	else
		rm -f "$file" || return 1
		printf 'Could not snapshot the database before %s; aborting.\n' "$tag" >&2
		return 1
	fi
}

wait_healthy() {
	local deadline=$((SECONDS + HEALTH_TIMEOUT))
	while [ "$SECONDS" -lt "$deadline" ]; do
		if curl -fsS "$HEALTH_URL" > /dev/null 2>&1; then
			return 0
		fi
		sleep 5
	done
	return 1
}

revoke_after_migration() {
	# shellcheck disable=SC2016
	compose exec -T db sh -c 'exec psql -X -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<'SQL'
BEGIN;
REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM agendapro_app;
REVOKE INSERT, UPDATE, DELETE ON public.roles FROM agendapro_app;
COMMIT;
SQL
}

deploy_tag() {
	local tag="$1" snapshot="${2:-snapshot}" container running_image
	# A rollback restores a known-good image after a failed deploy; it must not
	# be aborted by a second snapshot (one was already taken before the switch).
	if [ "$snapshot" = snapshot ]; then
		snapshot_db "$tag" || return 1
	fi
	if [ "$DEPLOY_PULL" = never ]; then
		docker image inspect "${IMAGE}:${tag}" > /dev/null || return 1
	else
		docker pull "${IMAGE}:${tag}" || return 1
	fi
	set_tag "$tag" || return 1
	tag_switched=true
	# api.env comes from Doppler when the VM has a token; the script keeps the
	# current file whenever Doppler is unreachable, so it never blocks a deploy.
	if [ -x "$APP_DIR/sync-secrets.sh" ]; then
		"$APP_DIR/sync-secrets.sh" || return 1
	fi
	compose up -d --remove-orphans || return 1
	wait_healthy || return 1
	container="$(compose ps --status running -q api)" || return 1
	[ -n "$container" ] || return 1
	running_image="$(docker inspect --format '{{.Config.Image}}' "$container")" || return 1
	if [ "$running_image" != "${IMAGE}:${tag}" ]; then
		printf 'Expected %s:%s, but the running API uses %s.\n' "$IMAGE" "$tag" "$running_image" >&2
		return 1
	fi
	revoke_after_migration || return 1
}

CURRENT=""
if [ -s "$CURRENT_TAG_FILE" ]; then
	CURRENT="$(cat "$CURRENT_TAG_FILE")"
fi

tag_switched=false
printf 'Deploying %s:%s\n' "$IMAGE" "$TAG"
if deploy_tag "$TAG"; then
	if [ -n "$CURRENT" ] && [ "$CURRENT" != "$TAG" ]; then
		printf '%s\n' "$CURRENT" > "$PREVIOUS_TAG_FILE"
	fi
	printf '%s\n' "$TAG" > "$CURRENT_TAG_FILE"
	printf 'Deployment of %s is healthy.\n' "$TAG"
	exit 0
fi

printf 'Deployment of %s failed.\n' "$TAG" >&2
if "$tag_switched" && [ -n "$CURRENT" ] && [ "$CURRENT" != "$TAG" ]; then
	printf 'Rolling back the API image to %s (the database is left untouched).\n' "$CURRENT" >&2
	if deploy_tag "$CURRENT" no-snapshot; then
		printf '%s\n' "$CURRENT" > "$CURRENT_TAG_FILE"
		printf 'Rollback to %s is healthy.\n' "$CURRENT" >&2
	fi
fi
exit 1
