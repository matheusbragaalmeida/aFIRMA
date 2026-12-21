"""Confere o PR e o vínculo em Development usando o estado atual do GitHub."""
import json
import re
import subprocess
import sys
import time
import urllib.request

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


def projeto_publico(tipo, numero):
    # O GITHUB_TOKEN pode omitir projetos pessoais públicos. Só aceitar o
    # campo estruturado da issue ou o widget da barra lateral do próprio PR.
    url = f"https://github.com/{REPO}/{tipo}/{int(numero)}"
    with urllib.request.urlopen(url, timeout=15) as resposta:
        pagina = resposta.read().decode()
    if tipo == "issues":
        trecho = re.search(r'data-target="react-app.embeddedData">(.*?)</script>', pagina, re.S)
        if not trecho:
            return False
        dados = json.loads(trecho[1])["payload"]["issueViewerRoute"]["data"]["repository"]["issue"]
        return dados["number"] == numero and any(
            not item["node"]["isArchived"] and item["node"]["project"]["id"] == PROJETO
            for item in dados["projectItems"]["edges"])
    inicio = f'action="/{REPO}/projects/issues/{numero}"'
    lateral = pagina.partition(inicio)[2].partition("</form>")[0]
    return bool(re.search(r'<collapsible-sidebar-widget url="/memexes/25856888/items/[0-9]+/edit_form">', lateral)
                and 'href="/users/matheusbragaalmeida/projects/6"' in lateral)


def ler(numero):
    resposta = subprocess.check_output(
        ["gh", "api", "graphql", "-f", f"query={CONSULTA}", "-F", f"pr={int(numero)}"],
        text=True)
    pr = json.loads(resposta)["data"]["repository"]["pullRequest"]
    objetos = [("pull", int(numero), pr)]
    for issue in pr["closingIssuesReferences"]["nodes"]:
        if issue["repository"]["nameWithOwner"] == REPO:
            objetos.append(("issues", issue["number"], issue))
    for tipo, identificador, objeto in objetos:
        if not objeto["projectItems"]["nodes"] and projeto_publico(tipo, identificador):
            objeto["projectItems"]["nodes"].append({"project": {"id": PROJETO}, "isArchived": False})
    return pr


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
    # O GitHub aplica os metadados em chamadas separadas logo após abrir o PR.
    for tentativa in range(3):
        try:
            erros = validar(ler(sys.argv[1]), sys.argv[2])
        except (OSError, ValueError, KeyError, subprocess.CalledProcessError):
            if tentativa == 2:
                raise
        else:
            if not erros:
                break
        if tentativa < 2:
            time.sleep(6)
    if erros:
        raise SystemExit("\n".join(erros))
    print("Destino, revisão, propriedades e vínculo em Development conferidos.")
