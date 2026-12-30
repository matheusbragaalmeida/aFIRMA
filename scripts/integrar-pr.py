"""Executado pela fila de main. Nunca importa código ou artefatos do PR."""
import hashlib
import json
import os
import re
import subprocess
import time
from urllib.parse import quote

REPO = 'matheusbragaalmeida/aFIRMA'
CI = 'ci-cd.yml'


def api(rota, metodo='GET', **dados):
    cmd = ['gh', 'api', f'repos/{REPO}/{rota}', '-X', metodo]
    if dados:
        cmd.extend(['--input', '-'])
    resposta = subprocess.check_output(cmd, input=json.dumps(dados) if dados else None, text=True)
    return json.loads(resposta) if resposta.strip() else None


def exigir(ok, mensagem):
    if not ok:
        raise SystemExit(mensagem)


def resumo(pr):
    # Mesmo formato de pr-create.py. O SHA fixa a árvore, os pais e todas as mensagens.
    campos = [pr['head']['sha'], pr['head']['ref'], pr['title'],
              pr['body'].replace('\r\n', '\n'), sorted(a['login'] for a in pr['assignees']),
              sorted(a['name'] for a in pr['labels']), pr['milestone']['title']]
    return hashlib.sha256(json.dumps(campos, sort_keys=True).encode()).hexdigest()


def conferir(pr, sha, autor):
    exigir(pr['state'] == 'open' and not pr['draft'] and pr['base']['ref'] == 'main'
           and pr['head']['repo']['full_name'] == REPO and pr['head']['sha'] == sha
           and pr['user']['login'] == autor, 'Origem, autor, destino ou revisão divergente')
    registros = api(f'commits/{sha}/statuses?per_page=100')
    aceite = next((s for s in registros if s['context'] == f"afirma/aceite/{pr['number']}"), None)
    exigir(aceite and aceite['state'] == 'success' and aceite['creator']['login'] == autor
           and aceite['description'] == resumo(pr), 'Aceite ausente ou conteúdo alterado')


def dependencias(pr):
    return set(re.findall(r'(?m)^Depende de #([1-9]\d*)[ \t]*\r?$', pr['body'] or ''))


def ultima_ci(pr):
    branch = quote(pr['head']['ref'], safe='')
    runs = api(f"actions/workflows/{CI}/runs?event=pull_request&branch={branch}"
               f"&head_sha={pr['head']['sha']}&per_page=100")['workflow_runs']
    return next((r for r in runs if any(p['number'] == pr['number'] for p in r['pull_requests'])), None)


def liberar_dependentes(issue):
    pagina = 1
    while True:
        prs = api(f'pulls?base=main&state=open&per_page=100&page={pagina}')
        for pr in prs:
            if issue in dependencias(pr) and not pr['draft'] and (pr['head']['repo'] or {}).get('full_name') == REPO:
                ci = ultima_ci(pr)
                if ci and ci['conclusion'] == 'success':
                    api('actions/workflows/merge-ci.yml/dispatches', 'POST',
                        ref='main', inputs={'execucao': str(ci['id'])})
        if len(prs) < 100:
            break
        pagina += 1


def integrar(numero):
    rota = f'actions/runs/{numero}'
    ci = api(rota)
    exigir(ci['path'] == f'.github/workflows/{CI}' and ci['event'] == 'pull_request'
           and ci['status'] == 'completed' and ci['conclusion'] == 'success', 'CI inválida ou incompleta')
    if ci['head_repository']['full_name'] != REPO or len(ci['pull_requests']) != 1:
        return
    sha = ci['head_sha']
    n = int(ci['pull_requests'][0]['number'])
    pr = api(f'pulls/{n}')
    if pr['merged'] or pr['head']['sha'] != sha or pr['draft'] or pr['state'] != 'open':
        return
    autor = pr['user']['login']
    exigir(api(f'collaborators/{autor}/permission')['permission'] in ('admin', 'write', 'maintain')
           and pr['head']['ref'] == ci['head_branch'], 'Confira autoria e branch')
    conferir(pr, sha, autor)
    jobs = api(f'{rota}/jobs?per_page=100')
    exigir(len(jobs['jobs']) == jobs['total_count'] and
           any(j['name'] == 'Verificações do aFIRMA' and j['conclusion'] == 'success' for j in jobs['jobs'])
           and all(j['conclusion'] == 'success' or
                   (j['name'] == 'Publicar imagem' and j['conclusion'] == 'skipped')
                   for j in jobs['jobs']), 'Jobs pendentes ou sem sucesso')
    issue = re.match(r'([1-9]\d*)-', pr['head']['ref'])
    exigir(issue, 'Branch sem o número da issue')
    issue = issue[1]
    bloqueios = api(f'issues/{issue}/dependencies/blocked_by?per_page=100')
    exigir(len(bloqueios) < 100 and all(x['repository_url'].endswith('/'+REPO) for x in bloqueios),
           'Verifique dependências externas ou truncadas')
    for dep in dependencias(pr) | {str(x['number']) for x in bloqueios}:
        anterior = api(f'issues/{dep}')
        if anterior['state'] != 'closed' or anterior.get('state_reason') != 'completed':
            print(f'Aguardando #{dep}. As demais integrações continuam.')
            return
    # A guarda é lida da revisão confiável do workflow, nunca da branch candidata.
    guarda = subprocess.check_output([
        'gh', 'api', f"repos/{REPO}/contents/scripts/verificar-pr.py?ref={os.environ['GITHUB_SHA']}",
        '-H', 'Accept: application/vnd.github.raw+json'], text=True)
    subprocess.run(['python3', '-I', '-', str(n), sha], input=guarda, text=True, check=True)
    for tentativa in range(5):
        atual = api(f'pulls/{n}')
        if atual['mergeable'] is not None:
            break
        time.sleep(2)
    conferir(atual, sha, autor)
    exigir(atual['mergeable'] is True and atual['base']['sha'] == api('git/ref/heads/main')['object']['sha'],
           'Conflito ou base em atualização. Reexecute após conferir.')
    ultima = ultima_ci(atual)
    exigir(ultima and ultima['id'] == numero and ultima['conclusion'] == 'success',
           'Outra execução de CI substituiu esta')
    resultado = api(f'pulls/{n}/merge', 'PUT', sha=sha, merge_method='merge',
                    commit_title=f"Merge PR #{n} · {atual['title']}")
    exigir(resultado['merged'], 'Merge recusado pelo GitHub')
    print(f"PR #{n} integrado em {resultado['sha']}")
    # O push do token do Actions não dispara a publicação de main.
    api(f'actions/workflows/{CI}/dispatches', 'POST', ref='main')
    if api(f'issues/{issue}')['state'] == 'open':
        api(f'issues/{issue}', 'PATCH', state='closed', state_reason='completed')
    exigir(api(f'issues/{issue}')['state'] == 'closed', 'Confira fechamento da issue')
    liberar_dependentes(issue)


if __name__ == '__main__':
    exigir(os.environ['GITHUB_REPOSITORY'] == REPO and os.environ['GITHUB_REF'] == 'refs/heads/main',
           'Execução fora da main da FIRMA')
    integrar(int(os.environ['EXECUCAO']))
