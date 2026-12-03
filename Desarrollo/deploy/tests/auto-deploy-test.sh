#!/usr/bin/env bash
set -euo pipefail

auto_deploy="${AUTO_DEPLOY:-$(cd "$(dirname "$0")/.." && pwd)/auto-deploy.sh}"
scratch=$(mktemp -d "${TMPDIR:-$(dirname "$auto_deploy")}/auto-deploy-test.XXXXXX")
printf 'Test scratch: %s\n' "$scratch"
trap 'rm -rf -- "$scratch"' EXIT
mkdir "$scratch/bin"

cat > "$scratch/bin/docker" <<'STUB'
#!/usr/bin/env bash
set -eu
case "$*" in
  'pull example/api:latest') echo pull >> "$APP_DIR/docker.log" ;;
  'image inspect --format {{index .Config.Labels "org.opencontainers.image.revision"}} example/api:latest')
    [[ $SCENARIO == missing-revision ]] || echo 123456789abcdef ;;
  'image prune -f') echo prune >> "$APP_DIR/docker.log" ;;
  *) exit 99 ;;
esac
STUB
cat > "$scratch/deploy.sh" <<'STUB'
#!/usr/bin/env bash
set -eu
echo "$1" >> state/deploy.log
[[ $SCENARIO != deploy-fails ]] || exit 1
if [[ $1 == --rollback ]]; then
  [[ $SCENARIO != rollback-fails ]] || exit 1
  echo old > state/current_tag
else
  echo "$1" > state/current_tag
fi
STUB
cat > "$scratch/smoke-test.sh" <<'STUB'
#!/usr/bin/env bash
set -eu
printf '%s\n' "$@" > state/smoke.log
[[ $SCENARIO != smoke-fails && $SCENARIO != rollback-fails ]]
STUB
chmod +x "$scratch/bin/docker" "$scratch/deploy.sh" "$scratch/smoke-test.sh"
export PATH="$scratch/bin:$PATH"
failures=0
for scenario in current new deploy-fails failed smoke-fails missing-revision locked missing-image missing-domain rollback-fails; do
  export SCENARIO="$scenario" APP_DIR="$scratch/$scenario"
  mkdir -p "$APP_DIR/state"
  cp "$scratch/deploy.sh" "$scratch/smoke-test.sh" "$APP_DIR/"
  printf 'API_IMAGE=example/api\nAPI_DOMAIN=api.example.org\nAPI_TAG=\n' > "$APP_DIR/.env"
  echo old > "$APP_DIR/state/current_tag"
  tag=sha-1234567
  want_status=0 want_current=old want_failed='' want_deploy='' want_docker=pull want_smoke=''
  case "$scenario" in
    current) echo "$tag" > "$APP_DIR/state/current_tag"; want_current=$tag ;;
    new) echo older-failure > "$APP_DIR/state/failed_tag"
         want_deploy=$tag want_current=$tag want_docker=$'pull\nprune' ;;
    deploy-fails) want_status=1 want_deploy=$tag want_failed=$tag ;;
    failed) echo "$tag" > "$APP_DIR/state/failed_tag"; want_failed=$tag ;;
    smoke-fails|rollback-fails)
      printf 'SMOKE_API_URL=https://api.example.org\nSMOKE_FRONT_URL=https://example.org\n' >> "$APP_DIR/.env"
      want_status=1 want_failed=$tag want_deploy="$tag"$'\n--rollback'
      want_smoke=$'https://api.example.org\nhttps://example.org\n'"$APP_DIR/state/smoke-report.txt"
      if [[ $scenario == rollback-fails ]]; then want_current=$tag; fi ;;
    missing-revision) want_status=1 ;;
    locked) want_docker=''; exec 8>"$APP_DIR/state/auto-deploy.lock"; flock 8 ;;
    missing-image) want_docker=''; sed -i '/^API_IMAGE=/d' "$APP_DIR/.env" ;;
    missing-domain) want_docker=''; sed -i '/^API_DOMAIN=/d' "$APP_DIR/.env" ;;
  esac
  status=0
  bash "$auto_deploy" 8>&- > "$APP_DIR/output" 2>&1 || status=$?
  if [[ $scenario == locked ]]; then exec 8>&-; fi

  if [[ $status == "$want_status" &&
        $(cat "$APP_DIR/state/current_tag") == "$want_current" &&
        $(cat "$APP_DIR/state/failed_tag" 2>/dev/null || true) == "$want_failed" &&
        $(cat "$APP_DIR/state/deploy.log" 2>/dev/null || true) == "$want_deploy" &&
        $(cat "$APP_DIR/docker.log" 2>/dev/null || true) == "$want_docker" &&
        $(cat "$APP_DIR/state/smoke.log" 2>/dev/null || true) == "$want_smoke" ]]; then
    printf 'PASS %s\n' "$scenario"
  else
    printf 'FAIL %s: exit=%s (expected %s) or unexpected state/calls\n' "$scenario" "$status" "$want_status"
    cat "$APP_DIR/output"
    failures=1
  fi
done
exit "$failures"
