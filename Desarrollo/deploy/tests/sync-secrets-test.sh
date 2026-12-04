#!/usr/bin/env bash
# Tests for sync-secrets.sh with a fake doppler CLI. Every scenario must leave a
# working api.env behind: Doppler being down never breaks a deploy.
set -euo pipefail

sync="${SYNC_SCRIPT:-$(cd "$(dirname "$0")/.." && pwd)/sync-secrets.sh}"
scratch=$(mktemp -d)
printf 'Test scratch: %s\n' "$scratch"
trap 'rm -rf -- "$scratch"' EXIT
mkdir "$scratch/bin"

cat > "$scratch/bin/doppler" <<'STUB'
#!/usr/bin/env bash
set -eu
# The token must arrive through the environment, never on the command line.
[[ $* != *token-value* ]] || exit 96
[[ ${DOPPLER_TOKEN:-} == token-value ]] || exit 95
[[ $* == "secrets download --no-file --format docker" ]] || exit 94
case "$SCENARIO" in
  happy) printf 'SPRING_PROFILES_ACTIVE=prod\nSENTRY_DSN=new\n' ;;
  same) cat "$APP_DIR/api.env" ;;
  invalid) printf 'ONLY_SOMETHING=1\n' ;;
  fails) exit 1 ;;
esac
STUB
chmod +x "$scratch/bin/doppler"
export PATH="$scratch/bin:$PATH"

failures=0
for scenario in no-token happy same invalid fails; do
  export SCENARIO="$scenario" APP_DIR="$scratch/$scenario"
  mkdir -p "$APP_DIR/state"
  printf 'SPRING_PROFILES_ACTIVE=prod\nSENTRY_DSN=old\n' > "$APP_DIR/api.env"
  chmod 600 "$APP_DIR/api.env"
  if [[ $scenario != no-token ]]; then
    printf 'token-value\n' > "$APP_DIR/state/doppler-token"
  fi
  status=0
  bash "$sync" > "$APP_DIR/output" 2>&1 || status=$?
  backups=$(find "$APP_DIR" -maxdepth 1 -name 'api.env.bak-*' | wc -l)
  dsn=$(sed -n 's/^SENTRY_DSN=//p' "$APP_DIR/api.env")
  mode=$(stat -c %a "$APP_DIR/api.env")
  leftovers=$(find "$APP_DIR" -maxdepth 1 -name 'api.env.*' ! -name 'api.env.bak-*' | wc -l)
  expected_dsn=old expected_backups=0
  if [[ $scenario == happy ]]; then expected_dsn=new expected_backups=1; fi
  if [[ $status == 0 && $dsn == "$expected_dsn" && $backups == "$expected_backups" \
        && $mode == 600 && $leftovers == 0 ]]; then
    printf 'PASS %s\n' "$scenario"
  else
    printf 'FAIL %s: exit=%s dsn=%s backups=%s mode=%s leftovers=%s\n' \
      "$scenario" "$status" "$dsn" "$backups" "$mode" "$leftovers"
    sed 's/^/  | /' "$APP_DIR/output"
    failures=1
  fi
done
exit "$failures"
