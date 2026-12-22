#!/usr/bin/env bash
# Linux/WSL: bash scripts/instalar-understand-anything.sh
# Requer Git, Node.js 22+ e npm. Reabra o Codex neste worktree.
# Use $understand para gerar o mapa local e $understand-dashboard para explorá-lo.
set -euo pipefail
root=$(cd -- "$(dirname -- "$0")/.." && pwd -P)
rev=526d0b2a29bb4d63855e4f11e1bb2d9f6d219370
tag=v2.10.6
base="$HOME/.understand-anything"
repo="$base/$rev"
plugin="$repo/understand-anything-plugin"
dest="$root/.agents/skills"
export PATH="$HOME/.local/bin:$PATH"

erro() { echo "$*" >&2; exit 1; }
for cmd in git node npm; do
  command -v "$cmd" >/dev/null || erro "Instale $cmd antes de continuar."
done
node -e 'process.exit(Number(process.versions.node.split(".")[0]) < 22 ? 1 : 0)' ||
  erro "Instale Node.js 22 ou superior."
[[ -d "$dest" && -f "$root/AGENTS.md" ]] || erro "Execute no clone da FIRMA."
skills=(understand understand-{chat,dashboard,diff,domain,explain,figma,knowledge,onboard,publish})
for name in "${skills[@]}"; do
  link="$dest/$name"
  if [[ -L "$link" || -e "$link" ]]; then
    [[ -L "$link" && $(readlink "$link") == "$plugin/skills/$name" ]] ||
      erro "Já existe uma habilidade em $link. Nada foi substituído."
  fi
done

if [[ ! -e "$repo" ]]; then
  mkdir -p "$base"
  git clone --depth 1 --branch "$tag" https://github.com/KnowifyLab/Understand-Anything.git "$repo"
fi
[[ $(git -C "$repo" rev-parse HEAD) == "$rev" ]] || erro "Revisão inesperada em $repo."
[[ -z $(git -C "$repo" status --porcelain --untracked-files=normal) ]] ||
  erro "Há alterações locais em $repo. Verifique antes de continuar."
for name in "${skills[@]}"; do
  [[ -s "$plugin/skills/$name/SKILL.md" ]] || erro "Manifesto ausente para $name."
done
if ! command -v pnpm >/dev/null; then
  npm install --prefix "$HOME/.local" -g pnpm@10.34.10 --no-audit --no-fund
fi
[[ $(pnpm --version) == 10.* ]] || erro "Use pnpm 10."
cd "$plugin"
pnpm install --frozen-lockfile
pnpm --filter @understand-anything/core build
pnpm --filter @understand-anything/skill build
node -e 'import("./packages/core/dist/index.js").catch(e=>{console.error(e);process.exit(1)})'
for name in "${skills[@]}"; do
  [[ -L "$dest/$name" ]] || ln -sT "$plugin/skills/$name" "$dest/$name"
done
echo "Understand Anything $tag instalado em $root. Reabra o Codex neste diretório."
