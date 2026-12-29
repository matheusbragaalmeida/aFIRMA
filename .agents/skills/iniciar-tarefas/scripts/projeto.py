#!/usr/bin/env python3
"""Operações verificadas no Project #6 da FIRMA. Requer gh autenticado."""
import argparse
import json
import re
import subprocess
import time
from pathlib import Path

from repositorio import REPO

OWNER = 'matheusbragaalmeida'
NUMBER = '6'
PROJECT_TITLE = 'aFIRMA | Engenharia de Software'
STATUSES = {'A FAZER', 'EM ANDAMENTO', 'EM REVISÃO', 'INVALIDADO PELO QA', 'EM TESTES', 'EM PRODUÇÂO'}


def gh(*args, json_out=False):
    p = subprocess.run(['gh', *args], encoding='utf-8', capture_output=True)
    if p.returncode:
        raise SystemExit(f'gh falhou ({p.returncode}): {p.stderr.strip()}')
    return json.loads(p.stdout) if json_out else p.stdout.strip()


def project():
    data = gh('project', 'view', NUMBER, '--owner', OWNER, '--format', 'json', json_out=True)
    if data.get('title') != PROJECT_TITLE:
        raise SystemExit('O Project #6 não corresponde ao projeto da FIRMA')
    return data


def field():
    fields = gh('project', 'field-list', NUMBER, '--owner', OWNER, '--format', 'json', json_out=True)['fields']
    candidatos = [f for f in fields if f['name'] == 'Status']
    if len(candidatos) != 1:
        raise SystemExit('Campo Status ausente ou ambíguo')
    status = candidatos[0]
    nomes = [o['name'] for o in status.get('options', [])]
    if any(nomes.count(nome) != 1 for nome in STATUSES):
        raise SystemExit('Campo Status mudou; conferir Project antes de escrever')
    return status


def items():
    quadro = gh('project', 'item-list', NUMBER, '--owner', OWNER, '--format', 'json', '--limit', '1000', json_out=True)
    if quadro.get('totalCount', len(quadro['items'])) > len(quadro['items']) or len(quadro['items']) >= 1000:
        raise SystemExit('Quadro possivelmente truncado. Confira o Project antes de escolher.')
    return quadro['items']


def itens_da_url(url):
    """Lê só os vínculos do conteúdo solicitado. Uma página incompleta impede a escrita."""
    if not re.fullmatch(rf'https://github\.com/{re.escape(REPO)}/(?:issues|pull)/[0-9]+', url):
        raise SystemExit('URL fora do repositório esperado')
    consulta = """
      query($url: URI!) {
        resource(url: $url) {
          ... on Issue { projectItems(first: 20, includeArchived: true) { ...Vinculos } }
          ... on PullRequest { projectItems(first: 20, includeArchived: true) { ...Vinculos } }
        }
      }
      fragment Vinculos on ProjectV2ItemConnection {
        pageInfo { hasNextPage }
        nodes {
          id isArchived
          project { number title owner { ... on User { login } } }
          status: fieldValueByName(name: "Status") {
            ... on ProjectV2ItemFieldSingleSelectValue { name }
          }
          links: fieldValueByName(name: "Linked pull requests") {
            ... on ProjectV2ItemFieldPullRequestValue {
              pullRequests(first: 100) { pageInfo { hasNextPage } nodes { url } }
            }
          }
        }
      }
    """
    resposta = gh('api', 'graphql', '-f', f'query={consulta}', '-f', f'url={url}', json_out=True)
    recurso = resposta['data']['resource']
    if not recurso or recurso['projectItems']['pageInfo']['hasNextPage']:
        raise SystemExit('Consulta de vínculos incompleta. Confira o Project antes de escrever.')
    encontrados = []
    for item in recurso['projectItems']['nodes']:
        projeto = item['project']
        if projeto['owner'].get('login') != OWNER or str(projeto['number']) != NUMBER:
            continue
        if item['isArchived']:
            raise SystemExit('Item arquivado no Project. Confira antes de escrever.')
        if projeto['title'] != PROJECT_TITLE:
            raise SystemExit('Título inesperado no Project #6')
        prs = (item['links'] or {}).get('pullRequests')
        if prs and prs['pageInfo']['hasNextPage']:
            raise SystemExit('Lista incompleta de PRs vinculados. Confira antes de escrever.')
        encontrados.append({
            'id': item['id'], 'content': {'url': url},
            'status': (item['status'] or {}).get('name'),
            'linked pull requests': [pr['url'] for pr in prs['nodes']] if prs else [],
        })
    if len(encontrados) > 1:
        raise SystemExit('Item duplicado no Project. Confira antes de escrever.')
    return encontrados


