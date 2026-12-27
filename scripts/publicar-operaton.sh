#!/usr/bin/env bash
# Instala a definição revisada do piloto apenas para a publicação de referência.
set -euo pipefail
projeto=${1:?Informe o projeto Compose de desenvolvimento}
dc() { docker compose -f compose.dev.yaml -p "$projeto" exec -T "$@"; }
publicacao=$(dc postgres psql -X -qAt -v ON_ERROR_STOP=1 -U afirma_dev -d "${BANCO_FIRMA:-afirma_dev}" <<'SQL'
SELECT "RdnId" FROM "Rdn" WHERE "RdnChave"='assinatura' AND "RdnVersao">0
ORDER BY "RdnVersao" DESC LIMIT 1;
SQL
)
[[ $publicacao =~ ^[0-9a-f-]{36}$ ]] || { echo 'Publique a regra de assinatura primeiro.' >&2; exit 1; }
modelo=$(dc postgres psql -X -qAt -v ON_ERROR_STOP=1 -U afirma_dev -d "${BANCO_FIRMA:-afirma_dev}" \
  -c "SELECT \"RdnBpmn\" FROM \"Rdn\" WHERE \"RdnId\" = '$publicacao'")
printf '%s' "$modelo" | python3 -c '
import sys,xml.etree.ElementTree as ET
def contrato(raiz):
    ns="{http://www.omg.org/spec/BPMN/20100524/MODEL}"
    processo=raiz.find(ns+"process")
    if processo is None or processo.get("id")!="assinatura":
        sys.exit("Processo diferente da referência.")
    return sorted((e.tag,e.get("id",""),e.get("sourceRef",""),e.get("targetRef",""))
                  for e in processo if e.tag!=ns+"documentation")
ref=ET.parse("src/main/resources/static/js/processos/assinatura-referencia.bpmn").getroot()
if contrato(ET.fromstring(sys.stdin.read()))!=contrato(ref):
    sys.exit("Caminho personalizado. Revise sua definição executável antes de implantar.")
'
api() {
  dc operaton sh -ec 'curl -fsS -u "firma:$OPERATON_BPM_ADMINUSER_PASSWORD" "$@"' sh "$@"
}
base=http://localhost:8080/engine-rest
definicoes() {
  api "$base/process-definition?key=assinatura&versionTag=$publicacao" |
    python3 -c 'import json,sys
dados=json.load(sys.stdin)
if len(dados)>1: sys.exit("Mais de uma definição. Confira o motor.")
if dados: print(dados[0]["id"])'
}
id=$(definicoes)
if [[ -z $id ]]; then
  sed "s/PUBLICACAO_RDN/$publicacao/" src/main/resources/processos/assinatura-operaton.bpmn |
    api -F "deployment-name=afirma-$publicacao" -F enable-duplicate-filtering=true \
      -F "data=@-;filename=assinatura.bpmn" "$base/deployment/create" >/dev/null
  id=$(definicoes)
fi
[[ -n $id ]]
echo "Definição disponível: $id"
