"""Inventário sem variáveis de ambiente. Remoções por identidade, sem prune."""
import json
import os
import subprocess
from collections import defaultdict

PROJETO = 'com.docker.compose.project'
DONO = 'br.afirma.temporario'
PRINCIPAL = 'afirma-compose-dev'
TIPOS = ('container', 'network', 'volume', 'image')


def executar(*args, **kw):
    return subprocess.check_output(args, text=True, **kw).strip()


def exigir(ok, motivo):
    if not ok:
        raise SystemExit(motivo)


def docker(*args):
    return executar('docker', *args)


def inventario():
    objetos = {}
    usos = defaultdict(list)
    daemon = docker('info', '--format', '{{.ID}}')
    exigir(daemon, 'Motor Docker sem identificação')
    for tipo in TIPOS:
        lista = ['ls', '-q']
        if tipo in ('container', 'image'):
            lista += ['-a', '--no-trunc']
        ids = sorted(set(docker(tipo, *lista).splitlines()))
        for pos in range(0, len(ids), 50):
            for obj in json.loads(docker(tipo, 'inspect', *ids[pos:pos+50])):
                config = obj.get('Config') or {}
                labels = config.get('Labels') or obj.get('Labels') or {}
                chave = tipo + '/' + (obj.get('Id') or obj.get('ID') or obj['Name'])
                item = objetos[chave] = dict(projeto=labels.get(PROJETO), dono=labels.get(DONO),
                                              nome=obj.get('Name'), criado=obj.get('CreatedAt') or obj.get('Created'))
                if tipo == 'container':
                    item['pasta'] = labels.get(PROJETO + '.working_dir')
                    item['estado'] = obj['State']['Status']
                    item['servico'] = labels.get('com.docker.compose.service')
                    item['imagem'] = obj['Image']
                    item['portas'] = sorted(p['HostPort'] for lista in
                                           (obj['HostConfig'].get('PortBindings') or {}).values()
                                           for p in (lista or []))
                    usos['image/' + obj['Image']].append(chave)
                    for v in obj['Mounts']:
                        if v['Type'] == 'volume':
                            usos['volume/' + v['Name']].append(chave)
                    for net in (obj['NetworkSettings'].get('Networks') or {}).values():
                        if net.get('NetworkID'):
                            usos['network/' + net['NetworkID']].append(chave)
                if tipo == 'image':
                    item['tags'] = sorted(obj.get('RepoTags') or [])
                    item['bytes'] = obj.get('Size')
                if tipo == 'network':
                    item['conexoes'] = sorted(obj.get('Containers') or {})
    for chave, item in objetos.items():
        item['uso'] = sorted(usos[chave])
    return {'motor': daemon, 'objetos': objetos}


def legados(inv, projeto):
    # Só projetos parados, identificados em conjunto e validados pelo plano inicial.
    membros = {k: v for k, v in inv['objetos'].items() if v['projeto'] == projeto}
    if not membros or any(v.get('dono') or '8081' in v.get('portas', []) or
                          v.get('estado', 'exited') not in ('created', 'exited') for v in membros.values()):
        return []
    for k, v in membros.items():
        if not set(v['uso']) <= membros.keys() or any('container/'+c not in membros for c in v.get('conexoes', [])):
            return []
        if k.startswith('image/') and (not v['tags'] or any(not s.startswith(projeto+'-') for s in v['tags'])):
            return []
        if k.startswith(('volume/', 'network/')) and not v['nome'].startswith(projeto+'_'):
            return []
    return sorted(membros)


def retirar_legado(inv, projeto):
    alvos = inv['projetos'][projeto]['proposta']
    atual = inventario()
    exigir(inv['motor'] == atual['motor'] and alvos and alvos == legados(atual, projeto),
           'Projeto antigo mudou. Refaça o inventário.')
    for k in alvos:
        antigo = {a: b for a, b in inv['objetos'][k].items() if a != 'ação'}
        exigir(antigo == atual['objetos'][k], 'Identidade ou uso alterado')
    for tipo in TIPOS:
        for k in alvos:
            if k.startswith(tipo+'/'):
                docker(tipo, 'rm', k.split('/', 1)[1])
                print('Removido após aprovação do plano', k)
    exigir(not set(alvos).intersection(inventario()['objetos']), 'Restaram recursos do plano')


def identidade(item):
    return {k: v for k, v in item.items() if k not in ('uso', 'estado', 'conexoes')}


def vinculados(inv, ambiente):
    exigir(inv['motor'] == ambiente['motor'], 'Outro motor Docker')
    projeto = ambiente['projeto']
    exigir(projeto.startswith('afirma-qa-') and projeto.endswith(ambiente['token']), 'Projeto inválido')
    encontrados = {}
    for k, v in inv['objetos'].items():
        if v['projeto'] == projeto or v['dono'] == ambiente['token']:
            exigir(v['dono'] == ambiente['token'] and v['projeto'] in (projeto, None),
                   f'Recurso sem identificação exclusiva {k}')
            encontrados[k] = identidade(v)
    return encontrados


