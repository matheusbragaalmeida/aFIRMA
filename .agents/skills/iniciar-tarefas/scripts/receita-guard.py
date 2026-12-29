#!/usr/bin/env python3
"""Valida receitas no PR e na resposta final."""
import argparse
import re
import shlex
from pathlib import Path

argumentos = argparse.ArgumentParser(description=__doc__)
argumentos.add_argument('arquivo', type=Path)
argumentos.add_argument('--entrega', action='store_true', help='valida o texto da resposta final')
opcoes = argumentos.parse_args()
texto = opcoes.arquivo.read_text(encoding='utf-8')
titulo = r'Receita de teste(?: [^\n]+)?' if opcoes.entrega else 'Como testar'
receitas = re.findall(rf'(?ms)^## {titulo}[ \t]*\n(.*?)(?=^## |\Z)', texto)

if not receitas:
    raise SystemExit('Entrega sem seção ## Receita de teste' if opcoes.entrega else 'PR sem seção ## Como testar')

for receita in receitas:
    if opcoes.entrega:
        abertura = re.match(r'\s*\*\*Branch\*\* [`]([^`\s]+)[`]\s*```bash\n([^\n]+)\n```(?:\n|$)', receita)
        if not abertura:
            raise SystemExit('Informe **Branch** e um bloco bash logo abaixo do título da receita')
        branch, comando = abertura.groups()
        try:
            partes = shlex.split(comando)
        except ValueError:
            raise SystemExit('Corrija as aspas no comando de abertura do worktree') from None
        if len(partes) != 6 or partes[0] != 'cd' or not Path(partes[1]).is_absolute() or partes[2:] != ['&&', 'git', 'switch', branch]:
            raise SystemExit('Use cd com o caminho absoluto do worktree e git switch com a branch informada')
    if opcoes.entrega and not all(
        re.search(rf'(?m)^\*\*{rotulo}\*\*[ \t]+\S', receita) for rotulo in ('Ambiente', 'Dados e acesso')
    ):
        raise SystemExit('Informe **Ambiente** e **Dados e acesso** em cada receita da entrega')
    if not re.search(r'\[[^\]\n]+\]\(<?(?:https?://|/)[^)\n]+\)', receita):
        raise SystemExit('Receita sem links Markdown diretos para os ambientes ou artefatos de teste')
    passos = re.findall(r'(?ms)^\d+\.[ \t]+(.+?)(?=^\d+\.[ \t]+|\Z)', receita)
    if not passos:
        raise SystemExit('Receita sem passos numerados')
    if any(not re.search(r'(?im)^[ \t]*(?:\*\*)?esperad[oa]:(?:\*\*)?[ \t]+\S', passo) for passo in passos):
        raise SystemExit('Cada passo precisa de Esperado: com resultado observável')
    if re.search(r'(?i)<(?:url|passo|resultado|credencial)', receita):
        raise SystemExit('Receita contém marcador não preenchido')

if opcoes.entrega and not re.search(r'(?m)^## Verificação[ \t]*\n\s*\S', texto):
    raise SystemExit('Entrega sem seção ## Verificação com testes executados e limitações')
