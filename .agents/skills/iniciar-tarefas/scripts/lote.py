#!/usr/bin/env python3
"""Telemetria persistente, isolada por sessão, uma entrada por issue."""
import argparse
import datetime as dt
import json
import os
import re
import tempfile
import sys
from pathlib import Path
from zoneinfo import ZoneInfo

from repositorio import registros

SESSION = os.environ.get('CODEX_THREAD_ID') or os.environ.get('AFIRMA_SESSION_ID') or 'desconhecida'

def now(): return dt.datetime.now(dt.timezone.utc).isoformat()

def validar_modelo(modelo):
    """Confere a forma do identificador sem tentar adivinhar o executor."""
    nome = modelo.rsplit('/', 1)[-1].lower()
    if (not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9._:/+-]*', modelo)
            or not re.search(r'[a-z]', nome) or not re.search(r'[0-9]', nome)):
        raise argparse.ArgumentTypeError('Informe o identificador completo do modelo, com nome e versão.')
    if nome.startswith('gpt') and not re.fullmatch(r'gpt-\d+\.\d+(?:\.\d+)*-[a-z][a-z0-9._+-]*', nome):
        raise argparse.ArgumentTypeError('Para GPT, informe a versão completa e a variante do executor, como gpt-6.3-Astra.')
    return modelo

def indicador(tarefas, campo):
    valores = [t[campo] for t in tarefas.values() if campo in t]
    total = sum(valores) if valores else '?'
    return f'{total} ({len(valores)}/{len(tarefas)} issues com registro)'

def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix='.lote-')
    try:
        with os.fdopen(fd, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2); f.write('\n'); f.flush(); os.fsync(f.fileno())
        os.replace(tmp, path)
    finally:
        if os.path.exists(tmp): os.unlink(tmp)

def load(root, path, mutate=False, resume=False):
    p = Path(path).resolve()
    if root not in p.parents or not p.exists(): raise SystemExit('Lote inválido')
    data = json.loads(p.read_text(encoding='utf-8'))
    if mutate and data.get('closed'): raise SystemExit('Lote fechado')
    if mutate and not resume and data.get('session') != SESSION:
        raise SystemExit('Lote de outra sessão; use --retomar-sessao após verificar')
    if mutate and resume:
        data['session'] = SESSION
    return p, data

def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='cmd', required=True)
    v = sub.add_parser('validar-modelo'); v.add_argument('modelo', type=validar_modelo)
    n = sub.add_parser('new'); n.add_argument('--model', required=True, type=validar_modelo); n.add_argument('--effort', required=True, choices=('low','medium','high','xhigh','max','ultra'))
    t = sub.add_parser('task'); t.add_argument('file'); t.add_argument('issue', type=int)
    for key in ('status','pr','claim','base_sha','worktree','gate','ci','browser_proof','note'):
        t.add_argument('--'+key.replace('_','-'))
    for key in ('qa_rounds','ci_attempts','review_rounds','review_caught','worker_respawns'):
        t.add_argument('--'+key.replace('_','-'), type=int)
    r = sub.add_parser('relay'); r.add_argument('file'); r.add_argument('--why', required=True)
    cite = sub.add_parser('cite'); cite.add_argument('file'); cite.add_argument('name')
    c = sub.add_parser('close'); c.add_argument('file'); c.add_argument('--semana')
    s = sub.add_parser('show'); s.add_argument('file')
    b = sub.add_parser('baseline'); b.add_argument('--last', type=int, default=10)
    for x in (t,r,cite,c): x.add_argument('--retomar-sessao', action='store_true')
    a = ap.parse_args()
    if a.cmd == 'validar-modelo':
        return
    root = registros('AFIRMA_LEDGER_DIR', 'afirma-lotes')
    if a.cmd == 'new':
        root.mkdir(parents=True, exist_ok=True)
        p = root / f'{dt.datetime.now(ZoneInfo("America/Sao_Paulo")):%Y-%m-%d-%H%M%S}-{os.getpid()}.json'
        save(p, {'created':now(), 'closed':None, 'session':SESSION, 'model':a.model, 'effort':a.effort, 'relay_stops':[], 'cited':[], 'tasks':{}})
        print(p); return
    if a.cmd == 'baseline':
        if a.last < 1:
            raise SystemExit('Informe --last positivo')
        files = sorted(root.glob('*.json'))[-a.last:]
        for f in files:
            d=json.loads(f.read_text(encoding='utf-8')); tasks=d.get('tasks',{})
            estado = 'fechado' if d.get('closed') else 'aberto'
            print(f'{f.name}\t{d.get("model")}\t{d.get("effort")}\t{estado}\tissues={len(tasks)}'
                  f'\trelays={len(d.get("relay_stops", []))}\tqa={indicador(tasks, "qa_rounds")}'
                  f'\tci={indicador(tasks, "ci_attempts")}\tachados={indicador(tasks, "review_caught")}')
        return
    mutate = a.cmd not in ('show',)
    p, data = load(root, a.file, mutate, getattr(a,'retomar_sessao',False))
    if a.cmd == 'task':
        key=str(a.issue)
        if a.issue < 1:
            raise SystemExit('Número de issue inválido')
        if a.worktree:
            if not Path(a.worktree).is_absolute():
                raise SystemExit('Worktree exige caminho absoluto')
            a.worktree = str(Path(a.worktree).resolve())
        for other in root.glob('*.json'):
            lote = data if other.resolve() == p else json.loads(other.read_text(encoding='utf-8'))
            if lote.get('closed'):
                continue
            for numero, tarefa in lote['tasks'].items():
                if numero == key:
                    if other.resolve() != p:
                        raise SystemExit(f'Issue já registrada em {other}; retome ou consolide antes')
                elif a.worktree and tarefa.get('worktree') and Path(tarefa['worktree']).resolve() == Path(a.worktree):
                    raise SystemExit(f'Worktree reservado para #{numero} em {other}')
        row=data['tasks'].setdefault(key, {'issue':a.issue})
        for k in ('status','pr','claim','base_sha','worktree','gate','ci','browser_proof','note','qa_rounds','ci_attempts','review_rounds','review_caught','worker_respawns'):
            v=getattr(a,k)
            if v is not None:
                if isinstance(v,int) and v<0: raise SystemExit('Contador negativo')
                row[k]=v
        row['updated']=now()
        if a.note:
            row.setdefault('historico', []).append({'at':row['updated'], 'session':SESSION, 'note':a.note})
    elif a.cmd == 'relay': data['relay_stops'].append({'at':now(),'why':a.why})
    elif a.cmd == 'cite':
        if a.name not in data['cited']: data['cited'].append(a.name)
    elif a.cmd == 'close':
        if data['tasks']:
            from ciclo import controle, auditar, exigir, git
            with controle() as (base, _):
                git('fetch', 'origin', 'refs/heads/main:refs/remotes/origin/main')
                auditar(base)
                for n, tarefa in data['tasks'].items():
                    registro = base['tarefas'].get(n, {})
                    exigir(registro.get('fim') and registro.get('wt') == tarefa.get('worktree'),
                           f'Encerramento local pendente #{n}')
            if not a.semana: raise SystemExit('Fechamento exige --semana com relato narrativo')
            import subprocess
            subprocess.run([sys.executable,str(Path(__file__).with_name('semana.py')),'check','--lote',str(p),'--file',a.semana],check=True)
        data['closed']=now()
    if mutate: save(p,data)
    print(json.dumps(data,ensure_ascii=False,indent=2))
if __name__=='__main__': main()
