#!/usr/bin/env python3
"""Confere se o DDL novo tem autorização registrada no DATABASE.md."""

import argparse
import hashlib
import re
import subprocess
import sys
from collections import Counter

IDENTIFICADOR = r'(?:"(?:[^"]|"")+"|[\w$]+)'
TABELA = re.compile(
    rf'\bCREATE\s+(?:(?:GLOBAL|LOCAL)\s+)?(?:(?:TEMP(?:ORARY)?|UNLOGGED|FOREIGN)\s+)?'
    rf'TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?({IDENTIFICADOR}(?:\s*\.\s*{IDENTIFICADOR})?)'
    r'(?P<corpo>(?:\'(?:[^\']|\'\')*\'|[^;\'])*)',
    re.IGNORECASE,
)
AUTORIZACAO = re.compile(r'^\| `([^\x60]+)` \| [^|\n]+ \| `([a-f0-9]{64})` \|$', re.MULTILINE)
EXTENSOES = (
    '.sql', '.psql', '.ddl', '.java', '.kt', '.js', '.cjs', '.mjs',
    '.ts', '.py', '.rb', '.sh', '.xml', '.yaml', '.yml',
)


def git(*args):
    return subprocess.check_output(['git', *args])


def arquivo(referencia, caminho):
    if referencia is None:
        return ''
    comando = subprocess.run(['git', 'show', f'{referencia}:{caminho}'], capture_output=True)
    if comando.returncode:
        return ''
    return comando.stdout.decode(errors='replace')


def declaracoes(texto):
    for tabela in TABELA.finditer(texto):
        nome = re.sub(r'\s*\.\s*', '.', tabela[1])
        nome = re.sub(r'"(?:[^"]|"")+"|[\w$]+', lambda item: (
            item[0][1:-1].replace('""', '"') if item[0].startswith('"') else item[0].lower()
        ), nome)
        ddl = tabela[0].strip()
        yield nome, hashlib.sha256(ddl.encode()).hexdigest()


def main():
    argumentos = argparse.ArgumentParser(description=__doc__)
    argumentos.add_argument('--base', help='compara este commit com HEAD, para uso no CI')
    base = argumentos.parse_args().base
    if base:
        diff = [base, 'HEAD']
        antes, depois = base, 'HEAD'
    else:
        diff = ['--cached']
        tem_head = subprocess.run(['git', 'rev-parse', '--verify', 'HEAD'], capture_output=True)
        antes, depois = ('HEAD' if tem_head.returncode == 0 else None), ''

    caminhos = git('diff', *diff, '--no-renames', '--name-only', '-z').decode().split('\0')
    autorizadas = set(AUTORIZACAO.findall(arquivo(depois, 'DATABASE.md')))
    antigas, novas = Counter(), Counter()
    origens = {}
    for caminho in caminhos:
        if not caminho.lower().endswith(EXTENSOES):
            continue
        antigas.update(declaracoes(arquivo(antes, caminho)))
        for registro in declaracoes(arquivo(depois, caminho)):
            novas[registro] += 1
            origens[registro] = caminho

    bloqueadas = set(novas - antigas) - autorizadas
    for nome, resumo in sorted(bloqueadas):
        print(f'Tabela {nome} sem autorização registrada ({origens[nome, resumo]}).', file=sys.stderr)
        print(f'Resumo do DDL: {resumo}. Após o aceite, registre-o no DATABASE.md.', file=sys.stderr)
    return bool(bloqueadas)


if __name__ == '__main__':
    sys.exit(main())
