#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
compose=(docker compose -f docker-compose.yml -p "${COMPOSE_PROJECT_NAME:-villadent-e2e}")

cleanup() {
    local status=$?
    trap - EXIT
    "${compose[@]}" down -v || {
        if (( status == 0 )); then
            status=1
        fi
    }
    exit "$status"
}

trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

"${compose[@]}" up -d --build --wait

# The stack serves two clinic sites (S13, CP-RF14-14). Every `*.localhost` name resolves
# to 127.0.0.1 in the browsers Playwright drives and the frontend derives the clinic slug
# from `location.hostname`, so both hosts reach the same dev server and port; the API
# resolves a different clinic for each from the `X-Clinic-Slug` the frontend sends.
E2E_CLINIC_A_HOST="${E2E_CLINIC_A_HOST:-villadent.localhost}" \
E2E_CLINIC_B_HOST="${E2E_CLINIC_B_HOST:-demo.localhost}" \
E2E_BASE_URL="http://localhost:${E2E_WEB_PORT:-4291}" \
E2E_API_URL="http://localhost:${E2E_API_PORT:-8091}" \
E2E_MAILPIT_URL="http://localhost:${E2E_MAILPIT_PORT:-8025}" \
    pnpm --dir ../frontend e2e "$@"
