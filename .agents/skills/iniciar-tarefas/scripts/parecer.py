#!/usr/bin/env python3
"""Uma entrega explícita, um parecer por issue e publicação da revisão aceita."""
import argparse
import re
import secrets
import subprocess
from pathlib import Path

from ciclo import controle, exigir, git, hash_json, tarefa, validar
from metadados import sync_pr
from projeto import gh, issue, REPO


def interpretar(resposta, numeros):
    texto = resposta.strip().lower()
    partes = re.split(r'[,;\n]\s*(?=(?:ok|não|nao|n)\b)', texto)
    decisoes = {}
    for parte in partes:
        match = re.fullmatch(r'(ok|não|nao|n)\b((?:[\s,]*#[1-9]\d*)*)(.*)', parte, re.S)
        exigir(match, 'Parecer ambíguo. Confirme as issues.')
        sim = match[1] == 'ok'
        ids = re.findall(r'#(\d+)', match[2])
        motivo = match[3].strip(' \n,.:')
        exigir(not (sim and motivo) and not re.search(r'#\d+|\bok\b', motivo), 'Separe os pareceres')
        if not ids:
            exigir(len(partes) == 1 and (sim or len(numeros) == 1), 'Indique a issue do parecer')
            ids = numeros
        for n in ids:
            exigir(n in numeros and n not in decisoes, f'Issue #{n} repetida ou fora da entrega')
            decisoes[n] = (sim, motivo)
    return decisoes


def conferir(t):
    previa = t['previa']
    sha, branch, titulo, corpo, pessoas, labels, marco = previa['dados']
    wt = Path(t['wt'])
    exigir(validar(wt) == Path.cwd() and wt != Path.cwd() and t['branch'] == branch
           and git('branch', '--show-current', wt=wt) == branch
           and git('rev-parse', 'HEAD', wt=wt) == sha and not git('status', '--porcelain', wt=wt)
           and previa['id'] == hash_json([previa['dados'], previa['texto']]), 'Receita desatualizada')
    i = issue(t['issue'])
    exigir(i['state'] == 'OPEN' and sorted(x['login'] for x in i['assignees']) == pessoas
           and sorted(x['name'] for x in i['labels']) == labels and (i.get('milestone') or {}).get('title') == marco,
           'Metadados mudaram. Reapresente a receita.')


def consultar(branch):
    prs = gh('pr', 'list', '--repo', REPO, '--state', 'all', '--head', branch, '--json',
             'number,baseRefName,headRefName,headRefOid,state,isDraft,isCrossRepository,title,body,url,author',
             json_out=True)
    exigir(len(prs) <= 1, 'Mais de um PR para a branch')
    if not prs:
        return None
    pr = prs[0]
    exigir(not pr['isDraft'] and pr['state'] == 'OPEN' and not pr['isCrossRepository']
           and pr['baseRefName'] == 'main' and pr['headRefName'] == branch
           and pr['author']['login'] == gh('api', 'user', '--jq', '.login'), 'Confira PR e autoria')
    return pr


def selo(sha, numero, estado, descricao):
    contexto = f'afirma/aceite/{numero}'
    gh('api', f'repos/{REPO}/statuses/{sha}', '-f', 'context='+contexto, '-f', 'state='+estado,
       '-f', 'description='+descricao)
    registros = gh('api', f'repos/{REPO}/commits/{sha}/statuses?per_page=100', json_out=True)
    atual = next((r for r in registros if r['context'] == contexto), None)
    exigir(atual and atual['description'] == descricao and atual['state'] == estado,
           'Registro de aceite inconclusivo')


