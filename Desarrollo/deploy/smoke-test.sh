#!/usr/bin/env bash
#
# Non-destructive smoke test for a deployed (or local) Agendapro stack.
#
# Checks only public, read-only endpoints plus rejection paths. It never logs
# in, never writes data and never prints secrets. Every check maps to a test
# case or requirement of the test plan:
#
#   CP-RF14-01  clinic resolution by slug
#   CP-RF14-02  unknown clinic returns 404 clinic_not_found
#   CP-RF14-21  platform host never resolves to a clinic
#   CP-RF09-04  protected endpoint without session returns 401
#   CP-RF02-11  webhook subscription with a wrong token is rejected
#   CP-RNF03-03 CORS rejects unknown origins; frontend sends security headers
#
# Usage:
#   Desarrollo/deploy/smoke-test.sh <api-base> <front-base> <report-path>
#   Desarrollo/deploy/smoke-test.sh --profile deployed \
#       --api https://api.example.com --web https://agendapro.co \
#       --clinic-slug villadent --platform-host agendapro.co \
#       --report /tmp/smoke-2026-12-03.txt
#
# The positional form takes API base, frontend base and report path, in that
# order. The flag form is kept for compatibility.
#
# Options (environment variable in parentheses):
#   --profile local|deployed   Checks to run (SMOKE_PROFILE, default deployed)
#   --api URL                  API base URL, no trailing slash (SMOKE_API)
#   --web URL                  Frontend base URL (SMOKE_WEB)
#   --clinic-slug SLUG         Known clinic slug (SMOKE_CLINIC_SLUG, default villadent)
#   --platform-host HOST       Platform host that must not resolve a clinic
#                              (SMOKE_PLATFORM_HOST, default from /public/platform)
#   --webhook-token TOKEN      Correct webhook verify token; the wrong-token
#                              check always runs (SMOKE_WEBHOOK_TOKEN)
#   --report PATH              Write a timestamped report to PATH (required)
#   -h, --help                 Show this help
#
# In local profile the checks that depend on the production frontend build or
# on production host rules are reported as SKIP:
#   - security headers (the Angular dev server does not send vercel.json headers)
#   - HTTPS redirect (local stack is plain HTTP)
#   - platform host has no clinic (the dev default clinic answers every host)
#
# Exit status: 0 when every executed check passes, 1 otherwise.

set -euo pipefail

PROFILE="${SMOKE_PROFILE:-deployed}"
API="${SMOKE_API:-}"
WEB="${SMOKE_WEB:-}"
CLINIC_SLUG="${SMOKE_CLINIC_SLUG:-villadent}"
PLATFORM_HOST="${SMOKE_PLATFORM_HOST:-}"
WEBHOOK_TOKEN="${SMOKE_WEBHOOK_TOKEN:-}"
REPORT=""

usage() {
  sed -n '2,49p' "$0" | sed 's/^# \{0,1\}//'
  exit 0
}

POSITIONAL=()
while [[ $# -gt 0 ]]; do
  case "$1" in
    --profile) PROFILE="${2:-}"; shift 2 ;;
    --api) API="${2:-}"; shift 2 ;;
    --web) WEB="${2:-}"; shift 2 ;;
    --clinic-slug) CLINIC_SLUG="${2:-}"; shift 2 ;;
    --platform-host) PLATFORM_HOST="${2:-}"; shift 2 ;;
    --webhook-token) WEBHOOK_TOKEN="${2:-}"; shift 2 ;;
    --report) REPORT="${2:-}"; shift 2 ;;
    -h|--help) usage ;;
    -*) echo "Unknown option: $1" >&2; exit 2 ;;
    *) POSITIONAL+=("$1"); shift ;;
  esac
done