def issue(number):
    data = gh('issue', 'view', str(number), '--repo', REPO, '--json', 'id,number,title,body,url,state,assignees,labels,milestone,closedAt,projectItems', json_out=True)
    if data['number'] != number:
        raise SystemExit('Issue divergente')
    return data


def item_for(url):
    found = itens_da_url(url)
    if len(found) != 1:
        raise SystemExit(f'Esperado 1 item no Project para {url}; encontrados {len(found)}')
    return found[0]


def do_scan(args):
    project()
    for i in items():
        c = i.get('content', {})
        if c.get('repository') == REPO and c.get('type') == 'Issue':
            print(f"{c.get('number','?')}\t{i.get('status','?')}\t{i.get('title','?')}\t{c.get('url','')}")


def do_get(args):
    data = issue(args.number)
    data['project_item'] = item_for(data['url'])
    print(json.dumps(data, ensure_ascii=False, indent=2))


def do_move(args):
    if args.to not in STATUSES:
        raise SystemExit('Status não pertence ao fluxo aFIRMA')
    p = project()
    f = field()
    i = issue(args.number)
    item = item_for(i['url'])
    if item.get('status') == args.to:
        print('Já está no status pedido; nenhuma escrita')
        return
    if item.get('status') not in STATUSES:
        raise SystemExit('Status atual ausente ou desconhecido. Confira o Project.')
    if args.to == 'EM PRODUÇÂO' and (i['state'] != 'CLOSED' or item['status'] != 'EM TESTES'):
        raise SystemExit('Confira o merge, o encerramento e o QA antes da produção.')
    option = next(o for o in f['options'] if o['name'] == args.to)
    cmd = ['project', 'item-edit', '--id', item['id'], '--project-id', p['id'], '--field-id', f['id'], '--single-select-option-id', option['id']]
    if args.dry_run:
        print(f"DRY RUN: #{args.number}: {item.get('status')} -> {args.to}")
        return
    gh(*cmd)
    actual = None
    for attempt in range(3):
        actual = item_for(i['url']).get('status')
        if actual == args.to: break
        if attempt < 2: time.sleep(1)
    if actual != args.to:
        raise SystemExit(f'Escrita inconclusiva após 3 leituras; status atual {actual}. Não repetir sem investigar.')
    print(f'#{args.number}: {actual}')


def validar_texto(title, body):
    guard = Path(__file__).with_name('voz-guard.sh')
    for campo, valor in [('Título', title), ('Descrição', body)]:
        resultado = subprocess.run(['bash', str(guard), '-'], input=valor, text=True,
                                   stdout=subprocess.DEVNULL)
        if resultado.returncode:
            raise SystemExit(f'{campo} recusado pelo voz-guard.sh')


def do_edit(args):
    if args.title is None and args.body_file is None:
        raise SystemExit('Informe --title ou --body-file')
    if args.title is not None and not args.title.strip():
        raise SystemExit('Título vazio')
    novo_corpo = Path(args.body_file).read_text(encoding='utf-8') if args.body_file else None
    if novo_corpo is not None and not novo_corpo.strip():
        raise SystemExit('Corpo vazio')
    atual = issue(args.number)
    title = args.title.strip() if args.title is not None else atual['title']
    body = novo_corpo if novo_corpo is not None else atual['body']
    validar_texto(title, body)
    if args.dry_run:
        print(f'DRY RUN: editar #{args.number} {title}\n{body}')
        return
    campos = []
    for nome, valor in [('title', title), ('body', body)]:
        if valor != atual[nome]:
            campos.extend(['-f', f'{nome}={valor}'])
    if campos:
        gh('api', f'repos/{REPO}/issues/{args.number}', '-X', 'PATCH', *campos)
        depois = issue(args.number)
        if depois['title'] != title or depois['body'] != body:
            raise SystemExit('Edição inconclusiva. Confira a issue antes de repetir.')
    print(atual['url'])