def subir(wt, ambiente):
    projeto, token, slot = ambiente['projeto'], ambiente['token'], ambiente['slot']
    env = dict(os.environ, AFIRMA_DEV_PORTA=str(8080+slot), AFIRMA_DEV_PORTA_MAILPIT=str(8024+slot))
    # O cliente Docker do Windows chamado pelo WSL só recebe as variáveis exportadas na ponte.
    env['WSLENV'] = ':'.join(filter(None, [env.get('WSLENV'), 'AFIRMA_DEV_PORTA', 'AFIRMA_DEV_PORTA_MAILPIT']))
    cmd = ['docker', 'compose', '-p', projeto]
    for arquivo in ambiente['arquivos']:
        cmd += ['-f', arquivo]
    config = json.loads(executar(*cmd, 'config', '--format', 'json', cwd=wt, env=env))
    # A sobreposição em memória identifica inclusive volumes e imagens construídas.
    rotulos = {DONO: token}
    extra = {'services': {}}
    for grupo in ('networks', 'volumes'):
        extra[grupo] = {}
        for k, v in config.get(grupo, {}).items():
            exigir(not v.get('external') and v.get('name') == f'{projeto}_{k}'
                   and not v.get('driver_opts'), f'{grupo}/{k} não é descartável')
            extra[grupo][k] = {'labels': rotulos}
    for nome, servico in config['services'].items():
        modo = servico.get('network_mode')
        interna = modo and modo.startswith('service:') and modo[8:] in config['services']
        exigir(not servico.get('container_name') and (not modo or interna),
               'Serviço com nome fixo ou rede compartilhada')
        for m in servico.get('volumes', []):
            exigir(m['type'] == 'tmpfs' or (m['type'] == 'bind' and m.get('read_only'))
                   or (m['type'] == 'volume' and m.get('source') in extra['volumes']),
                   'Montagem sem isolamento. Confira o Compose.')
        for porta in servico.get('ports', []):
            exigir(str(porta.get('published')) not in ('8081', '8025'), 'Porta reservada ao principal')
        opcoes = extra['services'][nome] = {'labels': rotulos}
        if servico.get('build'):
            exigir(not servico['build'].get('tags'), 'Tags de build compartilhadas')
            opcoes.update(image=f'{projeto}-{nome}:latest', build={'labels': rotulos})
    subprocess.run(cmd + ['-f', '-', 'up', '-d', '--build'], input=json.dumps(extra),
                   cwd=wt, env=env, text=True, check=True)
    url = f'http://localhost:{8080+slot}/'
    subprocess.run(['curl', '-fsS', '--retry', '10', '--retry-connrefused', '--max-time', '5',
                    '-o', os.devnull, url], check=True)
    print(url)


def conferir_exclusividade(inv, ambiente):
    atuais = vinculados(inv, ambiente)
    exigir(not ((set(ambiente['recursos']) & set(inv['objetos'])) - set(atuais)),
           'Recurso registrado perdeu a identificação de origem')
    for k, v in atuais.items():
        exigir(ambiente['recursos'].get(k) == v, f'Recurso novo ou alterado {k}')
        item = inv['objetos'][k]
        exigir(set(item['uso']) <= atuais.keys() and
               all('container/'+c in atuais for c in item.get('conexoes', [])), f'Uso compartilhado {k}')
        if k.startswith('image/'):
            exigir(all(tag.startswith(ambiente['projeto']+'-') for tag in v['tags']),
                   f'Imagem com outra tag {k}')
    return atuais


def limpar(ambiente):
    exigir(ambiente['classe'] == 'temporário' and not ambiente.get('compartilhado')
           and 'recursos' in ambiente, 'Cadastro incompleto ou compartilhado')
    inv = inventario()
    atuais = conferir_exclusividade(inv, ambiente)
    for tipo in TIPOS:
        for k in sorted(atuais):
            if not k.startswith(tipo+'/'):
                continue
            alvo = k.split('/', 1)[1]
            if tipo == 'container' and inv['objetos'][k]['estado'] == 'running':
                docker('container', 'stop', alvo)
            docker(tipo, 'rm', alvo)
            print('Removido', k)
    exigir(not vinculados(inventario(), ambiente), 'Restaram recursos temporários')


def principal(pasta, servicos):
    exigir(servicos, 'Indique os componentes necessários')
    env = dict(os.environ, AFIRMA_DEV_PORTA='8081', AFIRMA_DEV_PORTA_MAILPIT='8025')
    env['WSLENV'] = ':'.join(filter(None, [env.get('WSLENV'), 'AFIRMA_DEV_PORTA', 'AFIRMA_DEV_PORTA_MAILPIT']))
    cmd = ['docker', 'compose', '-p', PRINCIPAL, '-f', 'compose.dev.yaml']
    lista = executar(*cmd, 'config', '--services', cwd=pasta).splitlines()
    exigir(set(servicos) <= set(lista), 'Serviço ausente no Compose principal')
    subprocess.run(cmd + ['up', '-d', '--build', *servicos], cwd=pasta, env=env, check=True)
    subprocess.run(['curl', '-fsS', '--retry', '10', '--retry-connrefused', '--max-time', '5',
                    '-o', os.devnull, 'http://localhost:8081/'], check=True)
