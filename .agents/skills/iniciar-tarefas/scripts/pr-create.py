#!/usr/bin/env python3
"""Abre um PR por issue para main, com prévia e verificação após escrita."""
import argparse
import json
import re
import subprocess
import sys
from repositorio import validar
from pathlib import Path
from projeto import REPO, gh, issue, item_for
from metadados import PROJECT_TITLE, sync_pr

p = argparse.ArgumentParser()
p.add_argument('worktree')
p.add_argument('number', type=int)
p.add_argument('--title', required=True)
p.add_argument('--body-file', required=True)
p.add_argument('--execute', action='store_true')
p.add_argument('--teste-aprovado', action='store_true')
p.add_argument('--texto-aprovado', action='store_true')
a = p.parse_args()
if a.execute and not (a.teste_aprovado and a.texto_aprovado):
    p.error('A abertura exige aceite do teste manual e aprovação posterior do título e da descrição.')
wt = Path(a.worktree).resolve()
clone = validar(wt)
if clone != Path.cwd().resolve() or clone == wt:
    raise SystemExit('Execute na raiz do clone e use um worktree da issue vinculado a ele.')
branch = subprocess.run(['git', '-C', str(wt), 'branch', '--show-current'], text=True, capture_output=True, check=True).stdout.strip()
if not branch.startswith(f'{a.number}-'):
    raise SystemExit('Branch não corresponde à issue')
body = Path(a.body_file).read_text(encoding='utf-8')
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
campos = 'number,url,state,isDraft,isCrossRepository,baseRefName,title,body,headRefOid'
existing = gh('pr', 'list', '--repo', REPO, '--head', branch, '--state', 'all', '--json', campos, json_out=True)
if len(existing) > 1: raise SystemExit('Mais de um PR na branch; investigar')
if existing and (not existing[0]['isDraft'] or existing[0]['isCrossRepository'] or existing[0]['state'] != 'OPEN' or existing[0]['baseRefName'] != 'main'):
    raise SystemExit('Exige rascunho interno aberto para main. Confira antes de qualquer push.')
if not a.execute:
    print(f'DRY RUN: rascunho de PR {branch} -> main para {i["url"]}\n{a.title}\n{body}')
    print(json.dumps({'responsáveis': [x['login'] for x in i['assignees']],
                      'labels': [x['name'] for x in i['labels']],
                      'Project': PROJECT_TITLE, 'milestone': i['milestone']['title']}, ensure_ascii=False))
    raise SystemExit(0)

sha = subprocess.check_output(['git', '-C', str(wt), 'rev-parse', 'HEAD'], text=True).strip()
remoto = subprocess.check_output(['git', '-C', str(wt), 'ls-remote', '--exit-code', '--heads',
                                  'origin', f'refs/heads/{branch}'], text=True)
if remoto.split() != [sha, f'refs/heads/{branch}']:
    raise SystemExit('SHA remoto diverge do HEAD local. Confira o push.')

def conferir_texto(pr):
    return pr['title'] == a.title and pr['body'].replace('\r\n', '\n') == body

if existing:
    pr = existing[0]
    if pr['headRefOid'] != sha: raise SystemExit('SHA do PR diverge do HEAD local')
    if not conferir_texto(pr):
        gh('pr', 'edit', str(pr['number']), '--repo', REPO, '--title', a.title, '--body-file', a.body_file)
        pr = gh('pr', 'view', str(pr['number']), '--repo', REPO, '--json', campos, json_out=True)
        if not conferir_texto(pr) or pr['headRefOid'] != sha:
            raise SystemExit('Atualização do PR inconclusiva. Releia antes de tentar de novo.')
    sync_pr(argparse.Namespace(issue=a.number, pr=pr['number'], execute=a.execute))
    print(pr['url'])
    raise SystemExit(0)
cmd = ['gh', 'pr', 'create', '--draft', '--repo', REPO, '--base', 'main', '--head', branch, '--title', a.title, '--body-file', a.body_file,
       '--milestone', i['milestone']['title'], '--project', PROJECT_TITLE]
for assignee in i['assignees']: cmd += ['--assignee', assignee['login']]
for label in i['labels']: cmd += ['--label', label['name']]
proc = subprocess.run(cmd, cwd=wt, text=True, capture_output=True)
after = gh('pr', 'list', '--repo', REPO, '--head', branch, '--state', 'all', '--json', campos, json_out=True)
if (len(after) != 1 or not after[0]['isDraft'] or after[0]['isCrossRepository'] or after[0]['baseRefName'] != 'main' or after[0]['state'] != 'OPEN'
        or after[0]['headRefOid'] != sha or not conferir_texto(after[0])):
    raise SystemExit(f'PR inconclusivo: {proc.stderr.strip()}; leia o GitHub antes de tentar de novo')
sync_pr(argparse.Namespace(issue=a.number, pr=after[0]['number'], execute=True))
print(after[0]['url'])
