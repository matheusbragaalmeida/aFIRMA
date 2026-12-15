#!/usr/bin/env python3
"""Exige registro de aprovação para novos templates e rotas de página."""

import argparse
import re
import subprocess
import sys

ANOTACAO = r'(?:@[\w.]+(?:\([^()]*\))?\s*)'
MAPEAMENTO = re.compile(
    rf'(?P<resposta>@ResponseBody\s+)?@(?P<tipo>GetMapping|RequestMapping)\b'
    r'(?:\s*\((?P<atributos>[^()]*)\))?\s*'
    rf'(?P<extras>{ANOTACAO}*)'
    r'(?:(?:public|protected|private|final|synchronized)\s+)*'
    r'(?:[\w.]+\.)?(?:String|ModelAndView|View)\s+\w+\s*\(',
    re.DOTALL,
)
COMENTARIOS_JAVA = re.compile(
    r'''(?P<literal>"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|//[^\n]*|/\*.*?\*/''', re.DOTALL,
)
CLASSE = re.compile(r'\b(?:class|record)\s+\w+')
PREFIXO = re.compile(r'@RequestMapping\s*\(([^()]*)\)')
CAMINHO = re.compile(r'"(/[^"\r\n]*)"')
REGISTRO = re.compile(
    r'^\| `((?:template|rota):[^\x60\r\n]+)` \| ([^|\n]+) \| ([^|\n]+) \| ([^|\n]+) \|$',
    re.MULTILINE,
)


def git(*args):
    return subprocess.check_output(['git', *args])


def arquivo(referencia, caminho):
    if referencia is None:
        return None
    resultado = subprocess.run(['git', 'show', f'{referencia}:{caminho}'], capture_output=True)
    return resultado.stdout.decode(errors='replace') if resultado.returncode == 0 else None


def rotas(texto):
    texto = COMENTARIOS_JAVA.sub(lambda item: item['literal'] or ' ', texto or '')
    classe = CLASSE.search(texto)
    if not classe or not re.search(r'@(?:[\w.]+\.)?Controller\b', texto[:classe.start()]):
        return set()
    prefixo = PREFIXO.search(texto[:classe.start()])
    bases = CAMINHO.findall(prefixo[1]) if prefixo else ['']
    resultado = set()
    for trecho in MAPEAMENTO.finditer(texto, classe.end()):
        atributos = trecho['atributos'] or ''
        if trecho['resposta'] or '@ResponseBody' in trecho['extras']:
            continue
        if trecho['tipo'] == 'RequestMapping' and 'method' in atributos and 'RequestMethod.GET' not in atributos:
            continue
        caminhos = CAMINHO.findall(atributos) or ['']
        for base in bases or ['']:
            for caminho in caminhos:
                rota = base.rstrip('/') + caminho or '/'
                if not rota.startswith('/api/') and rota != '/api':
                    resultado.add(f'rota:{rota}')
    return resultado


def tela_html(caminho):
    return caminho.endswith('.html') and caminho.startswith((
        'src/main/resources/templates/paginas/',
        'src/main/resources/static/',
    ))


def aprovacoes(texto):
    marcadores = {'', '-', 'a definir', 'pendente', 'sem aceite'}
    return {alvo for alvo, referencia, acordo, aceite in REGISTRO.findall(texto or '')
            if all(valor.strip().lower() not in marcadores for valor in (referencia, acordo, aceite))}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', help='compara o commit de base com HEAD para uso no CI')
    base = parser.parse_args().base
    if base:
        antes, depois, diff = base, 'HEAD', [base, 'HEAD']
    else:
        tem_head = subprocess.run(['git', 'rev-parse', '--verify', 'HEAD'], capture_output=True)
        antes, depois, diff = ('HEAD' if tem_head.returncode == 0 else None), '', ['--cached']

    anteriores, atuais = set(), set()
    for caminho in git('diff', *diff, '--no-renames', '--name-only', '-z').decode().split('\0'):
        if tela_html(caminho):
            if arquivo(antes, caminho) is not None:
                anteriores.add(f'template:{caminho}')
            if arquivo(depois, caminho) is not None:
                atuais.add(f'template:{caminho}')
        elif caminho.startswith('src/main/java/') and caminho.endswith('.java'):
            anteriores.update(rotas(arquivo(antes, caminho)))
            atuais.update(rotas(arquivo(depois, caminho)))

    faltam = (atuais - anteriores) - aprovacoes(arquivo(depois, 'DESIGN.md'))
    for alvo in sorted(faltam):
        print(f'Tela sem aprovação registrada no DESIGN.md: {alvo}', file=sys.stderr)
    if faltam:
        print('Faça grill-me, apresente o desenho e registre o aceite explícito do mantenedor.', file=sys.stderr)
    return bool(faltam)


if __name__ == '__main__':
    sys.exit(main())
