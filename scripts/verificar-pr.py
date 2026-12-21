"""Confere o PR e o vínculo em Development usando o estado atual do GitHub."""
import json
import re
import subprocess
import sys

REPO = "matheusbragaalmeida/aFIRMA"
PROJETO = "PVT_kwHOAWAq-c4Biot4"  # Project 6 do mantenedor
CONSULTA = """
query($pr:Int!) {
  repository(owner:"matheusbragaalmeida",name:"aFIRMA") {
    pullRequest(number:$pr) {
      baseRefName headRefName headRefOid body
      assignees(first:100) { nodes { login } }
      labels(first:100) { nodes { name } }
      milestone { id }
      projectItems(first:100) { nodes { isArchived project { id } } }
      closingIssuesReferences(first:2) {
        nodes {
          number state repository { nameWithOwner }
          assignees(first:100) { nodes { login } }
          labels(first:100) { nodes { name } }
          milestone { id }
          projectItems(first:100) { nodes { isArchived project { id } } }
        }
      }
    }
  }
}
"""


def ler(numero):
    resposta = subprocess.check_output(
        ["gh", "api", "graphql", "-f", f"query={CONSULTA}", "-F", f"pr={int(numero)}"],
        text=True)
    return json.loads(resposta)["data"]["repository"]["pullRequest"]


def validar(pr, sha):
    erros = []
    if pr["baseRefName"] != "main":
        erros.append("O destino deve ser main.")
    if pr["headRefOid"] != sha:
        erros.append("O PR recebeu outra revisão.")
    vinculadas = pr["closingIssuesReferences"]["nodes"]
    if len(vinculadas) != 1:
        return erros + ["Vincule exatamente uma issue em Development."]
    issue = vinculadas[0]
    numero = issue["number"]
    if issue["repository"]["nameWithOwner"] != REPO or issue["state"] != "OPEN":
        erros.append("A issue deve estar aberta neste repositório.")
    if not pr["headRefName"].startswith(f"{numero}-"):
        erros.append(f"A branch deve começar com {numero}-.")
    if re.findall(r"(?m)^Refs #(\d+)[ \t]*\r?$", pr["body"] or "") != [str(numero)]:
        erros.append(f"Inclua uma única linha Refs #{numero}.")
    for campo, chave in (("assignees", "login"), ("labels", "name")):
        esperados = {item[chave] for item in issue[campo]["nodes"]}
        atuais = {item[chave] for item in pr[campo]["nodes"]}
        if not esperados or not esperados <= atuais:
            erros.append(f"Preencha {campo} na issue e replique no PR.")
    if not issue["milestone"] or pr["milestone"] != issue["milestone"]:
        erros.append("Atribua o mesmo milestone à issue e ao PR.")
    for nome, objeto in (("PR", pr), ("issue", issue)):
        if not any(not item["isArchived"] and item["project"]["id"] == PROJETO
                   for item in objeto["projectItems"]["nodes"]):
            erros.append(f"Inclua o item ({nome}) no Project 6.")
    return erros


if __name__ == "__main__":
    erros = validar(ler(sys.argv[1]), sys.argv[2])
    if erros:
        raise SystemExit("\n".join(erros))
    print("Destino, revisão, propriedades e vínculo em Development conferidos.")
