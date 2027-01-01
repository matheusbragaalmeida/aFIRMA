#!/usr/bin/env python3
"""Controle local da FIRMA. Execute na raiz do clone, em Bash ou WSL."""
import argparse
import fcntl
import hashlib
import json
import os
import re
import secrets
import subprocess
import tempfile
from contextlib import contextmanager
from pathlib import Path

import ambientes as docker
from ambientes import exigir, executar
from projeto import gh, REPO
from repositorio import validar


def hash_json(obj):
    return hashlib.sha256(json.dumps(obj, sort_keys=True).encode()).hexdigest()


def guardar(arquivo, estado):
    with tempfile.NamedTemporaryFile('w', dir=arquivo.parent, delete=False) as tmp:
        json.dump(estado, tmp, ensure_ascii=False, indent=2)
        tmp.flush()
        os.fsync(tmp.fileno())
    os.replace(tmp.name, arquivo)


@contextmanager
def controle(inicial=False):
    clone = Path.cwd().resolve()
    exigir(validar(clone) == clone, 'Execute no clone principal pelo Git de origem')
    pasta = Path.home()/'.local/state/afirma'/hash_json(str(clone))[:20]
    pasta.mkdir(parents=True, mode=0o700, exist_ok=True)
    with (pasta/'controle.lock').open('a') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        arquivo = pasta/'ciclo.json'
        base = json.loads(arquivo.read_text()) if arquivo.exists() else {'tarefas': {}}
        exigir(inicial or base.get('aprovado'), 'Primeiro apresente e aprove o inventário de ciclo.py entrada')
        def salvar():
            guardar(arquivo, base)
        yield base, salvar


def git(*args, wt='.'):
    return executar('git', '-C', str(wt), *args)


def ancestral(sha):
    return subprocess.run(['git', 'merge-base', '--is-ancestor', sha, 'origin/main']).returncode == 0


def worktrees():
    itens = []
    for trecho in git('worktree', 'list', '--porcelain', '-z').split('\0\0'):
        if not trecho:
            continue
        info = dict((s.partition(' ')[0], s.partition(' ')[2]) for s in trecho.split('\0') if s)
        itens.append(info)
    return itens


def legado(n):
    consulta = """query($n:Int!) {
      repository(owner:"matheusbragaalmeida",name:"aFIRMA"){
        issue(number:$n){
          state closedByPullRequestsReferences(first:2){
            nodes {number merged baseRefName headRefName mergeCommit{oid} repository{nameWithOwner}}
          }
        }
      }
    }"""
    resposta = gh('api', 'graphql', '-f', 'query='+consulta, '-F', f'n={n}', json_out=True)
    issue = resposta['data']['repository']['issue']
    if not issue:
        return None
    prs = issue['closedByPullRequestsReferences']['nodes']
    return dict(issue=n, estado=issue['state'], prs=prs)


def classificar_projetos(inv):
    projetos = inv['projetos'] = {}
    cache = {}
    for v in inv['objetos'].values():
        if not (v.get('projeto') and v.get('pasta')):
            continue
        item = projetos.setdefault(v['projeto'], {'origens': [], 'proposta': []})
        if v['pasta'] not in item['origens']:
            item['origens'].append(v['pasta'])
    for projeto, item in projetos.items():
        origens = sorted(item['origens'])
        item['origens'] = origens
        numeros = set()
        for pasta in origens:
            if not re.search(r'(?:^|[/\\])(?:afirma-\d+|worktrees[/\\]\d+-[^/\\]+)$', pasta):
                continue
            fim = pasta.replace('\\', '/').rstrip('/').split('/')[-1]
            m = re.fullmatch(r'(?:afirma-)?([1-9]\d*)(?:-.*)?', fim)
            if m:
                numeros.add(m[1])
        for n in sorted(numeros):
            if n not in cache:
                cache[n] = legado(n)
        item['vínculos'] = [cache[n] for n in sorted(numeros)]
        if len(origens) != 1 or len(numeros) != 1:
            continue
        n = next(iter(numeros))
        if not re.fullmatch(rf'(?:(?:qa|guia|prova|ensaio){n}|firma{n}(?:guia|ensaio|restauro))', projeto):
            continue
        dados = cache[n]
        if not dados or dados['estado'] != 'CLOSED' or len(dados['prs']) != 1:
            continue
        pr = dados['prs'][0]
        if (pr['repository']['nameWithOwner'] == REPO and pr['merged'] and pr['baseRefName'] == 'main'
                and pr['headRefName'].startswith(n+'-') and pr['mergeCommit'] and ancestral(pr['mergeCommit']['oid'])):
            item['proposta'] = docker.legados(inv, projeto)
            for k in item['proposta']:
                inv['objetos'][k]['ação'] = 'remover só com aprovação explícita do projeto e dos dados'