if [[ ${#POSITIONAL[@]} -gt 0 ]]; then
  if [[ ${#POSITIONAL[@]} -ne 3 ]]; then
    echo "Positional form expects <api-base> <front-base> <report-path>" >&2
    exit 2
  fi
  [[ -n "$API" ]] || API="${POSITIONAL[0]}"
  [[ -n "$WEB" ]] || WEB="${POSITIONAL[1]}"
  [[ -n "$REPORT" ]] || REPORT="${POSITIONAL[2]}"
fi

case "$PROFILE" in
  local|deployed) ;;
  *) echo "Invalid --profile '$PROFILE' (expected local or deployed)" >&2; exit 2 ;;
esac

[[ -n "$API" ]] || { echo "Missing --api URL" >&2; exit 2; }
[[ -n "$WEB" ]] || { echo "Missing --web URL" >&2; exit 2; }
[[ -n "$REPORT" ]] || { echo "Missing --report PATH" >&2; exit 2; }

API="${API%/}"
WEB="${WEB%/}"

command -v curl >/dev/null 2>&1 || { echo "curl is required" >&2; exit 2; }

WORKDIR="$(mktemp -d "${TMPDIR:-/tmp}/agendapro-smoke.XXXXXX")"
trap 'rm -rf "$WORKDIR"' EXIT

PASS=0
FAIL=0
SKIP=0
FAILED_NAMES=()

# http <method> <url> [curl args...] -> writes body to $WORKDIR/body and
# prints the status code. Never uses --fail so 4xx/5xx are observable.
http() {
  local method="$1" url="$2" code; shift 2
  code="$(curl -sS -o "$WORKDIR/body" -w '%{http_code}' \
    --max-time 20 --noproxy '*' -X "$method" "$@" "$url" 2>"$WORKDIR/curl.err")" || code="000"
  printf '%s' "$code"
}

record() {
  local status="$1" name="$2" detail="${3:-}"
  case "$status" in
    PASS) PASS=$((PASS + 1)) ;;
    FAIL) FAIL=$((FAIL + 1)); FAILED_NAMES+=("$name") ;;
    SKIP) SKIP=$((SKIP + 1)) ;;
  esac
  printf '%-4s %-34s %s\n' "$status" "$name" "$detail" | tee -a "$WORKDIR/log"
}

expect_status() {
  local name="$1" expected="$2" method="$3" url="$4"; shift 4
  local code
  code="$(http "$method" "$url" "$@")"
  if [[ "$code" == "$expected" ]]; then
    record PASS "$name" "HTTP $code"
  else
    record FAIL "$name" "expected HTTP $expected, got $code"
  fi
}

expect_body() {
  local name="$1" needle="$2"
  if grep -q -- "$needle" "$WORKDIR/body" 2>/dev/null; then
    record PASS "$name" "body contains '$needle'"
  else
    record FAIL "$name" "body missing '$needle'"
  fi
}

{
  echo "Agendapro smoke test"
  echo "When:    $(date -u '+%Y-%m-%dT%H:%M:%SZ')"
  echo "Profile: $PROFILE"
  echo "API:     $API"
  echo "Web:     $WEB"
  echo "Clinic:  $CLINIC_SLUG"
  echo "Commit:  $(git rev-parse --short HEAD 2>/dev/null || echo unknown)"
  echo "----------------------------------------------------------------"
} | tee "$WORKDIR/log"

# 1. API alive. Public platform endpoint is unauthenticated and read-only.
expect_status "api-alive" 200 GET "$API/api/v1/public/platform"

# 2. Clinic resolution by slug (CP-RF14-01).
expect_status "clinic-known" 200 GET "$API/api/v1/public/clinic" -H "X-Clinic-Slug: $CLINIC_SLUG"
expect_body "clinic-known-name" "\"name\""

# 3. Unknown clinic (CP-RF14-02).
expect_status "clinic-unknown" 404 GET "$API/api/v1/public/clinic" -H "X-Clinic-Slug: smoke-no-existe"
expect_body "clinic-unknown-code" "clinic_not_found"

# 4. Platform host never resolves a clinic (CP-RF14-21).
if [[ "$PROFILE" == "local" ]]; then
  record SKIP "platform-host-no-clinic" "dev default clinic answers every host"
else
  if [[ -z "$PLATFORM_HOST" ]]; then
    code="$(http GET "$API/api/v1/public/platform")"
    PLATFORM_HOST="$(grep -o '"domain"[[:space:]]*:[[:space:]]*"[^"]*"' "$WORKDIR/body" 2>/dev/null | head -n1 | sed 's/.*"\([^"]*\)"$/\1/' || true)"
    if [[ -z "$PLATFORM_HOST" ]]; then
      record FAIL "platform-host-no-clinic" "could not read platform domain"
    fi
  fi
  if [[ -n "$PLATFORM_HOST" ]]; then
    expect_status "platform-host-no-clinic" 404 GET "$API/api/v1/public/clinic" -H "X-Clinic-Host: $PLATFORM_HOST"
    expect_body "platform-host-no-clinic-code" "clinic_not_found"
  fi
