#!/usr/bin/env bash
set -euo pipefail
wt="${1:?uso: up-worktree-env.sh <worktree> <slot>}"
slot="${2:?slot 2..9 obrigatório}"
[[ "$slot" =~ ^[2-9]$ ]] || { echo 'slot deve ser 2..9' >&2; exit 2; }
[[ -f "$wt/compose.dev.yaml" ]] || { echo 'compose.dev.yaml ausente' >&2; exit 2; }
command -v docker >/dev/null || { echo 'docker ausente' >&2; exit 2; }
command -v flock >/dev/null || { echo 'flock ausente' >&2; exit 2; }
slot_file="${TMPDIR:-/tmp}/afirma-slot-$slot.path"
exec 9>"${TMPDIR:-/tmp}/afirma-slot-$slot.lock"
flock -n 9 || { echo 'Slot em preparação por outra sessão' >&2; exit 3; }
if [[ -s "$slot_file" && "$(cat "$slot_file")" != "$(cd "$wt" && pwd)" ]]; then
  echo "Slot $slot pertence a outro worktree; desligue-o primeiro" >&2; exit 3
fi
project="afirma-teste-$slot"
export AFIRMA_DEV_PORTA="$((8080 + slot))"
export AFIRMA_DEV_PORTA_MAILPIT="$((8024 + slot))"
cd "$wt"
docker compose -p "$project" -f compose.dev.yaml config --quiet
printf '%s\n' "$PWD" > "$slot_file"
docker compose -p "$project" -f compose.dev.yaml up -d --build
printf 'Projeto: %s\nCandidata URL: http://localhost:%s/\nMailpit: http://localhost:%s/\n' "$project" "$AFIRMA_DEV_PORTA" "$AFIRMA_DEV_PORTA_MAILPIT"
docker compose -p "$project" -f compose.dev.yaml ps
if ! curl --retry 10 --retry-connrefused --retry-delay 3 --fail --silent --show-error --max-time 5 --output /dev/null "http://localhost:${AFIRMA_DEV_PORTA}/"; then
  echo 'URL não respondeu; não entregue como ambiente vivo. Inspecione logs e portas.' >&2
  exit 3
fi