def publicar(t, salvar):
    conferir(t)
    dados = t['previa']['dados']
    sha, branch, titulo, corpo = dados[:4]
    exigir(t['aceito'] == t['previa']['id'], 'Conteúdo sem aceite')
    if t.get('publicado') == t['aceito']:
        pr = consultar(branch)
        exigir(pr and pr['number'] == t['pr'] and pr['headRefOid'] == sha and pr['title'] == titulo
               and pr['body'].replace('\r\n', '\n') == corpo, 'PR mudou após a publicação')
        print('PR já publicado', pr['url'])
        return
    pr = consultar(branch)
    ref = f'refs/heads/{branch}'
    remoto = git('ls-remote', '--heads', 'origin', ref).split()
    if pr:
        recuperado = (not t.get('pr') and pr['headRefOid'] == sha and pr['title'] == titulo
                      and pr['body'].replace('\r\n', '\n') == corpo)
        exigir(recuperado or (pr['headRefOid'] in (sha, t.get('sha')) and pr['number'] == t.get('pr')),
               'PR fora do registro da tarefa')
        if pr['headRefOid'] != sha or pr['title'] != titulo or pr['body'].replace('\r\n', '\n') != corpo:
            selo(pr['headRefOid'], pr['number'], 'pending', 'Substituição de receita')
    if remoto != [sha, ref]:
        # Somente avanço normal. Nunca sobrescrever commits remotos.
        git('push', 'origin', sha+':'+ref, wt=t['wt'])
    exigir(git('ls-remote', '--heads', 'origin', ref).split() == [sha, ref], 'Push inconclusivo')
    if not pr:
        subprocess.run(['gh', 'pr', 'create', '--repo', REPO, '--base', 'main', '--head', branch,
                        '--title', titulo, '--body-file', '-'], input=corpo, text=True, cwd=t['wt'], check=True)
    elif pr['title'] != titulo or pr['body'].replace('\r\n', '\n') != corpo:
        subprocess.run(['gh', 'pr', 'edit', str(pr['number']), '--repo', REPO, '--title', titulo,
                        '--body-file', '-'], input=corpo, text=True, check=True)
    pr = consultar(branch)
    exigir(pr and pr['headRefOid'] == sha and pr['title'] == titulo
           and pr['body'].replace('\r\n', '\n') == corpo, 'Confira o PR antes de retomar')
    t.update(pr=pr['number'], sha=sha)
    salvar()
    sync_pr(argparse.Namespace(issue=t['issue'], pr=t['pr'], execute=True))
    conferir(t)
    selo(sha, t['pr'], 'success', hash_json(dados))
    t['publicado'] = t['aceito']
    t.pop('pendente', None)
    salvar()
    print(pr['url'], '· aguardando CI e integração pelo GitHub')


def main():
    p = argparse.ArgumentParser(description=__doc__)
    comandos = p.add_subparsers(dest='acao', required=True)
    comandos.add_parser('entregar').add_argument('issues', nargs='+', type=int)
    responder = comandos.add_parser('responder')
    responder.add_argument('entrega')
    responder.add_argument('resposta')
    comandos.add_parser('retomar').add_argument('issue', type=int)
    a = p.parse_args()
    with controle() as (base, salvar):
        if a.acao == 'entregar':
            codigo = secrets.token_hex(12)
            for n in a.issues:
                t = tarefa(base, n)
                exigir(t.get('previa'), f'Prepare a prévia de #{n}')
                conferir(t)
                t['pendente'] = codigo
                print(t['previa']['texto'], '\n')
            salvar()
            print('Entrega', codigo, '· Ok aprova teste, commits, PR, merge, fechamento e publicação da imagem.')
            return
        if a.acao == 'retomar':
            t = tarefa(base, a.issue)
            exigir(t.get('aceito') and not t.get('pendente'), 'Falta aceite')
            publicar(t, salvar)
            return
        grupo = {n: t for n, t in base['tarefas'].items() if t.get('pendente') == a.entrega}
        exigir(grupo, 'Entrega ausente ou já respondida')
        decisoes = interpretar(a.resposta, list(grupo))
        for n, (sim, _) in decisoes.items():
            if sim:
                conferir(grupo[n])
        for n, (sim, motivo) in decisoes.items():
            t = grupo[n]
            t.pop('pendente')
            if sim:
                t['aceito'] = t['previa']['id']
            else:
                t.pop('aceito', None)
                t.pop('previa')
                t['correcao'] = motivo
                print(f'#{n} corrigir e reapresentar', motivo)
        salvar()
        falhas = []
        for n, (sim, _) in decisoes.items():
            if sim:
                try:
                    publicar(grupo[n], salvar)
                except (OSError, SystemExit, subprocess.CalledProcessError) as erro:
                    falhas.append(f'#{n} conferir antes de retomar: {erro}')
        exigir(not falhas, '\n'.join(falhas))


if __name__ == '__main__':
    main()
