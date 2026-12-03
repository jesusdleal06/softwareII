#!/usr/bin/env bash
#
# Idempotent deployment for the Villadent AgendaPro API on the production VM
# (Oracle Cloud Always Free, Ampere A1 / aarch64).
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
DEFAULT_IMAGE="ghcr.io/jesusdleal06/softwareii/api"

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

# Logical snapshot before the tag switch. Best effort: the first deployment has
# no running database yet, and a failed snapshot must not block a deploy (the
# workflow still fails closed if the new image is unhealthy). Keeps 7 days.
snapshot_db() {
	local tag="$1" stamp file
	if ! compose ps --status running --services 2>/dev/null | grep -qx db; then
		printf 'Database service is not running; skipping the pre-deploy snapshot.\n' >&2
		return 0
	fi
	mkdir -p "$BACKUP_DIR"
	stamp="$(date -u +%Y%m%dT%H%M%SZ)"
	file="$BACKUP_DIR/db-${tag}-${stamp}.dump"
	# The variables expand inside the db container, not on the VM host.
	# shellcheck disable=SC2016
	if compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$file"; then
		chmod 600 "$file"
		printf 'Database snapshot written to %s\n' "$file"
		find "$BACKUP_DIR" -type f -name 'db-*.dump' -mtime +6 -delete
	else
		rm -f "$file"
		printf 'Warning: could not snapshot the database before %s; continuing.\n' "$tag" >&2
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

deploy_tag() {
	local tag="$1"
	snapshot_db "$tag"
	set_tag "$tag"
	docker pull "${IMAGE}:${tag}"
	compose up -d --remove-orphans
	wait_healthy
}

CURRENT=""
if [ -s "$CURRENT_TAG_FILE" ]; then
	CURRENT="$(cat "$CURRENT_TAG_FILE")"
fi

printf 'Deploying %s:%s\n' "$IMAGE" "$TAG"
if deploy_tag "$TAG"; then
	if [ -n "$CURRENT" ] && [ "$CURRENT" != "$TAG" ]; then
		printf '%s\n' "$CURRENT" > "$PREVIOUS_TAG_FILE"
	fi
	printf '%s\n' "$TAG" > "$CURRENT_TAG_FILE"
	printf 'Deployment of %s is healthy.\n' "$TAG"
	exit 0
fi

printf 'Deployment of %s failed its health check.\n' "$TAG" >&2
if [ -n "$CURRENT" ] && [ "$CURRENT" != "$TAG" ]; then
	printf 'Rolling back the API image to %s (the database is left untouched).\n' "$CURRENT" >&2
	if deploy_tag "$CURRENT"; then
		printf '%s\n' "$CURRENT" > "$CURRENT_TAG_FILE"
		printf 'Rollback to %s is healthy.\n' "$CURRENT" >&2
	fi
fi
exit 1