def do_create(args):
    body = Path(args.body_file).read_text(encoding='utf-8')
    if not body.strip():
        raise SystemExit('Corpo vazio')
    title = args.title.strip()
    if len(title) < 8:
        raise SystemExit('Título curto demais')
    validar_texto(title, body)
    project()
    labels = {x['name'] for x in gh('label', 'list', '--repo', REPO, '--limit', '1000', '--json', 'name', json_out=True)}
    milestones = {x['title'] for x in gh('api', f'repos/{REPO}/milestones?state=all&per_page=100', json_out=True)}
    if args.label not in labels or args.milestone not in milestones:
        raise SystemExit('Label ou milestone inexistente; escolha/crie antes de abrir a issue')
    existing = gh('issue', 'list', '--repo', REPO, '--state', 'all', '--limit', '1000', '--json', 'number,title,url', json_out=True)
    if len(existing) >= 1000:
        raise SystemExit('Histórico possivelmente truncado. Confira duplicatas antes de criar.')
    responsavel = gh('api', 'user', '--jq', '.login') if args.assignee == '@me' else args.assignee
    duplicates = [i for i in existing if i['title'].casefold() == title.casefold()]
    if duplicates:
        raise SystemExit('Título já existe: ' + ', '.join(i['url'] for i in duplicates))
    if args.dry_run:
        print(f'DRY RUN: criar issue "{title}"; assignee {args.assignee}; label {args.label}; milestone {args.milestone}; Project #6\n{body}')
        return
    url = gh('issue', 'create', '--repo', REPO, '--title', title, '--body', body,
             '--assignee', args.assignee, '--label', args.label, '--milestone', args.milestone, '--project', PROJECT_TITLE)
    if not re.fullmatch(r'https://github\.com/matheusbragaalmeida/aFIRMA/issues/\d+', url):
        raise SystemExit(f'Criação inconclusiva: {url}; consulte issues antes de repetir')
    for attempt in range(3):
        try:
            item_for(url)
            break
        except SystemExit:
            if attempt == 2: raise
            time.sleep(1)
    created = issue(int(url.rsplit('/', 1)[-1]))
    if responsavel not in {x['login'] for x in created['assignees']} or args.label not in {x['name'] for x in created['labels']} or (created.get('milestone') or {}).get('title') != args.milestone:
        raise SystemExit('Issue criada com metadados incompletos; releia e use metadados.py claim antes de trabalhar')
    print(url)


def do_ensure(args):
    project()
    i = issue(args.number)
    matches = itens_da_url(i['url'])
    if matches:
        print(f'Já vinculada: {i["url"]}')
        return
    if args.dry_run:
        print(f'DRY RUN: vincular {i["url"]} ao Project #6')
        return
    gh('project', 'item-add', NUMBER, '--owner', OWNER, '--url', i['url'])
    item_for(i['url'])
    print(f'Vinculada: {i["url"]}')


def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest='command', required=True)
    sub.add_parser('scan')
    g = sub.add_parser('get'); g.add_argument('number', type=int)
    m = sub.add_parser('move'); m.add_argument('number', type=int); m.add_argument('--to', required=True); m.add_argument('--dry-run', action='store_true')
    c = sub.add_parser('create'); c.add_argument('--title', required=True); c.add_argument('--body-file', required=True); c.add_argument('--assignee', default='@me'); c.add_argument('--label', required=True); c.add_argument('--milestone', required=True); c.add_argument('--dry-run', action='store_true')
    ed = sub.add_parser('edit')
    ed.add_argument('number', type=int)
    ed.add_argument('--title')
    ed.add_argument('--body-file')
    ed.add_argument('--dry-run', action='store_true')
    e = sub.add_parser('ensure-project'); e.add_argument('number', type=int); e.add_argument('--dry-run', action='store_true')
    args = ap.parse_args()
    {'scan': do_scan, 'get': do_get, 'move': do_move, 'create': do_create, 'edit': do_edit, 'ensure-project': do_ensure}[args.command](args)


if __name__ == '__main__':
    main()