def plano():
    inv = docker.inventario()
    inv['branches'] = git('for-each-ref', '--format=%(refname:short) %(objectname)', 'refs/heads/').splitlines()
    inv['worktrees'] = worktrees()
    inv['base'] = git('rev-parse', 'origin/main')
    inv['propostas'] = []
    for wt in inv['worktrees']:
        pasta = Path(wt['worktree'])
        branch = wt.get('branch', '').removeprefix('refs/heads/')
        wt['ação'] = 'preservar'
        if not pasta.is_dir() or 'prunable' in wt or 'locked' in wt:
            wt['ação'] = 'investigar no Git de origem'
            continue
        wt['alterações'] = git('status', '--porcelain', '--ignored', wt=pasta).splitlines()
        m = re.match(r'^(\d+)-', branch)
        if not m or pasta.parent != Path.cwd().parent/'worktrees':
            continue
        prs = listar_prs(branch)
        wt['prs'] = prs
        if len(prs) != 1 or not integrado(prs[0], branch, wt['HEAD']) or wt['alterações']:
            continue
        wt['ação'] = 'propor remoção da branch e do worktree após aprovação'
        inv['propostas'].append(branch)
    for k, obj in inv['objetos'].items():
        projeto = obj['projeto'] or ''
        nomes = [obj['nome'] or '', *obj.get('tags', [])]
        if any(n.lstrip('/').startswith('mysong') for n in nomes):
            acao = 'externo, ignorar'
        elif projeto == docker.PRINCIPAL:
            acao = 'permanente, preservar'
        elif obj['uso']:
            acao = 'em uso, preservar'
        else:
            acao = 'investigar origem e exclusividade, preservar'
        obj['ação'] = acao
    classificar_projetos(inv)
    return inv


def listar_prs(branch):
    return gh('pr', 'list', '--repo', REPO, '--head', branch, '--state', 'all',
              '--json', 'number,url,state,baseRefName,headRefName,headRefOid,isCrossRepository,mergeCommit',
              json_out=True)


def integrado(pr, branch, sha):
    return (pr['state'] == 'MERGED' and pr['baseRefName'] == 'main' and not pr['isCrossRepository']
            and pr['headRefName'] == branch and pr['headRefOid'] == sha and pr.get('mergeCommit')
            and ancestral(pr['mergeCommit']['oid']) and ancestral(sha))


def sincronizar():
    # Só guardar automaticamente conteúdo já presente, arquivo a arquivo, na mesma revisão integrada.
    exigir(ancestral('HEAD') and ancestral('main'), 'Histórico local inédito. Preserve e informe.')
    if git('status', '--porcelain'):
        exigir(not git('diff', '--cached', '--name-only'), 'Índice alterado. Preserve e informe.')
        novos = git('ls-files', '--others', '--exclude-standard', '-z').strip('\0').split('\0')
        novos = [p for p in novos if p]
        modificados = git('diff', '--name-only', '-z').strip('\0').split('\0')
        modificados = [p for p in modificados if p]
        destino = None
        for revisao in git('rev-list', '--max-count=50', 'origin/main').splitlines():
            if modificados and git('--literal-pathspecs', 'diff', '--name-only', revisao, '--', *modificados):
                continue
            if all(Path(p).is_file() and not Path(p).is_symlink() and
                   git('hash-object', '--', p) == git('rev-parse', '--verify', f'{revisao}:{p}')
                   for p in novos if git('--literal-pathspecs', 'ls-tree', revisao, '--', p)) and all(
                       git('--literal-pathspecs', 'ls-tree', revisao, '--', p) for p in novos):
                destino = revisao
                break
        exigir(destino, 'Conteúdo local inédito ou incerto. Preserve e informe.')
        print('Cópia integrada em', destino, git('stash', 'push', '-u', '-m', 'Cópia integrada '+destino))
    if git('branch', '--show-current') != 'main':
        exigir(ancestral('HEAD'), 'Branch principal contém commits inéditos')
        git('switch', '--no-overwrite-ignore', 'main')
    exigir(ancestral('main'), 'main local divergiu. Preserve os commits.')
    git('merge', '--ff-only', '--no-overwrite-ignore', 'origin/main')
    conferir_main()


