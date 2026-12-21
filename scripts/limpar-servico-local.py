"""Controle opcional de serviços de teste. Execute no host, sem expor a API Docker."""
import argparse
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import time

# A lista é fechada. Nunca remover o banco da aplicação nem volumes compartilhados.
PLANOS = {
    "docuseal": (["docuseal"], ["docuseal_dados"]),
    "mathesar": (["mathesar", "mathesar-integrar", "mathesar-postgres"], ["banco", "segredos"]),
    "n8n": (["n8n"], ["n8n_data"]),
    "whatsapp": (["baileys"], ["baileys_dados"]),
    "sms": (["sms", "sms-banco"], ["sms_dados"]),
    "mailpit": (["mailpit"], []),
}

TROCAR = """
import json, sys
from django.contrib.auth import get_user_model
from django.contrib.auth.password_validation import validate_password
from django.db import transaction
dados = json.load(sys.stdin)
with transaction.atomic():
    usuario = get_user_model().objects.select_for_update().get(
        username=dados["usuario"], is_superuser=True, is_active=True)
    validate_password(dados["senha"], usuario)
    usuario.set_password(dados["senha"])
    usuario.save(update_fields=["password"])
print("ALTERADA")
"""


def executar(*args, entrada=None):
    return subprocess.run(args, input=entrada, text=True, capture_output=True, check=True, timeout=100).stdout.strip()


def limpar(projeto, compose, chave, avisar):
    servicos, volumes = PLANOS[chave]
    config = json.loads(executar(*compose, "config", "--format", "json"))
    if config["name"] != projeto:
        raise ValueError()
    alvos = []
    for volume in volumes:
        item = config["volumes"][volume]
        nome = projeto + "_" + volume
        if item.get("external") or item["name"] != nome:
            raise ValueError()
        dados = json.loads(executar("docker", "volume", "inspect", nome))[0]
        rotulos = dados["Labels"]
        if (dados["Driver"] != "local" or dados.get("Options")
                or rotulos["com.docker.compose.project"] != projeto
                or rotulos["com.docker.compose.volume"] != volume):
            raise ValueError()
        alvos.append(nome)
    for nome, dados in config["services"].items():
        for item in dados.get("volumes", []):
            if item["type"] == "volume" and item.get("source") in volumes and nome not in servicos:
                raise ValueError()
    if not executar(*compose, "ps", "-q", servicos[0]):
        raise ValueError()
    avisar("PARANDO")
    executar(*compose, "rm", "--stop", "--force", *servicos)
    try:
        avisar("EXCLUINDO")
        for nome in alvos:
            executar("docker", "volume", "rm", nome)
        avisar("EXCLUIDO")
    finally:
        avisar("INICIANDO")
        # O integrador do Mathesar precisa da aplicação já ativa.
        executar(*compose, "up", "-d", "--no-build", "--no-recreate", servicos[0])
        avisar("INICIADO")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("-p", required=True)
    parser.add_argument("-f", action="append", required=True)
    parser.add_argument("--recuperar-mathesar", default="")
    op = parser.parse_args()
    if not re.fullmatch(r"(?:afirma-instalacao-|prova)[0-9]+", op.p):
        parser.error("Use um projeto dedicado de teste.")
    compose = ["docker", "compose", "-p", op.p]
    for arquivo in op.f:
        compose.extend(["-f", arquivo])
    pasta = Path(os.environ["AFIRMA_CANAL_SERVICOS"]).resolve(strict=True)
    if pasta.stat().st_uid != os.getuid() or pasta.stat().st_mode & 0o077:
        parser.error("Use uma pasta privada do operador com modo 700.")
    canal = pasta / "servicos.sock"
    limite = time.monotonic() + 3600
    with socket.socket(socket.AF_UNIX) as servidor:
        if canal.is_socket():
            with socket.socket(socket.AF_UNIX) as teste:
                try:
                    teste.connect(str(canal))
                except ConnectionRefusedError:
                    canal.unlink()
                else:
                    parser.error("Controle já ativo.")
        servidor.bind(str(canal))
        canal.chmod(0o600)
        servidor.listen()
        while True:
            conexao, _ = servidor.accept()
            with conexao:
                conexao.settimeout(5)
                resposta = "ERRO"
                try:
                    pedido = json.loads(conexao.makefile("rb").readline(4096))
                    acao = pedido["acao"]
                    if acao == "estado":
                        resposta = "ATIVO"
                        if op.recuperar_mathesar and time.monotonic() < limite:
                            resposta += " " + op.recuperar_mathesar
                    elif acao == "senha" and op.recuperar_mathesar and time.monotonic() < limite:
                        senha = pedido["senha"]
                        if not isinstance(senha, str) or not 14 <= len(senha.encode()) <= 72:
                            raise ValueError()
                        dados = json.dumps(dict(usuario=op.recuperar_mathesar, senha=senha))
                        saida = executar(*compose, "exec", "-T", "mathesar", "python", "manage.py",
                                         "shell", "-c", TROCAR, entrada=dados)
                        if saida.endswith("ALTERADA"):
                            op.recuperar_mathesar = ""
                            resposta = "OK"
                    elif acao == "limpar" and pedido["servico"] in PLANOS:
                        def avisar(etapa):
                            try:
                                conexao.sendall((etapa + "\n").encode())
                            except OSError:
                                pass
                        limpar(op.p, compose, pedido["servico"], avisar)
                        resposta = "OK"
                except (ValueError, KeyError, TypeError, OSError, subprocess.SubprocessError):
                    pass
                try:
                    conexao.sendall((resposta + "\n").encode())
                except OSError:
                    pass


if __name__ == "__main__":
    main()
