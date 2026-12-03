#!/usr/bin/env bash
set -euo pipefail

export APP_DIR="${APP_DIR:-/opt/agendapro}"
[[ -f "$APP_DIR/.env" ]] || exit 0
cd "$APP_DIR"

# Read literal Compose settings without executing the environment file.
env_value() {
  grep -E "^$1=" .env | tail -n 1 | cut -d= -f2- || true
}

image=$(env_value API_IMAGE)
domain=$(env_value API_DOMAIN)
[[ -n $image && -n $domain ]] || exit 0

mkdir -p state
exec 9>state/auto-deploy.lock
flock -n -E 75 9 || {
  status=$?
  if [[ $status == 75 ]]; then exit 0; fi
  exit "$status"
}

docker pull "$image:latest" > /dev/null
revision=$(docker image inspect --format '{{index .Config.Labels "org.opencontainers.image.revision"}}' "$image:latest")
tag="sha-${revision:0:7}"
if (( ${#revision} < 7 )) || [[ $revision == '<no value>' || ! $tag =~ ^[A-Za-z0-9._-]+$ ]]; then
  printf 'Missing or invalid revision label on %s:latest.\n' "$image" >&2
  exit 1
fi

if [[ $tag == "$(cat state/current_tag 2>/dev/null || true)" ]]; then
  exit 0
fi
if [[ $tag == "$(cat state/failed_tag 2>/dev/null || true)" ]]; then
  printf 'Skipping failed tag %s; remove state/failed_tag to retry.\n' "$tag"
  exit 0
fi

if ! ./deploy.sh "$tag"; then
  printf '%s\n' "$tag" > state/failed_tag
  exit 1
fi

smoke_api=$(env_value SMOKE_API_URL)
smoke_front=$(env_value SMOKE_FRONT_URL)
if [[ -n $smoke_api && -n $smoke_front ]] &&
  ! ./smoke-test.sh "$smoke_api" "$smoke_front" "$APP_DIR/state/smoke-report.txt"; then
  if ! ./deploy.sh --rollback; then
    printf 'Smoke failed for %s and rollback did not complete.\n' "$tag" >&2
  fi
  printf '%s\n' "$tag" > state/failed_tag
  exit 1
fi

rm -f state/failed_tag
if ! docker image prune -f; then
  printf 'Deployment succeeded, but dangling images could not be pruned.\n' >&2
fi