def conferir_main():
    exigir(git('branch', '--show-current') == 'main' and not git('status', '--porcelain')
           and git('rev-parse', 'HEAD') == git('rev-parse', 'origin/main'),
           'Exige main limpa e sincronizada')


def retirar_git(t):
    wt = Path(t['wt'])
    branch = t['branch']
    exigir(wt.parent == Path.cwd().parent/'worktrees' and not wt.is_symlink()
           and wt.resolve() == wt and branch.startswith(str(t['issue'])+'-'), 'Destino Git inválido')
    exigir(ancestral(t['sha']), 'Revisão não integrada')
    if wt.exists():
        exigir(validar(wt) == Path.cwd() and git('branch', '--show-current', wt=wt) == branch
               and git('rev-parse', 'HEAD', wt=wt) == t['sha']
               and not git('status', '--porcelain', '--ignored', wt=wt),
               'Worktree alterado, com arquivos ignorados ou de outra tarefa')
        git('worktree', 'remove', str(wt))
    exigir(not any(w['worktree'] == str(wt) for w in worktrees()), 'Worktree ainda registrado')
    ref = 'refs/heads/'+branch
    if git('for-each-ref', '--format=%(refname)', ref):
        exigir(git('rev-parse', ref) == t['sha'] and not any(w.get('branch') == ref for w in worktrees()),
               'Branch alterada ou em uso')
        git('update-ref', '-d', ref, t['sha'])
    exigir(not wt.exists() and not git('for-each-ref', '--format=%(refname)', ref), 'Git pendente')
    print('Worktree e branch encerrados', branch)


def tarefa(base, n):
    t = base['tarefas'].get(str(n))
    exigir(t and not t.get('fim'), f'Cadastre ou confira a tarefa #{n}')
    return t


def registrar(base, n, pasta):
    conferir_main()
    wt = Path(pasta).resolve()
    branch = git('branch', '--show-current', wt=wt)
    exigir(not any(t.get('estado') == 'integrada' and not t.get('fim') for t in base['tarefas'].values()),
           'Encerre primeiro as integrações pendentes anunciadas na entrada')
    exigir(n > 0 and wt.parent == Path.cwd().parent/'worktrees' and validar(wt) == Path.cwd()
           and branch.startswith(f'{n}-'), 'Use o worktree exclusivo da issue')
    tarefas = base['tarefas']
    anterior = tarefas.get(str(n))
    if anterior:
        exigir(anterior['wt'] == str(wt) and anterior['branch'] == branch and not anterior.get('fim'),
               'Registro divergente ou concluído')
        return
    exigir(all(t['wt'] != str(wt) or t.get('fim') for t in tarefas.values()), 'Worktree compartilhado')
    tarefas[str(n)] = dict(issue=n, wt=str(wt), branch=branch, ambientes=[])


def isolado(base, t, a, salvar):
    exigir(a.motivo.strip() and a.avisado, 'Explique antes a necessidade do isolamento')
    exigir(not any(e['slot'] == a.slot for x in base['tarefas'].values() if not x.get('fim')
                   for e in x['ambientes']), 'Slot já reservado')
    token = secrets.token_hex(8)
    arquivos = a.compose or ['compose.dev.yaml']
    exigir(all(re.fullmatch(r'compose[\w.-]*\.ya?ml', f) for f in arquivos), 'Compose inválido')
    ambiente = dict(slot=a.slot, arquivos=arquivos, motivo=a.motivo, token=token,
                    motor=docker.inventario()['motor'], classe='temporário',
                    projeto=f"afirma-qa-{t['issue']}-{token}")
    t['ambientes'].append(ambiente)
    salvar()
    try:
        docker.subir(t['wt'], ambiente)
    finally:
        ambiente['recursos'] = docker.vinculados(docker.inventario(), ambiente)
        salvar()


