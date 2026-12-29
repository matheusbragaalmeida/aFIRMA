#!/usr/bin/env python3
"""Resolve o clone principal sem clonar, trocar de branch ou acessar a rede."""
import argparse
import os
import re
import subprocess
import tempfile
from pathlib import Path

REPO = 'matheusbragaalmeida/aFIRMA'
ORIGEM = re.compile(r'(?:https://github\.com/|git@github\.com:|ssh://git@github\.com/)' +
                    re.escape(REPO) + r'(?:\.git)?/?', re.I)
PERGUNTA = ('Onde fica o clone existente da FIRMA? Se ainda não existe, '
            'em qual pasta devo cloná-lo? Pode indicar Documentos ou um caminho absoluto.')


def preferencia():
    if os.name == 'nt':
        base = Path(os.environ['LOCALAPPDATA'])
    else:
        base = Path(os.environ.get('XDG_CONFIG_HOME') or Path.home() / '.config')
    if not base.is_absolute():
        raise SystemExit('Pasta de configuração deve ser absoluta.')
    return base / 'afirma' / 'repositorio.txt'


def git(pasta, *args, opcional=False):
    if any(os.environ.get(k) for k in ('GIT_DIR', 'GIT_WORK_TREE', 'GIT_COMMON_DIR')):
        raise SystemExit('Ambiente Git redirecionado. Confira o clone em um terminal independente.')
    try:
        p = subprocess.run(['git', '--no-optional-locks', '-C', str(pasta), *args],
                           capture_output=True, encoding='utf-8', timeout=15)
    except (OSError, subprocess.TimeoutExpired, UnicodeError):
        raise SystemExit('Não foi possível consultar o Git local.') from None
    if p.returncode:
        if opcional:
            return None
        raise SystemExit(f'Git não confirmou {args[0]} em {pasta}. Confira acesso, clone e origin.')
    return p.stdout.rstrip('\n')


def validar(caminho):
    pasta = Path(caminho).expanduser()
    if not pasta.is_absolute() or not pasta.is_dir():
        raise SystemExit(f'Informe uma pasta absoluta existente. Caminho recebido: {pasta}')
    pasta = pasta.resolve()
    if Path(git(pasta, 'rev-parse', '--show-toplevel')).resolve() != pasta:
        raise SystemExit('Indique a raiz do clone ou do worktree.')
    lista = git(pasta, 'worktree', 'list', '--porcelain', '-z')
    raizes = [Path(t[9:]).resolve() for t in lista.split('\0') if t.startswith('worktree ')]
    if pasta not in raizes or not raizes[0].is_dir():
        raise SystemExit('Worktree sem clone principal válido. Confira git worktree list.')
    clone = raizes[0]
    if git(clone, 'rev-parse', '--is-inside-work-tree') != 'true':
        raise SystemExit('Clone principal indisponível.')
    for raiz in {pasta, clone}:
        for modo in ([], ['--push']):
            urls = git(raiz, 'remote', 'get-url', *modo, '--all', 'origin').splitlines()
            if len(urls) != 1 or not ORIGEM.fullmatch(urls[0]):
                raise SystemExit(f'Origem de leitura ou envio inesperada em {raiz}. Esperada {REPO}.')
    return clone


def resolver():
    arquivo = preferencia()
    atual = git(Path.cwd(), 'rev-parse', '--show-toplevel', opcional=True)
    if arquivo.exists():
        salvo = arquivo.read_text(encoding='utf-8').rstrip('\r\n')
        clone = validar(salvo)
        if Path(salvo).resolve() != clone:
            raise SystemExit('A pasta salva deixou de ser o clone principal.')
        if atual and validar(atual) != clone:
            raise SystemExit(f'Clones diferentes. Padrão: {clone}. Pasta atual: {atual}. Qual devo usar?')
        return clone
    if atual:
        return validar(atual)
    raise SystemExit(PERGUNTA)


def registros(variavel, nome):
    valor = os.environ.get(variavel)
    if valor:
        if not Path(valor).is_absolute():
            raise SystemExit(f'{variavel} exige caminho absoluto.')
        return Path(valor).resolve()
    sessao = os.environ.get('AFIRMA_CLONE')
    if not sessao:
        return resolver() / 'work' / nome
    clone = validar(sessao)
    atual = git(Path.cwd(), 'rev-parse', '--show-toplevel', opcional=True)
    if atual and validar(atual) != clone:
        raise SystemExit('Clone da sessão diverge da pasta atual. Confirme a seleção.')
    return clone / 'work' / nome


def definir(clone, substituir):
    arquivo = preferencia()
    arquivo.parent.mkdir(parents=True, exist_ok=True)
    if arquivo.exists():
        anterior = arquivo.read_text(encoding='utf-8').rstrip('\r\n')
        if anterior == str(clone):
            return
        if not substituir:
            raise SystemExit('Já existe outro padrão. Confirme a troca antes de usar --substituir.')
    with tempfile.NamedTemporaryFile('w', encoding='utf-8', dir=arquivo.parent,
                                     delete=False) as tmp:
        tmp.write(str(clone) + '\n')
    try:
        os.replace(tmp.name, arquivo)
    finally:
        Path(tmp.name).unlink(missing_ok=True)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('caminho', nargs='?', help='raiz explícita para esta execução')
    p.add_argument('--definir', action='store_true', help='guardar como padrão pessoal')
    p.add_argument('--substituir', action='store_true', help='confirmar troca do padrão')
    a = p.parse_args()
    if (a.definir and not a.caminho) or (a.substituir and not a.definir):
        p.error('Para salvar, use CAMINHO --definir [--substituir].')
    try:
        clone = validar(a.caminho) if a.caminho is not None else resolver()
        if a.definir:
            definir(clone, a.substituir)
        print(clone)
    except (OSError, UnicodeError) as erro:
        raise SystemExit(f'Confira o acesso à preferência local em {preferencia()}: {erro}') from None


if __name__ == '__main__':
    main()
