#!/usr/bin/env python3
"""Registra a receita e a revisão exata para o aceite único."""
import argparse
import re
import subprocess
import sys
from repositorio import validar
from pathlib import Path
from projeto import issue, item_for
from metadados import PROJECT_TITLE
from ciclo import controle, tarefa, git, exigir, hash_json

p = argparse.ArgumentParser()
p.add_argument('worktree')
p.add_argument('number', type=int)
p.add_argument('--title', required=True)
p.add_argument('--body-file', required=True)
p.add_argument('--receita', type=Path, required=True)
a = p.parse_args()
wt = Path(a.worktree).resolve()
clone = validar(wt)
if clone != Path.cwd().resolve() or clone == wt:
    raise SystemExit('Execute na raiz do clone e use um worktree da issue vinculado a ele.')
branch = subprocess.run(['git', '-C', str(wt), 'branch', '--show-current'], text=True, capture_output=True, check=True).stdout.strip()
if not branch.startswith(f'{a.number}-'):
    raise SystemExit('Branch não corresponde à issue')
body = Path(a.body_file).read_text(encoding='utf-8').rstrip('\n')
if re.findall(r'(?m)^Refs #(\d+)[ \t]*$', body) != [str(a.number)]:
    raise SystemExit('Corpo precisa de Refs #<issue>')
if not re.match(r'^(feat|fix|docs|refactor|test|chore|perf|build|ci)(\([^)]+\))?: .+', a.title):
    raise SystemExit('Título precisa seguir tipo(escopo): ação')
guard = Path(__file__).with_name('voz-guard.sh')
subprocess.run(['bash', str(guard), a.body_file], check=True, capture_output=True)
subprocess.run(['bash', str(guard), '-'], input=a.title, text=True, check=True, capture_output=True)
subprocess.run([sys.executable, str(Path(__file__).with_name('receita-guard.py')), a.body_file], check=True)
i = issue(a.number)
if i['state'] != 'OPEN' or not i['assignees'] or not i['labels'] or not i.get('milestone'):
    raise SystemExit('Issue sem assignee, label ou milestone; rode metadados.py claim ao pegar a tarefa')
item_for(i['url'])
subprocess.run([sys.executable, str(guard.with_name('receita-guard.py')), '--entrega', str(a.receita)], check=True)
texto = a.receita.read_text()
exigir(texto.count('## Receita de teste') == 1 and f'**Branch** `{branch}`' in texto and str(wt) in texto,
       'Receita deve corresponder a um worktree e uma branch')
exigir(not git('status', '--porcelain', wt=wt), 'Há alterações sem commit')
sha = git('rev-parse', 'HEAD', wt=wt)
commits = git('log', '--reverse', '--format=%H%n%B', 'origin/main..'+sha, wt=wt)
exigir(commits, 'Sem commits da tarefa')
dados = [sha, branch, a.title, body, sorted(x['login'] for x in i['assignees']),
         sorted(x['name'] for x in i['labels']), i['milestone']['title']]
campos = dict(Responsáveis=dados[4], Labels=dados[5], Milestone=dados[6], Project=PROJECT_TITLE)
previa = (f'# Issue #{a.number}\n\n{texto.rstrip()}\n\n## Commits originais\n\n{commits}\n\n'
          f'## PR para main\n\n{a.title}\n\n{body}\n\n## Propriedades\n\n'
          + '\n'.join(f'**{k}** {v}' for k,v in campos.items()))
with controle() as (base, salvar):
    t = tarefa(base, a.number)
    exigir(t['branch'] == branch and t['wt'] == str(wt), 'Worktree não registrado')
    t['previa'] = dict(dados=dados, texto=previa, id=hash_json([dados, previa]))
    t.pop('pendente', None)
    salvar()
    print('Prévia registrada para a entrega', a.number, t['previa']['id'])
