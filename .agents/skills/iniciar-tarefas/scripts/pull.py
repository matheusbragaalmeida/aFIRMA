#!/usr/bin/env python3
"""Captura contexto verificável de uma issue em arquivos do lote."""
import argparse
import json
import subprocess
import sys
from repositorio import validar
from pathlib import Path
from projeto import REPO, gh, issue, item_for

p=argparse.ArgumentParser()
p.add_argument('number',type=int)
p.add_argument('--clone',required=True)
p.add_argument('--lote-dir',required=True)
a=p.parse_args()
repo=validar(a.clone)
root=Path(a.lote_dir).resolve()
if not Path(a.lote_dir).is_absolute() or any((p/'.git').exists() for p in (root, *root.parents)):
    raise SystemExit('Indique uma pasta privada absoluta fora de qualquer repositório.')
out=root/str(a.number)
if out.exists() and any(out.iterdir()): raise SystemExit(f'Pacote já existe em {out}; leia antes de recapturar')
i=issue(a.number)
item=item_for(i['url'])
triage=subprocess.run([sys.executable,str(Path(__file__).with_name('triagem.py')),str(a.number),str(repo)],text=True,capture_output=True)
if triage.returncode: raise SystemExit(triage.stderr.strip())
t=json.loads(triage.stdout)
if t['status'] != item.get('status') or t['issue']['state'] != i['state']:
    raise SystemExit('Estado mudou durante a captura. Refaça a triagem.')
comments=gh('issue','view',str(a.number),'--repo',REPO,'--json','comments',json_out=True)['comments']
sha=subprocess.run(['git','-C',str(repo),'rev-parse','origin/main'],text=True,capture_output=True,check=True).stdout.strip()
meta={'number':a.number,'url':i['url'],'title':i['title'],'state':i['state'],'status':item.get('status'),'assignees':[x['login'] for x in i['assignees']],'labels':[x['name'] for x in i['labels']],'milestone':(i.get('milestone') or {}).get('title'),'triage':t,'base_sha':sha,'repo':str(repo)}
lines=[f'# #{a.number} {i["title"]}', '',f'URL: {i["url"]}',f'Status: {meta["status"]}',f'Assignees: {", ".join(meta["assignees"])}',f'Labels: {", ".join(meta["labels"])}',f'Milestone: {meta["milestone"] or "(nenhum)"}',f'Triagem: {t["veredito"]}','','## Descrição','',i['body'] or '(sem descrição)','','## Comentários','']
for c in comments:
    lines.extend([f'### {(c.get("author") or {}).get("login", "conta removida")} em {c["createdAt"]}','',c['body'],''])
out.mkdir(mode=0o700,parents=True,exist_ok=True)
(out/'fila.md').write_text('\n'.join(lines), encoding='utf-8')
(out/'meta.json').write_text(json.dumps(meta,ensure_ascii=False,indent=2)+'\n', encoding='utf-8')
print(out)
