# Primeira contribuição para aFIRMA

Você vai preparar o computador uma vez e abrir uma tarefa por vez. Ao final, deverá conseguir entrar no Trator, compilar o projeto e consultar uma issue pelo agente. Cada uma dessas verificações pode falhar independentemente.

## Dois prompts

Instale o [Codex](https://developers.openai.com/codex/) ou abra um agente com terminal local e acesso à pasta de trabalho. Entre na sua conta. Escolha uma pasta vazia para projetos. Sem agente, siga os comandos abaixo. Uma conversa sem acesso ao computador só poderá orientar.

**1. Preparar o computador**

> Vamos contribuir com aFIRMA. Prepare este computador para desenvolver https://github.com/matheusbragaalmeida/aFIRMA. Confira o que já existe, clone se necessário e leia AGENTS.md e CONTRIBUTING.md. Configure as skills do projeto, valide a aplicação e o acesso ao GitHub. Registre o que funcionou, o que falta e de onde retomar. Deixe as credenciais comigo e não publique nada.

Depois de reiniciar, abra a mesma conversa e diga “Retome a preparação pelo diagnóstico. Confira o estado atual antes de repetir qualquer instalação”. Se mudar de conversa, leve o diagnóstico sem segredos.

**2. Escolher o trabalho**

Abra a raiz do clone no agente. Se já escolheu uma issue, substitua o link abaixo pelo dela e envie uma mensagem só com o comando.

```text
$iniciar-tarefas https://github.com/matheusbragaalmeida/aFIRMA/issues/353
```

Sem tarefa definida, envie apenas `$iniciar-tarefas`. A skill consulta a fila do Project 6 e você escolhe. O link permite ir direto à triagem. O projeto também reconhece `/iniciar-tarefas`. Citar o comando em uma pergunta não inicia o fluxo.

## Onde a tarefa fica

Na versão 7.5, a skill informa o clone principal, a branch e a pasta de edição. Abra o clone principal para escolher uma tarefa. Para conferir ou editar o código de uma issue, abra o worktree indicado na conversa. Ao retomar, confira a pasta com `git worktree list`.

Se ainda não houver um clone confirmado, informe o caminho existente ou onde criar o novo. Pode responder “Documentos”. No Windows, a pasta pode estar no OneDrive. Para guardar a escolha, diga “Use este clone como padrão”. Uma escolha só para a sessão preserva a preferência anterior.

No Bash, a partir da raiz escolhida, confira a localização sem alterar a preferência.

```bash
S="$PWD/.agents/skills/iniciar-tarefas/scripts"
python3 "$S/repositorio.py"
git status --short --branch
git worktree list
```

O primeiro comando Python deve mostrar a raiz principal. Se houver duas cópias, confira os caminhos antes de escolher. Windows e WSL guardam preferências separadas. Veja [como definir ou trocar o padrão](.agents/skills/iniciar-tarefas/references/execucao.md).

O lote e o relato semanal ficam em `work/` no clone principal, salvo configuração pessoal. Mantenha pacotes privados fora do Git e de pastas compartilhadas. Em caso de falha, informe a issue e o último passo confirmado para retomar sem repetir publicações.

## Antes de instalar

Com o repositório disponível, abra a tela de boas-vindas a partir da raiz. Ela funciona mesmo sem Java, Docker ou banco.

- No PowerShell, em uma cópia local do Windows, execute `.\scripts\diagnostico.ps1`. Acrescente `-SemAbrir` para obter apenas o caminho do HTML.
- No Linux ou Ubuntu do WSL, execute `./afirma --diagnostico`. Acrescente `--sem-abrir` para usar sem navegador. Sem um abridor de arquivos, abra o caminho indicado manualmente.

O Windows pode bloquear scripts na pasta de rede do WSL ou exigir assinatura. Preserve a política de execução. Use uma cópia local revisada quando permitido ou faça a conferência no Ubuntu. Nesse caso, o resultado descreve os recursos do WSL. Confira o Windows separadamente.

Expanda os itens para revisar as ações propostas. O diagnóstico só grava uma página temporária local. Nada é instalado ou reconfigurado. **Exportar relatório** salva um JSON para revisão. Confira o conteúdo antes de compartilhar. Execute de novo após ajustes. Se o guia em localhost na porta 8081 já responder, use **Abrir guia** para continuar.

## Do Windows limpo ao Ubuntu

1. Abra o PowerShell como administrador. Confira `Get-PSDrive C`, `winget --version`, `wsl --status` e `wsl -l -v`. Se faltar WinGet, atualize o Instalador de Aplicativo na Microsoft Store. A presença de wsl.exe sozinha não comprova instalação.
2. Sem WSL, execute `wsl --install`. Aceite a elevação e salve o trabalho antes de reiniciar. Se o WSL já existir, execute `wsl --update`. Se a lista estiver vazia ou mostrar apenas `docker-desktop` (uso interno do Docker), confira `wsl -l -o` e execute `wsl --install -d Ubuntu-24.04`. Reutilize um Ubuntu compatível.
3. Abra Ubuntu pelo menu Iniciar ou execute `wsl -d Ubuntu-24.04`. Crie o usuário e a senha Linux no terminal. Se o agente disser que aguarda OOBE, conclua essa etapa na janela do Ubuntu. A senha não aparece ao digitar. Confira no PowerShell se `wsl -l -v` mostra a distribuição com versão 2. Se o asterisco estiver em docker-desktop, use `wsl --set-default Ubuntu-24.04` com o nome exato da sua distribuição. Se a máquina virtual falhar, confira Plataforma de Máquina Virtual nos recursos do Windows, reinício pendente e virtualização no Gerenciador de Tarefas, em Desempenho > CPU. Consulte a [instalação da Microsoft](https://learn.microsoft.com/pt-br/windows/wsl/install).
4. No Windows, execute `winget install -e --id Docker.DockerDesktop`. Abra o Docker Desktop, revise os termos e aguarde o motor iniciar. Use contêineres Linux, motor WSL 2 e habilite a distribuição em Settings > WSL integration (em algumas versões, dentro de Resources). Se instalou o Ubuntu depois do Docker, confira a integração novamente. Aplique e confira a [integração do Docker](https://docs.docker.com/desktop/features/wsl/). Na versão 4.103, ative **Enable integration with my default WSL distro** se o Ubuntu for o padrão. Clique em **Apply** antes de subir o projeto. A aplicação dessa mudança pode reiniciar o motor e parar os serviços. Se isso ocorrer, volte ao diretório e terminal usados para subir o ambiente e execute `docker compose -f compose.local.yaml up -d --no-build --no-recreate`. Evite instalar um segundo motor no Ubuntu.
5. Instale a [extensão Bitwarden](https://bitwarden.com/download/) no navegador do Windows e desbloqueie o cofre para o primeiro acesso.

## Ferramentas no Ubuntu

Use o terminal Ubuntu daqui em diante. Em Linux com Ubuntu já configurado, comece aqui com Docker e Compose disponíveis. Confira as [versões](TECHSPECS.md#ambiente-do-contribuidor). Instale só o que faltar.

```bash
sudo apt update
sudo apt install git gh jq curl ripgrep python3 unzip zip ca-certificates
git --version
gh --version
jq --version
curl --version
rg --version
python3 --version
bash --version
docker version
docker compose version
docker info
df -h ~
```

Se o cliente Docker não encontrar o servidor, volte à integração. Confira `gh project field-list --help` e `gh api --help | grep -F -- --slurp`. No Ubuntu 24.04, o gh 2.45.0 passou no preflight, mas falhou ao consultar comentários paginados. Se faltar o comando ou a opção, atualize pelo [repositório oficial do gh](https://github.com/cli/cli/blob/trunk/docs/install_linux.md). Para o JDK 25, confira `apt-cache policy openjdk-25-jdk`. Com candidato disponível, use `sudo apt install openjdk-25-jdk`. Sem candidato, escolha o JDK 25 Linux da arquitetura indicada por `uname -m` no [Temurin](https://adoptium.net/temurin/releases/?version=25), extraia em uma pasta própria e aponte JAVA_HOME para a pasta que contém bin/java. Inclua "$JAVA_HOME/bin" no início do PATH.

Confira `apt-cache policy nodejs`. O Ubuntu 24.04 pode oferecer Node 18 e o projeto usa 22. Se já tiver Node 22 e npm no terminal do agente, pule a instalação. Para Node, siga a [instalação do nvm](https://github.com/nvm-sh/nvm#installing-and-updating), reabra o Ubuntu e execute `nvm install 22` e `nvm use 22`. Confirme `java -version`, `javac -version`, `node -v` e `npm -v`. Se o agente encontrar versões diferentes, peça que mostre `pwd` e `type -a git node java python3 docker` no próprio terminal. O runtime embutido do editor pode mascarar ferramentas ausentes.

## Clone e acesso

```bash
mkdir -p ~/projetos
cd ~/projetos
git clone https://github.com/matheusbragaalmeida/aFIRMA.git
cd aFIRMA
git status --short --branch
git remote get-url origin
git config user.name
git config user.email
```

Se já existe clone Linux, entre na raiz e pule a clonagem. Se faltar identidade, configure no clone `git config user.name "Seu Nome"` e `git config user.email "seu-email-de-commit"`. Use o endereço privado fornecido pelo GitHub se preferir. Preserve edições ao migrar do Windows. Erros como `bash\r` indicam finais de linha. Confira `git ls-files --eol afirma mvnw .agents/skills/iniciar-tarefas/scripts/preflight.sh`. Espere `w/lf`.

Abra o projeto no agente usando o Ubuntu como ambiente de execução. As [skills do Codex](https://developers.openai.com/codex/skills/) já vêm em `.agents/skills`. Confira `ls .agents/skills/*/SKILL.md`. Devem aparecer iniciar-tarefas e grill-me. Reabra a sessão na raiz se o seletor de skills não as listar. Evite cópias globais que podem ficar desatualizadas.

```bash
gh auth login --hostname github.com --git-protocol https --web --scopes read:project
gh auth status
gh project view 6 --owner matheusbragaalmeida --format json --jq .title
bash .agents/skills/iniciar-tarefas/scripts/preflight.sh "$PWD"
```

Faça o login pessoalmente. Se o WSL não abrir o navegador, abra no Windows o endereço mostrado pelo gh e informe o código somente na página de autorização do GitHub. Mesmo com login válido e acesso às issues, o quadro pode falhar. Se aparecer `missing required scopes [read:project]` ou `INSUFFICIENT_SCOPES` para projectV2, execute `gh auth refresh -h github.com -s read:project` no mesmo Ubuntu. Conclua a nova autorização e repita os dois últimos comandos. Confirme o título **aFIRMA | Engenharia de Software** e a base **main** antes de iniciar a tarefa. Para operações autorizadas de escrita no quadro, confira o escopo `project` e a permissão da conta com o mantenedor. Escopo não concede acesso à equipe. Se o quadro estiver indisponível, continue a preparação local e peça acesso. O preflight espera origin oficial, origin/main e o quadro aFIRMA | Engenharia de Software. Um fork em origin não passa nessa verificação. Preserve os remotos existentes. Leia também os avisos de Compose mesmo se o comando terminar com sucesso.

## Explore o código com o Understand Anything (opcional)

O [Understand Anything](https://github.com/KnowifyLab/Understand-Anything) permite explorar visualmente a arquitetura da FIRMA, entender dependências e identificar o impacto de alterações no código pelo Codex.

### Instalação

No Linux ou WSL, com Git, Node.js 22 ou superior e npm instalados, execute na raiz do projeto:

```bash
bash scripts/instalar-understand-anything.sh
```

Reabra o Codex na pasta do projeto para carregar as novas habilidades.

### Como usar

| Comando | Finalidade |
|---|---|
| `$understand` | Gerar ou atualizar o mapa do projeto. |
| `$understand-dashboard` | Explorar o mapa visualmente no navegador. |
| `$understand-explain` | Entender uma funcionalidade ou componente. |
| `$understand-diff` | Analisar o impacto das alterações no código. |
| `$understand-onboard` | Conhecer a arquitetura do projeto. |
| `$understand-chat` | Fazer perguntas sobre o código. |

### Exemplos de uso

```text
$understand
```

```text
$understand-explain Como funciona a autenticação do Trator?
```

```text
$understand-diff Quais funcionalidades podem ser afetadas pelas minhas alterações?
```

### Quando utilizar

- Ao conhecer uma funcionalidade existente.
- Antes de uma refatoração.
- Ao investigar dependências entre componentes.
- Durante a revisão de alterações.

O uso é opcional e sob demanda. O fluxo `$iniciar-tarefas` permanece independente.

O mapa é armazenado localmente em `.ua/` e fica fora do Git. Cada desenvolvedor gera e atualiza seu próprio mapa. A análise pode consumir créditos ou limites de uso do Codex.

## Verifique o produto

Antes de executar, considere o espaço em disco e as portas dos [serviços locais](TECHSPECS.md#serviços-locais). O wrapper baixa Maven e dependências, a compilação escreve em target/ e o Compose cria imagens, redes, bancos e volumes persistentes. Leia [MANUTENCAO.md](MANUTENCAO.md) antes de testar. Pare na primeira falha.

```bash
./mvnw -v
./mvnw -B -ntp compile
docker compose -f compose.local.yaml config --quiet
docker compose -f compose.local.yaml up -d --build
docker compose -f compose.local.yaml ps -a
curl -sS -o /dev/null -w '%{http_code}\n' http://localhost:8081/
```

Espere BUILD SUCCESS, configuração válida e serviços de longa duração ativos. Se houver erro, confira `docker compose -f compose.local.yaml logs --tail=80` localmente e retire dados privados antes de compartilhar. Se 8081 já estiver em uso, identifique o processo e o projeto servido antes de agir. Para pausar use `docker compose -f compose.local.yaml stop`. Preserve os volumes.

Na primeira partida, um 502 pode aparecer enquanto o serviço java indica `health: starting`. Aguarde `healthy` e repita a consulta. Se persistir, confira os logs de java e proxy. As tarefas chatwoot-preparar e mathesar-integrar terminam com `Exited (0)` quando dão certo. Para o SMS, consulte [a rota de saúde](http://localhost:3001/health). A raiz pode responder 404 mesmo com o serviço saudável.

Uma resposta HTTP sozinha não comprova acesso. Abra [a FIRMA](http://localhost:8081/), escolha **Entrar**, revise o administrador, configure ou pule SMS e WhatsApp, informe as credenciais dos serviços no assistente e cadastre a passkey no Bitwarden. Confirme que o Trator abre. Saia e entre de novo. Em uma instalação existente, use sua conta. Nunca cole senhas, tokens ou passkeys no chat.

Peça um relatório com uma linha por etapa, contendo comando, versão encontrada, resultado observado e próxima ação. Separe compilação, produto, autenticação e Project. Só marque cada etapa depois de ver a evidência.

## Aula prática de programação com IA

**Comece escrevendo a sua experiência.** Imagine que você é músico. Escreva em suas palavras antes de abrir o chat.

> Ontem precisei abrir cada contrato para descobrir quem faltava assinar. Quero ver os nomes pendentes na etapa da faixa. Se todos assinaram, quero ver que posso avançar.

**Peça perguntas antes de código.** Experimente “Leia meu relato e o PRD. Pergunte o que muda a decisão. Não invente requisitos nem publique a issue.” Decida quem pode ver nomes, o que fazer com uma assinatura recusada e qual caso fica para depois. A IA pode sugerir opções. Você define a regra.

**Transforme a decisão em uma issue.** Diga “Formalize meu texto no modelo abaixo. Preserve meu exemplo, destaque dúvidas e me mostre a prévia.” Compare com seu relato. Só depois autorize publicar. Se o pedido envolver duas decisões independentes, separe as entregas.

```markdown
Título: Mostrar quem ainda precisa assinar na etapa da faixa

## Problema e resultado esperado
Hoje abro cada contrato. Quero descobrir na etapa de quem depende o avanço.

## Critérios de aceite
- [ ] Com Ana e Beto, se Ana assinou, aparece apenas Beto como pendente.
- [ ] Após Beto assinar e recarregar, a etapa não indica pendências.

## Limites e dúvidas
Definir quem pode ver nomes. Não mudar o envio de convites.
```

**Conduza a implementação.** Use o segundo prompt com o link real. A [skill](.agents/skills/iniciar-tarefas/SKILL.md) confere o quadro, responsável e trabalho anterior, prepara um diretório isolado por issue e acompanha implementação, revisão e teste. A [grill-me](.agents/skills/grill-me/SKILL.md) ajuda a esclarecer decisões abertas. Peça “Mostre qual mudança atende a cada critério e o que ficou sem testar”. Confira o diff com `git diff` e veja arquivos novos com `git status --short`.

**Faça o teste você mesmo.** Repita o exemplo com dados fictícios. Se falhar, responda “Após Ana assinar, recarreguei e os dois nomes continuaram pendentes. Esperava só Beto”. A correção continua na mesma issue. Se funcionar, aprove o teste. Revise depois o texto do PR, que é o pedido de integração na main. Autorize separadamente o envio e abertura do PR e, depois da CI, o merge. A aprovação do teste não autoriza publicar.

## Como registrar o trabalho

Os exemplos de estrutura vêm das issues [#331](https://github.com/matheusbragaalmeida/aFIRMA/issues/331) e [#332](https://github.com/matheusbragaalmeida/aFIRMA/issues/332), dos PRs [#356](https://github.com/matheusbragaalmeida/aFIRMA/pull/356) e [#357](https://github.com/matheusbragaalmeida/aFIRMA/pull/357) e dos commits 84b9899 e 6e7b43a. Inclua prioridade e épico na issue apenas quando definidos.

**Commit.** Registre uma mudança coerente. Siga a [autoria do projeto](.agents/skills/iniciar-tarefas/references/worktrees.md#autoria-dos-commits) e preencha os dados reais da sessão. Exemplo para a documentação desta tarefa.

```text
docs(contribuicao): orientar o primeiro acesso no Windows

Separa a preparação local da escolha da issue e explica como
confirmar o acesso ao produto e ao quadro.

Modelo: <identificador completo do executor>
Esforço: <nível usado>
Refs: #353
```

**PR.** Após o teste manual e a aprovação da prévia, abra o PR em rascunho. Marcar como pronto pode disparar a integração automática, o fechamento da issue e a publicação da imagem. Aguarde a CI verde e a autorização de merge para a revisão conferida. Copie o [modelo completo](.agents/skills/iniciar-tarefas/references/template-pr.md). Use título no padrão do commit e abra o corpo com `Refs #<número>`. Preencha O que, Por que, Como, Mudanças principais, Como testar, Arquivos auxiliares e banco, Testes executados e Riscos. Informe o resultado esperado em cada passo, limites e comandos realmente executados. Confira responsáveis, labels, Project e milestone na prévia. Deixe explícito o que depende do mantenedor.

## Operaton no guia de instalação

Use o Compose local com o gateway. Suba também o serviço `operaton` se escolher Docker. O motor 2.2.3 usa o mesmo PostgreSQL 18 da aplicação, com banco e conta `operaton` separados. O contêiner de preparação confirma o acesso sem trocar a senha de uma conta existente. A porta do motor fica na rede interna. As credenciais de desenvolvimento do Compose são exclusivas do ambiente descartável. Defina `OPERATON_DB_SENHA` e `OPERATON_SENHA_LOCAL` antes da primeira inicialização de um ambiente persistente.

No guia, abra Serviços, Operaton, Configurar e Origem. Selecione Docker, Local autorizado ou Externo. O passo 2 recebe as senhas e o passo 3 configura todos os serviços obrigatórios. Apenas o pareamento dos aparelhos pode ser pulado. Para um servidor já instalado use HTTPS, configure `APP_INSTALACAO_LOCAL_OPERATON` com a origem e forneça `OPERATON_URL` com essa mesma origem seguida de `/engine-rest/`. Para um servidor externo, confirme a origem no guia. Use uma conta técnica em `OPERATON_USUARIO` e `OPERATON_SENHA`. O guia não envia a senha padrão da FIRMA. Habilite a autenticação da API e o histórico no servidor escolhido. Teste a conexão antes de salvar. Se houver recusa, confira a conta no servidor, aguarde o fim de eventual bloqueio e corrija as variáveis antes de recriar somente o Java.

A verificação de conexão consulta definições. Para executar uma publicação, implante uma definição executável com chave `assinatura` e `versionTag` igual ao UUID da publicação Rdn. No Docker local, publique a regra de referência e rode `bash scripts/publicar-operaton.sh NOME_DO_PROJETO` no WSL. O script verifica a estrutura, consulta a versão e instala o [modelo de execução](src/main/resources/processos/assinatura-operaton.bpmn) se ela ainda não existir. Em um servidor autorizado, substitua PUBLICACAO_RDN pelo UUID da publicação no mesmo arquivo antes de implantá-lo. Uma definição única é localizada pela chave e pela versão. Para fixar o identificador, use `OPERATON_DEFINICAO_ASSINATURA`. Sem definição correspondente o início fica bloqueado. O diagrama de referência é ilustrativo. Não o publique como executável sem implementar suas atividades. O administrador pode consultar [Serviços](http://localhost:8081/instalacao#operaton) e expandir os comandos em conferência. Uma nova tentativa com a mesma chave pendente apenas consulta o histórico.

### Cópia e recuperação do Compose de desenvolvimento

1. Interrompa as gravações e pare todos os serviços do projeto. Preserve externamente as variáveis de ambiente, os arquivos adicionais de Compose e a revisão em uso. O diretório de cópia contém segredos e dados privados. Use armazenamento criptografado fora do Git.
2. Na raiz, execute `bash scripts/copia-operaton.sh copiar PROJETO DIRETORIO_NOVO`. A cópia a frio inclui os dois bancos no volume PostgreSQL, MinIO, Redis, o volume Java, a configuração resolvida do Compose de desenvolvimento e os hashes.
3. Com uma cópia confiável, execute `bash scripts/copia-operaton.sh restaurar NOVO_PROJETO DIRETORIO_DA_COPIA`. Use a mesma versão principal do PostgreSQL. O script recusa volumes existentes e deixa o destino parado. Compare a configuração salva com a configuração do destino e recupere as variáveis protegidas antes de iniciar.
4. Suba o projeto restaurado em isolamento. Confira versões publicadas, chaves de negócio, objetos do MinIO, dados necessários do Redis e comandos pendentes. Só libere o acesso após conferir a consistência. Para manutenção individual, pare os consumidores dependentes, mantenha a cópia integral e valide as referências antes de retomar. Se algo divergir, mantenha o destino isolado e volte ao projeto de origem preservado.
