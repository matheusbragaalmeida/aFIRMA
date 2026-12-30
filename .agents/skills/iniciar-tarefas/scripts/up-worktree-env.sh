#!/usr/bin/env bash
set -euo pipefail
# Compatibilidade de nome. A criação exige cadastro, aviso e justificativa.
exec python3 "$(dirname "$0")/ciclo.py" isolado "$@"
