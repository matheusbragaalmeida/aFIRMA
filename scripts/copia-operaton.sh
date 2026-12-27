#!/usr/bin/env bash
# Cópia a frio do Compose de desenvolvimento. O destino de restauração deve ser novo.
set -euo pipefail
umask 077
acao=${1:?Informe copiar ou restaurar}
projeto=${2:?Informe o projeto Compose}
pasta=${3:?Informe a pasta da cópia}
[[ $projeto =~ ^[a-z0-9][a-z0-9_-]+$ ]] || exit 2
volumes=(postgres_data redis_data minio_data java_data)
parados() {
  local ativos
  ativos=$(docker ps -q --filter "label=com.docker.compose.project=$projeto")
  [[ -z $ativos ]] || { echo "Pare o projeto antes da manutenção." >&2; exit 1; }
  for nome in "${volumes[@]}"; do
    ativos=$(docker ps -q --filter "volume=${projeto}_$nome")
    [[ -z $ativos ]] || { echo "Volume ocupado: $nome" >&2; exit 1; }
  done
}
parados
case "$acao" in
  copiar)
    mkdir -m 700 -- "$pasta"
    docker compose -p "$projeto" -f compose.dev.yaml config > "$pasta/ambiente.yaml"
    cp compose.dev.yaml docker/operaton-banco.sh docker/dev-java.sh docker/dev-nginx.conf \
      docker/gateway-nginx.conf docker/instalacao-nginx.sh "$pasta/"
    for nome in "${volumes[@]}"; do
      volume=${projeto}_$nome
      [[ $(docker volume inspect -f '{{index .Labels "com.docker.compose.project"}}' "$volume") == "$projeto" ]]
      docker run --rm --network none --mount "type=volume,src=$volume,dst=/origem,readonly" \
        --entrypoint tar postgres:18 -C /origem -czf - . > "$pasta/$nome.tgz"
    done
    parados
    (cd "$pasta" && sha256sum -- *.yaml *.sh *.conf *.tgz > SHA256SUMS)
    ;;
  restaurar)
    [[ -z $(docker ps -aq --filter "label=com.docker.compose.project=$projeto") ]] || exit 2
    (cd "$pasta" && sha256sum --check --strict SHA256SUMS)
    for nome in "${volumes[@]}"; do
      if docker volume inspect "${projeto}_$nome" >/dev/null 2>&1; then
        echo "Escolha um projeto novo." >&2
        exit 2
      fi
      grep -Fqx "$(cd "$pasta" && sha256sum "$nome.tgz")" "$pasta/SHA256SUMS"
    done
    for nome in "${volumes[@]}"; do
      volume=${projeto}_$nome
      docker volume create --label "com.docker.compose.project=$projeto" \
        --label "com.docker.compose.volume=$nome" "$volume" >/dev/null
      docker run --rm -i --network none --mount "type=volume,src=$volume,dst=/destino" \
        --entrypoint sh postgres:18 -ec 'test -z "$(ls -A /destino)" && tar -C /destino -xzf -' < "$pasta/$nome.tgz"
    done
    echo "Volumes restaurados e parados. Confira a configuração e os vínculos antes de abrir o acesso."
    ;;
  *) exit 2 ;;
esac