def consultar(t):
    if not t.get('pr'):
        return 'publicação pendente' if t.get('aceito') else 'em trabalho'
    prs = listar_prs(t['branch'])
    exigir(len(prs) == 1 and prs[0]['number'] == t['pr'], 'PR divergente')
    pr = prs[0]
    if integrado(pr, t['branch'], t['sha']):
        return 'integrada'
    if pr['state'] != 'OPEN' or pr['headRefOid'] != t['sha']:
        return 'revisão alterada ou integração não comprovada'
    runs = gh('run', 'list', '--repo', REPO, '--workflow', 'ci-cd.yml', '--event', 'pull_request',
              '--commit', t['sha'], '--branch', t['branch'], '--limit', '1',
              '--json', 'status,conclusion,url,databaseId', json_out=True)
    if not runs:
        return 'PR aberto, CI não confirmada'
    run = runs[0]
    falhas = []
    if run['conclusion'] == 'failure':
        jobs = gh('run', 'view', str(run['databaseId']), '--repo', REPO, '--json', 'jobs', json_out=True)
        falhas = [j['name'] for j in jobs['jobs'] if j['conclusion'] == 'failure']
    return f"PR {pr['url']}, CI {run['conclusion'] or run['status']} {run['url']} {' '.join(falhas)}"


def auditar(base):
    conferir_main()
    inv = None
    for t in base['tarefas'].values():
        if not t.get('fim'):
            continue
        exigir(not Path(t['wt']).exists() and not git('for-each-ref', '--format=%(refname)',
               'refs/heads/'+t['branch']), f"Git pendente #{t['issue']}")
        for e in t['ambientes']:
            inv = inv or docker.inventario()
            exigir(not docker.vinculados(inv, e), 'Docker pendente')
    print('main sincronizada', git('rev-parse', 'HEAD'))


def entrada(base, salvar, deps):
    sincronizar()
    for n, t in base['tarefas'].items():
        if t.get('fim'):
            continue
        try:
            t['estado'] = consultar(t)
        except (SystemExit, subprocess.CalledProcessError) as erro:
            t['estado'] = f'consulta pendente {erro}'
        print(f"#{n} {t['estado']}", '· anunciar e encerrar' if t['estado'] == 'integrada' else '· preservar')
    salvar()
    for dep in deps:
        situacao = gh('api', f'repos/{REPO}/issues/{dep}', json_out=True)
        exigir(situacao['state'] == 'closed' and situacao.get('state_reason') == 'completed',
               f'Dependência #{dep} pendente. Avise antes de prosseguir.')


def encerrar(base, t, salvar):
    exigir(consultar(t) == 'integrada' and t.get('aceito') and t.get('publicado') == t['aceito']
           and t['previa']['dados'][0] == t['sha'], 'Merge da revisão aceita não confirmado. Preserve o ambiente.')
    sincronizar()
    print(f"Limpando #{t['issue']} antes da próxima tarefa", flush=True)
    if t.get('principal'):
        exigir(not any(x != t and x.get('principal') for x in base['tarefas'].values()),
               'Outro teste depende de 8081')
        docker.principal(Path.cwd(), t['principal'])
        t['principal'] = []
        salvar()
    if t['ambientes']:
        inv = docker.inventario()
        for e in t['ambientes']:
            exigir('recursos' in e, 'Cadastro Docker incompleto. Preserve o ambiente.')
            docker.conferir_exclusividade(inv, e)
    for e in t['ambientes']:
        exigir(e['projeto'] == f"afirma-qa-{t['issue']}-{e['token']}" and not any(
            x != t and any(outro['token'] == e['token'] for outro in x['ambientes'])
            for x in base['tarefas'].values()), 'Ambiente de outra tarefa ou compartilhado')
        docker.limpar(e)
    retirar_git(t)
    t['fim'] = git('rev-parse', 'origin/main')
    auditar(base)
    salvar()
    print(f"#{t['issue']} encerrada e auditada")


