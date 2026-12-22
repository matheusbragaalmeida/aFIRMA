#!/usr/bin/env bash
# Instalar fora do checkout. Executar em Linux com Docker e cache Maven local.
set -euo pipefail
arquivo=${1:?}
revisao=${2:?}
[[ $revisao =~ ^[0-9a-f]{40,64}$ && $arquivo != /* && $arquivo != *..* ]]
[[ $(git rev-parse HEAD) == "$revisao" ]]
# O validador adicional deve comprovar a situação do banco e validar as suítes fora do Maven.
extras='(^|/)(migrations?|migracoes)/|^scripts/testar-|^src/test/(js|kotlin)/|(^|/)(tests?|__tests__)/|\.(test|spec|browser)\.'
if [[ $arquivo == scripts/Verificar*.java ]] || git ls-tree -r --name-only HEAD | grep -Ev '^src/test/java/' | grep -E "$extras" >/dev/null; then
  adicional=${APP_ENGENHARIA_VALIDAR_EXTRAS:-}
  [[ $adicional == /* && -x $adicional && $(realpath "$adicional") != "$PWD/"* ]]
  "$adicional" "$arquivo" "$revisao"
fi
pasta=$(mktemp -d)
trap 'rm -rf -- "$pasta"' EXIT
git archive "$revisao" | tar -xf - -C "$pasta"
[[ -f "$pasta/$arquivo" && ! -L "$pasta/$arquivo" ]]
rm -- "$pasta/$arquivo"
docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges \
  --user "$(id -u):$(id -g)" --pids-limit 256 --memory 2g --cpus 2 \
  -v "$HOME/.m2/wrapper/dists:/distribuicoes:ro" -v "$pasta:/projeto" -v "$HOME/.m2/repository:/cache:ro" -w /projeto \
  -e HOME=/tmp -e MAVEN_CONFIG=/tmp/.m2 -e MAVEN_OPTS=-Duser.home=/tmp \
  maven:3.9-eclipse-temurin-25@sha256:93b8a14ea2f412782e4e842651273b4d903e35cc496284f178fbbe2d67d00976 sh -ec 'cp -R /cache /tmp/repository; /distribuicoes/apache-maven-3.10.0/*/bin/mvn -o -B -ntp -Dmaven.repo.local=/tmp/repository verify'
