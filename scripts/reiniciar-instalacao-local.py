#!/usr/bin/env python3
"""Atende ao botão de limpeza de um único ambiente local de instalação."""

import argparse
import json
import re
import socket
import subprocess
import threading
import time
import uuid
from pathlib import Path

argumentos = argparse.ArgumentParser(description=__doc__)
argumentos.add_argument("--projeto", required=True)
argumentos.add_argument("--canal", type=Path, required=True)
argumentos.add_argument("--env-file", action="append", default=[])
argumentos.add_argument("-f", "--arquivo", action="append", required=True)
opcoes = argumentos.parse_args()
if not re.fullmatch(r"afirma-instalacao-[0-9]+", opcoes.projeto):
    argumentos.error("Use um projeto Docker dedicado à instalação local.")

compose = ["docker", "compose", "--project-name", opcoes.projeto]
for arquivo in opcoes.env_file:
    compose.extend(["--env-file", arquivo])
for arquivo in opcoes.arquivo:
    compose.extend(["-f", arquivo])

segredo = None
operacao = None
historico = []
estado = "PRONTO"
mensagens = {
    "REINICIANDO": "Validando a instalação local.",
    "REMOVENDO": "Removendo os dados locais.",
    "RECRIANDO": "Dados excluídos. Recriando os serviços.",
    "CONCLUIDO": "Contêineres iniciados. Confira os serviços no guia.",
    "FALHOU": "Falha ao recriar o ambiente. Confira o Docker.",
}
bloqueio = threading.Lock()


def registrar(etapa):
    global estado
    estado = etapa
    resultado = {"FALHOU": "falha", "CONCLUIDO": "concluido"}.get(etapa, "executando")
    historico.append(dict(operacao=operacao, sequencia=len(historico) + 1, horario=time.time_ns() // 1000000,
                          servico="firma", etapa=etapa, resultado=resultado, mensagem=mensagens[etapa]))


def detalhe(texto):
    with bloqueio:
        if len(historico) < 400:
            historico.append(dict(operacao=operacao, sequencia=len(historico) + 1,
                                  horario=time.time_ns() // 1000000, servico="firma",
                                  etapa="comando", resultado="executando", mensagem=texto))


def executar(*argumentos):
    detalhe("$ docker compose " + " ".join(argumentos))
    with subprocess.Popen([*compose, *argumentos], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          text=True, errors="replace") as processo:
        for linha in processo.stdout:
            linha = linha.strip()
            # Só estados de recursos do Compose. Configuração e erros livres podem trazer segredos.
            if re.fullmatch(r"(Container|Network|Volume|Image) [a-zA-Z0-9_.-]{1,100} (Creating|Created|Running|Stopping|Stopped|Removing|Removed|Starting|Started|Waiting|Healthy|Pulling|Pulled|Error|Exited)", linha):
                detalhe(linha)
        codigo = processo.wait()
        detalhe(f"docker compose {argumentos[0]} · saída {codigo}")
        if codigo:
            raise subprocess.CalledProcessError(codigo, ["docker", "compose", argumentos[0]])


def reiniciar():
    resultado = "FALHOU"
    try:
        detalhe("$ docker compose config --format json")
        configuracao = json.loads(subprocess.check_output(
            [*compose, "config", "--format", "json"], text=True
        ))
        for volume in configuracao.get("volumes", {}).values():
            if not volume.get("external") and not volume["name"].startswith(opcoes.projeto + "_"):
                raise ValueError("O Compose contém um volume fora do projeto de teste.")
        with bloqueio:
            registrar("REMOVENDO")
        executar("down", "--volumes", "--remove-orphans")
        with bloqueio:
            registrar("RECRIANDO")
        executar("up", "-d", "--no-build")
        resultado = "CONCLUIDO"
    except (OSError, ValueError, subprocess.CalledProcessError) as erro:
        print(f"Falha ao recriar instalação: {erro}", flush=True)
    finally:
        with bloqueio:
            registrar(resultado)


opcoes.canal.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
with socket.socket(socket.AF_UNIX) as servidor:
    try:
        servidor.bind(str(opcoes.canal))
        opcoes.canal.chmod(0o600)
        servidor.listen()
        while True:
            conexao, _ = servidor.accept()
            with conexao:
                conexao.settimeout(2)
                try:
                    pedido = conexao.makefile("rb").readline(96)
                    comando = re.fullmatch(rb"(REINICIAR|ESTADO)(?: ([a-f0-9]{64}))?\n", pedido)
                    resposta = "INVALIDO"
                    with bloqueio:
                        if pedido == b"ESTADO\n":
                            resposta = "PRONTO" if segredo else estado
                        elif comando and comando[1] == b"REINICIAR":
                            if comando[2] and comando[2] == segredo:
                                resposta = estado
                            elif estado in ("PRONTO", "CONCLUIDO", "FALHOU"):
                                segredo = comando[2]
                                operacao = str(uuid.uuid4())
                                historico.clear()
                                registrar("REINICIANDO")
                                threading.Thread(target=reiniciar).start()
                                resposta = estado
                        elif comando and segredo and comando[2] == segredo:
                            resposta = json.dumps(dict(estado=estado, eventos=historico))
                    conexao.sendall((resposta + "\n").encode("ascii"))
                except OSError:
                    continue
    finally:
        if servidor.getsockname():
            opcoes.canal.unlink(missing_ok=True)
