#!/usr/bin/env bash
#
# Regenerates /opt/agendapro/api.env from Doppler, the source of truth for the
# API secrets (project agendapro, config prd). deploy.sh runs it before every
# deploy; it can also be run by hand after changing a secret.
#
# It never breaks a deploy: without a token it does nothing, and when Doppler
# fails or answers something that is not a valid api.env it keeps the current
# file. A changed file is backed up as api.env.bak-<timestamp> first.
#
# The read-only service token lives in state/doppler-token (mode 0600) and is
# passed to the CLI through the environment, never on the command line.
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/agendapro}"
API_ENV_FILE="$APP_DIR/api.env"
TOKEN_FILE="$APP_DIR/state/doppler-token"
DOPPLER_BIN="${DOPPLER_BIN:-doppler}"
# A variable every valid api.env sets; its absence means a wrong config or project.
REQUIRED_KEY="SPRING_PROFILES_ACTIVE"

if [ ! -s "$TOKEN_FILE" ]; then
	printf 'Doppler is not configured (%s missing); keeping api.env.\n' "$TOKEN_FILE"
	exit 0
fi

umask 077
candidate="$(mktemp "$API_ENV_FILE.XXXXXX")"
trap 'rm -f -- "$candidate"' EXIT

if ! DOPPLER_TOKEN="$(tr -d '[:space:]' < "$TOKEN_FILE")" \
	"$DOPPLER_BIN" secrets download --no-file --format docker > "$candidate"; then
	printf 'WARNING: could not download the secrets from Doppler; keeping api.env.\n' >&2
	exit 0
fi

if ! grep -q "^${REQUIRED_KEY}=" "$candidate"; then
	printf 'WARNING: Doppler answered without %s; keeping api.env.\n' "$REQUIRED_KEY" >&2
	exit 0
fi

if [ -f "$API_ENV_FILE" ] && cmp -s "$candidate" "$API_ENV_FILE"; then
	printf 'api.env is already up to date with Doppler.\n'
	exit 0
fi

if [ -f "$API_ENV_FILE" ]; then
	cp -p "$API_ENV_FILE" "$API_ENV_FILE.bak-$(date -u +%Y%m%dT%H%M%SZ)"
fi
chmod 600 "$candidate"
mv -f "$candidate" "$API_ENV_FILE"
printf 'api.env updated from Doppler.\n'