def main():
    p = argparse.ArgumentParser(description=__doc__)
    cmd = p.add_subparsers(dest='acao', required=True)
    iniciar = cmd.add_parser('entrada')
    iniciar.add_argument('--depende', action='append', type=int, default=[])
    iniciar.add_argument('--issue', type=int)
    cmd.add_parser('inventario')
    cmd.add_parser('auditar')
    aprovar = cmd.add_parser('aprovar')
    aprovar.add_argument('plano')
    aprovar.add_argument('--remover', action='append', default=[])
    aprovar.add_argument('--remover-projeto', action='append', default=[])
    for nome in ('registrar', 'isolado', 'principal', 'encerrar'):
        q = cmd.add_parser(nome)
        q.add_argument('issue', type=int)
        if nome == 'registrar':
            q.add_argument('wt')
        if nome == 'principal':
            q.add_argument('servicos', nargs='+')
        if nome == 'isolado':
            q.add_argument('slot', type=int, choices=range(2, 10))
            q.add_argument('--motivo', required=True)
            q.add_argument('--avisado', action='store_true')
            q.add_argument('--compose', action='append')
    a = p.parse_args()
    with controle(a.acao in ('entrada', 'inventario', 'aprovar')) as (base, salvar):
        if a.acao in ('entrada', 'inventario', 'aprovar', 'encerrar', 'auditar'):
            git('fetch', 'origin', 'refs/heads/main:refs/remotes/origin/main')
        if a.acao == 'inventario' or not base.get('aprovado'):
            inv = plano()
            codigo = hash_json(inv)
            if a.acao != 'aprovar':
                base['plano'] = codigo
                salvar()
                print(json.dumps(inv, ensure_ascii=False, indent=2))
                print('Plano', codigo)
                if not base.get('aprovado'):
                    raise SystemExit('Apresente o plano e aguarde autorização específica, sem remover nada.')
                return
            exigir(codigo == a.plano == base.get('plano') and set(a.remover) <= set(inv['propostas']),
                   'Plano divergente ou remoção não proposta')
            projetos = set(a.remover_projeto)
            exigir(all(inv['projetos'].get(nome, {}).get('proposta') for nome in projetos),
                   'Projeto fora do plano aprovado')
            for nome in sorted(projetos):
                docker.retirar_legado(inv, nome)
            for wt in inv['worktrees']:
                branch = wt.get('branch', '').removeprefix('refs/heads/')
                if branch in a.remover:
                    retirar_git(dict(issue=int(branch.split('-')[0]), wt=wt['worktree'],
                                     branch=branch, sha=wt['HEAD']))
            base['aprovado'] = codigo
            salvar()
            print('Plano inicial registrado. Rode entrada.')
            return
        if a.acao == 'entrada':
            if a.issue:
                bloqueios = gh('api', f'repos/{REPO}/issues/{a.issue}/dependencies/blocked_by?per_page=100',
                              json_out=True)
                exigir(len(bloqueios) < 100 and all(x['repository_url'].endswith('/'+REPO) for x in bloqueios),
                       'Confira as dependências externas ou lista truncada antes de continuar.')
                a.depende.extend(x['number'] for x in bloqueios)
            entrada(base, salvar, set(a.depende))
        elif a.acao == 'auditar':
            auditar(base)
        elif a.acao == 'registrar':
            registrar(base, a.issue, a.wt)
            salvar()
        elif a.acao == 'aprovar':
            raise SystemExit('O saneamento inicial já foi aprovado')
        else:
            t = tarefa(base, a.issue)
            if a.acao == 'encerrar':
                encerrar(base, t, salvar)
                return
            exigir(validar(Path(t['wt'])) == Path.cwd() and git('branch', '--show-current', wt=t['wt'])
                   == t['branch'], 'Confira o worktree da tarefa')
            if a.acao == 'isolado':
                isolado(base, t, a, salvar)
            else:
                exigir(not any(x.get('principal') and x != t for x in base['tarefas'].values()),
                       '8081 reservado para outra entrega')
                t['principal'] = sorted(set(t.get('principal', [])) | set(a.servicos))
                salvar()
                docker.principal(t['wt'], t['principal'])


if __name__ == '__main__':
    main()
