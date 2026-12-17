#!/usr/bin/env python3
"""Classifica issue, branch e PR sem escrever no GitHub."""
import json
import re
import subprocess
import sys
from projeto import REPO, STATUSES, gh, items


def classificar(issue, item, prs, branches, conta):
    if issue['assignees'] and conta not in issue['assignees']:
        return 'OUTRO_ASSIGNEE'
    if item is None:
        return 'FORA_DO_PROJECT'
    status = item.get('status')
    if status not in STATUSES:
        return 'STATUS_DESCONHECIDO'
    abertos = [pr for pr in prs if pr['state'] == 'OPEN']
    if len(abertos) > 1:
        return 'AMBIGUO_MULTIPLOS_PRS'
    if status == 'INVALIDADO PELO QA':
        return 'CORRIGIR_QA'
    if issue['state'] == 'CLOSED' or status == 'EM PRODUÇÂO':
        return 'CONCLUIDA'
    if abertos:
        return 'OPEN_PR'
    if any(pr['state'] == 'MERGED' for pr in prs):
        return 'PR_INTEGRADO'
    if prs:
        return 'PR_FECHADO_SEM_MERGE'
    if len({nome.removeprefix('origin/') for nome in branches}) > 1:
        return 'AMBIGUO_BRANCHES'
    return 'BRANCH_EXISTENTE' if branches else 'FRESH'


def main():
    if len(sys.argv) not in (2, 3) or not sys.argv[1].isdigit():
        raise SystemExit('uso: triagem.py <numero-da-issue> [clone-local]')
    numero = int(sys.argv[1])
    issue = gh('issue', 'view', str(numero), '--repo', REPO, '--json',
               'number,title,url,state,assignees', json_out=True)
    if issue['number'] != numero:
        raise SystemExit('Issue divergente')
    issue['assignees'] = [pessoa['login'] for pessoa in issue['assignees']]
    encontrados = [i for i in items() if i.get('content', {}).get('url') == issue['url']]
    if len(encontrados) > 1:
        raise SystemExit('Issue duplicada no Project. Confira os itens antes de escrever.')
    item = encontrados[0] if encontrados else None
    links = (item or {}).get('linked pull requests') or []
    prs = gh('pr', 'list', '--repo', REPO, '--state', 'all', '--limit', '1000', '--json',
             'number,title,url,state,isDraft,headRefName,baseRefName,body,mergedAt', json_out=True)
    candidatos, mencoes = [], []
    for pr in prs:
        corpo = pr.pop('body', '') or ''
        if re.match(rf'{numero}(?:-|$)', pr['headRefName']) or pr['url'] in links:
            candidatos.append(pr)
        elif re.search(rf'#\s*{numero}(?!\d)', corpo):
            mencoes.append(pr['number'])

    branches = []
    if len(sys.argv) == 3:
        saida = subprocess.check_output(['git', '-C', sys.argv[2], 'branch', '--all',
                                         '--format=%(refname:short)'], text=True)
        branches = [b for b in saida.splitlines() if re.search(rf'(^|/){numero}-', b)]
    conta = gh('api', 'user', '--jq', '.login')
    if not conta:
        raise SystemExit('Não foi possível confirmar a conta')
    print(json.dumps({
        'veredito': classificar(issue, item, candidatos, branches, conta),
        'status': (item or {}).get('status'), 'issue': issue,
        'prs': candidatos, 'mencoes': mencoes, 'branches': branches,
    }, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    main()
