#!/usr/bin/env bash
set -euo pipefail
exec python3 "$(dirname "$0")/ciclo.py" encerrar "${1:?informe o número da issue}"
