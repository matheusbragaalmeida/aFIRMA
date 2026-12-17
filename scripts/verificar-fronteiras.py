#!/usr/bin/env python3
"""Confere dependências diretas das classes compiladas com o jdeps do JDK."""
import argparse
import subprocess
import sys
from collections import defaultdict
from pathlib import Path

CONTROLADORES = {
    'org.springframework.stereotype.Controller',
    'org.springframework.web.bind.annotation.RestController',
}
SERVICO = 'org.springframework.stereotype.Service'
JDBC = 'org.springframework.jdbc.core.JdbcTemplate'
JDBC_NOMEADO = 'org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate'
MINIO = 'io.minio.MinioClient'
ADAPTADOR = 'com.afirma.assina.ArmazenamentoMinio'

# Dívida em 98fa94a, por par exato. Retire a entrada junto com o acesso (#331).
EXCECOES = {
    ('com.afirma.assina.ApiConviteAssineAi', JDBC),
    ('com.afirma.assina.ControleDetalhesAssineAi', JDBC),
    ('com.afirma.assina.ControlePreparacaoAssineAi', JDBC),
    ('com.afirma.assina.ControleProntidaoAssinatura', JDBC),
    ('com.afirma.assina.ControleTratorAssineAI', JDBC),
    ('com.afirma.assina.ControleTratorGlobal', JDBC),
    ('com.afirma.assina.ControleCanalOficial', JDBC_NOMEADO),
    ('com.afirma.assina.ControleEmpresaRelacionamento', JDBC_NOMEADO),
}


def dependencias(pasta):
    if not pasta.is_dir() or not any(pasta.rglob('*.class')):
        sys.exit(f'Sem classes em {pasta}. Compile a aplicação antes da conferência.')
    try:
        resultado = subprocess.run(['jdeps', '-verbose:class', '-filter:none', str(pasta)],
                                   text=True, stdout=subprocess.PIPE, check=True)
    except FileNotFoundError:
        sys.exit('jdeps ausente. Use o JDK 25.')
    except subprocess.CalledProcessError as erro:
        sys.exit(f'Falha de leitura pelo jdeps ({erro.returncode}).\n{erro.stdout}')

    grafo = defaultdict(set)
    for linha in resultado.stdout.splitlines():
        campos = linha.split()
        if len(campos) >= 3 and campos[1] == '->' and campos[0].startswith('com.afirma.'):
            grafo[campos[0]].add(campos[2])
    return grafo


def conferir(grafo):
    web = {nome for nome, destinos in grafo.items() if destinos & CONTROLADORES}
    servicos = {nome for nome, destinos in grafo.items() if SERVICO in destinos} - {ADAPTADOR}
    if not web or not servicos:
        sys.exit('Análise incompleta. Confira as classes de controladores e serviços em com.afirma.')
    acessos = {(nome, alvo) for nome in web for alvo in grafo[nome] & {JDBC, JDBC_NOMEADO}}
    print(f'{len(web)} controladores, {len(servicos)} serviços fora do adaptador, '
          f'{len(acessos & EXCECOES)} exceções JDBC vigentes.')

    erros = []
    for nome, alvo in sorted(acessos - EXCECOES):
        erros.append(f'{nome} -> {alvo}. Controlador com JDBC direto. '
                     'Delegue o caso de uso ao serviço e concentre o SQL no repositório.')
    for nome, alvo in sorted(EXCECOES - acessos):
        erros.append(f'{nome} -> {alvo}. Exceção sem uso. Confira a compilação e retire o par.')
    for nome in sorted(servicos):
        if MINIO in grafo[nome]:
            erros.append(f'{nome} -> {MINIO}. Serviço com cliente MinIO direto. '
                         f'Use o adaptador {ADAPTADOR}.')
    if erros:
        sys.exit('\n'.join(erros))


if __name__ == '__main__':
    argumentos = argparse.ArgumentParser(description=__doc__)
    argumentos.add_argument('pasta', type=Path, nargs='?', default=Path('target/classes'))
    conferir(dependencias(argumentos.parse_args().pasta))
