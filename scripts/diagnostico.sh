#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
[[ $# == 0 || ( $# == 1 && $1 == --sem-abrir ) ]] || exit 2
umask 077
versao() { grep -Eo '[0-9]+(\.[0-9]+){1,3}' | head -1; }
consultar() { timeout 6 "$@" 2>/dev/null || true; }
so=Linux
if grep -qi microsoft /proc/version; then so="Linux no WSL"; fi
cpu=$(nproc 2>/dev/null || echo null)
ram=$(LC_ALL=C awk '/MemAvailable:/ {printf "%.2f", $2/1048576}' /proc/meminfo)
disco=$(LC_ALL=C df -Pk . | awk 'NR==2 {printf "%.2f", $4/1048576}')
rede=false
for placa in /sys/class/net/*; do
  if [[ ${placa##*/} != lo && $(cat "$placa/operstate" 2>/dev/null) == up ]]; then rede=true; fi
done
virtual=false
if grep -Eq ' (vmx|svm|hypervisor)( |$)' /proc/cpuinfo; then virtual=true; fi
motor=false
info=$(consultar docker info --format '{{.OSType}} {{.ServerVersion}}')
if [[ $info == linux\ * ]]; then motor=true; fi
compose=$(consultar docker compose version --short | versao)
java=$(timeout 5 javac -version 2>&1 | versao)
portas=false
ocupadas=""
if [[ -r /proc/net/tcp ]]; then
  portas=true
  tabelas=(/proc/net/tcp)
  if [[ -r /proc/net/tcp6 ]]; then tabelas+=(/proc/net/tcp6); fi
  for porta in 8081 8082 8083 8084 8025 3000 3100 8000 3201 3202 3001 5678; do
    if awk -v p="$(printf '%04X' "$porta")" '$4=="0A" && $2 ~ ":" p "$" {achou=1} END {exit !achou}' "${tabelas[@]}" 2>/dev/null; then
      ocupadas="${ocupadas:+$ocupadas,}$porta"
    fi
  done
fi
guia=false
if curl -q -s --noproxy '*' --max-time 3 --max-filesize 524288 -i http://localhost:8081/instalacao |
    grep -Eiq 'id="instalacao-form"|^Location: /entrar[[:space:]]*$'; then guia=true; fi
saida=$(mktemp --suffix=.html "${TMPDIR:-/tmp}/afirma-XXXXXXXX")
dados=$(cat <<EOF
{"so":"$so","versao":"$(uname -r | versao)","cpu":$cpu,"ram":${ram:-null},"disco":${disco:-null},"rede":$rede,"escrita":true,"virtual":$virtual,"motor":$motor,"docker":"$(echo "$info" | versao)","compose":"$compose","java":"$java","portas":$portas,"ocupadas":[$ocupadas],"guia":$guia}
EOF
)
ativos=src/main/resources/static
while IFS= read -r linha; do
  case "$linha" in
    *'/* ESTILO */'*)
      echo '<style>'
      cat "$ativos/css/acoes-firma.css"
      for fonte in archivo-black inter-variable; do
        nome=Inter
        [[ $fonte != archivo-black ]] || nome="Archivo Black"
        printf '@font-face{font-family:"%s";src:url(data:font/ttf;base64,' "$nome"
        base64 -w0 "$ativos/fonts/$fonte.ttf"
        echo ')}'
      done
      grep -vE '^@(import|font-face)' "$ativos/css/assinatura.css"
      echo '</style>' ;;
    *'id="inventario"'*) printf '<script id="inventario" type="application/json">%s</script>\n' "$dados" ;;
    *'/* DIAGNOSTICO */'*) echo '<script>'; cat scripts/diagnostico.js; echo '</script>' ;;
    *) printf '%s\n' "$linha" ;;
  esac
done < scripts/diagnostico.html > "$saida"
printf '%s\n' "$saida"
if [[ $# == 0 ]]; then
  if command -v wslview >/dev/null; then wslview "$saida"
  elif command -v xdg-open >/dev/null; then xdg-open "$saida"
  else echo 'Abra o arquivo acima no navegador.'; fi
fi