fi

# 5. Protected endpoint without a session (CP-RF09-04).
expect_status "protected-no-session" 401 GET "$API/api/v1/platform/clinics"

# 6. Webhook subscription with a wrong token is rejected (CP-RF02-11).
expect_status "webhook-wrong-token" 403 GET \
  "$API/api/v1/public/whatsapp/webhook?hub.mode=subscribe&hub.verify_token=smoke-wrong-token&hub.challenge=smoke"

if [[ -n "$WEBHOOK_TOKEN" ]]; then
  expect_status "webhook-right-token" 200 GET \
    "$API/api/v1/public/whatsapp/webhook?hub.mode=subscribe&hub.verify_token=$WEBHOOK_TOKEN&hub.challenge=smoke"
  expect_body "webhook-challenge" "smoke"
else
  record SKIP "webhook-right-token" "no --webhook-token provided"
fi

# 7. CORS: an unknown origin must be rejected (CP-RNF03-03).
expect_status "cors-unknown-origin" 403 GET "$API/api/v1/public/platform" -H "Origin: https://smoke.invalid"

# 8. Frontend security headers (CP-RNF03-03). Only a production build sends
#    the vercel.json headers, so this check is skipped locally.
if [[ "$PROFILE" == "local" ]]; then
  record SKIP "frontend-security-headers" "Angular dev server sends no vercel.json headers"
  record SKIP "https-redirect" "local stack is plain HTTP"
else
  code="$(http GET "$WEB/")"
  headers="$WORKDIR/headers"
  curl -sS -D "$headers" -o /dev/null --max-time 20 --noproxy '*' "$WEB/" || true
  if [[ "$code" =~ ^2 ]]; then
    record PASS "frontend-alive" "HTTP $code"
  else
    record FAIL "frontend-alive" "expected 2xx, got $code"
  fi
  check_header() {
    local name="$1" pattern="$2"
    if grep -qi "^$pattern" "$headers"; then
      record PASS "$name" "header present"
    else
      record FAIL "$name" "header missing"
    fi
  }
  check_header "header-csp" 'content-security-policy:'
  check_header "header-x-frame-options" 'x-frame-options:'
  check_header "header-nosniff" 'x-content-type-options:[[:space:]]*nosniff'
  check_header "header-referrer-policy" 'referrer-policy:'
  plain_code="$(curl -sS -o /dev/null -w '%{http_code}' --max-time 20 --noproxy '*' "http://${WEB#https://}/" 2>/dev/null || echo 000)"
  if [[ "$plain_code" =~ ^30[178]$ ]]; then
    record PASS "https-redirect" "HTTP $plain_code"
  else
    record FAIL "https-redirect" "expected 3xx from http, got $plain_code"
  fi
fi

{
  echo "----------------------------------------------------------------"
  echo "PASS=$PASS FAIL=$FAIL SKIP=$SKIP"
  if (( FAIL > 0 )); then
    echo "Failed checks: ${FAILED_NAMES[*]}"
  fi
  echo "Result: $([[ $FAIL -eq 0 ]] && echo PASS || echo FAIL)"
} | tee "$WORKDIR/log"

{
  cat "$WORKDIR/log"
} > "$REPORT"

echo "Report: $REPORT"

(( FAIL == 0 ))
