# Manutenção da FIRMA

## Estado desta revisão

| Área | Situação | Referência |
| --- | --- | --- |
| Testes automatizados | [Primeiro administrador](#primeiro-administrador) disponível localmente. Suítes anteriores de Java, navegador, scripts e skill removidas em 17/12/2026 a pedido do mantenedor. | [Critérios de liberação pendentes](PRD.md#critérios-para-liberar-uma-opção) |
| Migrações da aplicação | Nenhuma ativa. Sem Flyway ou conversão automática de bases antigas. | [Compatibilidade](DATABASE.md#inicialização-sem-migrações) |
| Instalação inicial | [GLOBAL](src/main/resources/db/estrutura-global.sql), [AssineAi](src/main/resources/db/estrutura-assineai.sql) e [Rdn](src/main/resources/db/estrutura-rdn.sql) definem a estrutura de instalações novas. | [Configuração](src/main/resources/application.yaml) |
| Verificações de engenharia | Compilação, sintaxe, build, configuração, segurança e conferência de registros de telas e tabelas. Não comprovam fluxos do produto. | [CI](.github/workflows/ci-cd.yml) |

Para conferir a [imagem de produção](docker/Dockerfile.producao) após trocar a base (#433), use o JAR empacotado e o mesmo Trivy da CI. Exija zero ocorrências altas e críticas no sistema e no JAR. Confira Java 25 e UID/GID 10001 com java -version e id como pontos de entrada, sem rede. A verificação local não publica a imagem.

O ambiente de uso e QA em [localhost:8081](http://localhost:8081) conserva os dados e volumes. A conferência de saúde dos serviços, a verificação de evidências e o botão de testar conexão são funções operacionais.

## Aba Engenharia

Somente as linhas com identificador ENG seguido de hífen e número entram no pacote da aba. Use texto simples revisado, caminhos relativos e número da issue. Não inclua conteúdo privado, comandos, endereços de infraestrutura ou credenciais. O estado descreve a evidência da revisão indicada. Atualize a linha ao substituir a evidência. A grade não consulta a máquina em execução.

| ID | Categoria | Issue | Finalidade | Ambiente | Estado | Arquivo | Evidência | Impacto | Recuperação |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ENG-01 | Testes | 296 | Cobertura do Trator | Navegador | Cobertura ausente | MANUTENCAO.md | Suítes retiradas em c4e00b5 | A CI não demonstra o fluxo completo | Redefinir os casos antes de restaurar a suíte |
| ENG-02 | Banco | 342 | Bloquear esquema GLOBAL incompatível | PostgreSQL 18 isolado | Execução observada | src/main/resources/db/estrutura-global.sql | Guarda de GlobalUsuarioSms conferida na #342 | A inicialização para antes da escrita | Preservar a base e consultar DATABASE.md e a #326 |
| ENG-03 | Ambiente | 353 | Conferir o acesso ao Project | Ubuntu no WSL 2 | Execução observada | CONTRIBUTING.md | Preflight confirmado na #353 | Sem permissão de leitura a triagem falha | Rever a autorização da conta no GitHub |
| ENG-04 | Testes | 332 | Identificar limites da avaliação da skill | Simulação | Execução observada | MANUTENCAO.md | Quatro sessões na #332 | Sem custo por aceite real | Repetir com tarefas equivalentes |
| ENG-05 | Testes | 296 | Revisar verificador legado | CI | Desatualizado | MANUTENCAO.md | A #296 pressupõe arquivos removidos | A receita antiga não é reproduzível | Conferir a cobertura retirada |
| ENG-06 | Banco | 326 | Revisar conversões históricas | Base legada | Cadastrado | DATABASE.md | Escopo da #326 sem conversão aprovada | Estrutura antiga pode impedir a partida | Consultar o mantenedor antes de converter |

## Como localizar uma mudança

Antes de uma mudança crítica, siga o [roteiro de recuperação](REVERSAO.md).

Consulte a [dívida técnica por módulo](DIVIDA_TECNICA.md) para localizar evidências, responsáveis e critérios de encerramento.

1. Comece pelo [aviso prévio](AGENTS.md#antes-de-criar-ou-executar). Localize o arquivo ou cenário no registro abaixo. Uma conferência pontual não cria uma suíte de regressão.
2. Para banco, confira a [ordem de inicialização](src/main/resources/application.yaml), a [compatibilidade](DATABASE.md#inicialização-sem-migrações) e o [aceite com SHA-256 do DDL](DATABASE.md#autorização-para-novas-tabelas). A estrutura nova fica separada da conversão de bases antigas para evitar alterações silenciosas nos registros.
3. Na [entrega da skill](.agents/skills/iniciar-tarefas/SKILL.md#entregar), cite as linhas pertinentes no [rascunho de PR](.agents/skills/iniciar-tarefas/references/template-pr.md). Ao mover ou retirar um caso, preserve sua origem e indique o destino ou a cobertura perdida.

## Cobertura retirada na integração

O [PR #347](https://github.com/matheusbragaalmeida/aFIRMA/pull/347) integrou a retirada em `c4e00b5`. A conferência da [#341](https://github.com/matheusbragaalmeida/aFIRMA/issues/341) em `98fa94a` confirmou o mesmo inventário. Para listar os arquivos retirados, use `git diff --name-only --diff-filter=D a2b1b2d c4e00b5`. As quantidades incluem auxiliares e dados.

| Origem | Perda de cobertura ou de apoio |
| --- | --- |
| `src/test` · 10 arquivos Java, 19 JavaScript e 7 recursos | Assinatura e restauração, instalação, passkeys, Tratores, relacionamento, integrações e vetores de Nostr. |
| `scripts/` · 12 arquivos | Conferências de PDFs, campos, preservação de dados, tabelas, mensagens e chat. |
| `.agents/skills/iniciar-tarefas/` · 3 testes, 2 scripts e 1 guia | Regressões das operações do GitHub e dos controles locais, conferência de acesso e diagnóstico de testes instáveis. Os resultados da versão 7.3 valem apenas para aquela versão. |

Três arquivos chegaram depois da limpeza inicial e entraram nessa contagem.

| Arquivo retirado | Cobertura perdida |
| --- | --- |
| `src/test/java/com/afirma/assina/RdnBancoTest.java` | Vínculo à versão publicada da regra e preservação do histórico de assinaturas. |
| `src/test/js/chatwoot-instalacao.test.cjs` | Restauração da caixa do Chatwoot e encaminhamento único de respostas. |
| `.agents/skills/iniciar-tarefas/tests/test-telas.py` | Conferência das regras de aprovação de telas no índice e na CI. O verificador continua ativo. |

**CI.** O [POM](pom.xml) deixou de incluir as dependências de teste. A [CI de 98fa94a](https://github.com/matheusbragaalmeida/aFIRMA/actions/runs/50100991004) compilou a aplicação Java. O Maven parou na fase `compile`, sem a etapa anterior de testes com PostgreSQL. Passaram as verificações de JavaScript, Compose, dependências, segredos e CodeQL. A varredura da imagem bloqueou a publicação. Os PRs continuam sujeitos aos verificadores de telas e tabelas. A busca na CI, na skill e nos guias não encontrou chamadas às suítes retiradas.

**Trator.** A [#296](https://github.com/matheusbragaalmeida/aFIRMA/issues/296) pressupõe `scripts/verificar-tabela.py`, retirado na integração, e os quatro testes de BPMN, já retirados em `7ee3778`. Antes de retomar a issue, priorize riscos atuais como restaurar ordem e filtros após recarregar a [grade](PRD.md#consulta-no-trator) com sessão válida.

**Assinatura em revisão.** Comece pelo convite por e-mail até o PDF final. Cada opção ainda exige [regressão, execução real em homologação e aceite pessoal](PRD.md#critérios-para-liberar-uma-opção). Inclua as [falhas](PRD.md#cobertura-de-falhas) ao planejar cada etapa. Avise antes de criar ou executar casos e registre o resultado neste painel.

## Catálogo de componentes · #343

Conferência pontual de 17/12/2026 em `src/main/resources/static/guia-de-estilo.html` e `src/main/resources/static/js/guia-de-estilo.js`. Chrome com Playwright em localhost:8081, 390 e 1280 px. HTML e JavaScript servidos idênticos aos arquivos. CSS compartilhado com a preparação da #344. Dados fictícios, sem persistência.

| Cenário | Resultado nas duas larguras |
| --- | --- |
| Formulário | Tab exibiu foco de 3 px. Enter e setas selecionaram Rubrica (52 px de altura, fonte de 14 px). O olho revelou a senha. Restaurar ocultou a senha e voltou a Assinatura. |
| Mensagens | Mostrar recado criou um status. Simular erro mudou de cor sob o mouse e exibiu alerta longo com o botão de fechar dentro da tela. Restaurar fechou o alerta. |
| Alternativa nativa | Com o CSS desta branch e sem a regra de base-select na memória do Chrome, a seta selecionou Rubrica no controle nativo de 52 px. O diálogo abriu e devolveu o foco. Falta navegador sem suporte próprio. |
| Diálogo | Foco no nome. Salvar recusou espaços e preservou Azul.pdf ao reabrir. Esc e Cancelar com campo vazio devolveram o foco a Renomear. |
| Trator | Simular carregamento desabilitou o botão até concluir. Tab e Enter alternaram detalhes entre duas linhas e recolheram a última. |
| Etapas | Voltar começou desabilitado. Avançar e Voltar levaram o foco ao título correto. |

Instalação, acesso e senha legada foram mapeados no código. Os exemplos do guia não comprovam os fluxos desses módulos.

## Aviso prévio

Antes de criar arquivos, informe no chat o caminho exato de cada um, por que é necessário e o efeito esperado. Inclua os gerados indiretamente. Antes de criar ou executar testes, informe cenário, comando e ambiente. Para migrações, tabelas e colunas, indique arquivo, nomes físicos, tipos, restrições, impacto nos dados e recuperação. Siga os aceites de [AGENTS.md](AGENTS.md).

## Registro de testes e mudanças de banco

O [hook](.agents/skills/iniciar-tarefas/scripts/hooks/pre-commit) e a [CI](.github/workflows/ci-cd.yml) usam o [verificador de registros](.agents/skills/iniciar-tarefas/scripts/tabelas-guard.py) para conferir o caminho dos arquivos novos em pastas de testes e migrações e por nomes convencionais, como `*Test.java`, `*.test.cjs` e `V1__*.sql`. Escreva o caminho completo relativo à raiz entre crases. Sem uma linha com o caminho reconhecido, a verificação falha. A revisão humana confere a ordem do aviso, a finalidade, o resultado observado, nomes fora das convenções e mudanças em arquivos existentes, inclusive colunas e cenários novos.

Inclua uma linha por teste ou mudança no mesmo trabalho. Para arquivos com vários casos, use o nome do método ou cenário junto ao caminho. No estado, distinga o que foi observado do que continua pendente. Não inclua segredos.

| Data e origem | Tipo e arquivo | Finalidade | Execução e ambiente | Resultado esperado, impacto e reversão | Estado |
| --- | --- | --- | --- | --- | --- |
| 22/12/2026 · #416 | `scripts/diagnostico.ps1`, `scripts/diagnostico.sh` e `afirma` | Conferir o computador antes da instalação | PowerShell 7.7 em cópia local e Bash no WSL, sem abrir a tela | Gerar HTML temporário sem instalar programas | Ambos detectaram o motor Linux, Compose e o guia em 8081. A política bloqueou a execução direta na pasta de rede e no Windows PowerShell 5.1. O analisador do 5.1 aceitou a sintaxe |
| 22/12/2026 · #416 | `scripts/diagnostico.html` e `scripts/diagnostico.js` | Verificar detalhes, estados e exportação | Edge a 390 e 1366 px, dados observados e computador simulado com poucos recursos | Navegar pelo teclado e exportar só campos previstos | Doze verificações, abertura por Enter, acesso condicional ao guia e JSON sem o marcador de teste passaram. A página não fez pedidos de rede |
| 22/12/2026 · #415 | `src/main/java/com/afirma/assina/ControleInstalacao.java` | Conferir a entrada no guia | Edge em 390 e 1366 px, localhost nas portas 8081 e 8082 | A instalação com passkey exige login, a inicial permite avançar | Sem sessão em 8081, a página redirecionou para Entrar e a API recusou com 401. Em 8082, o guia avançou até Senha sem criar contas |
| 22/12/2026 · #415 | `src/main/java/com/afirma/assina/AutorizacaoInstalacao.java` | Conferir sessão inicial, administrador e negação por padrão | Java 25 com perfis simulados | Recusar sessão expirada, acesso remoto, operação desconhecida e usuário sem autorização | Prazo de 30 minutos, renovação, expiração e perfis passaram. Sem passkey real |
| 22/12/2026 · #415 | `src/main/java/com/afirma/assina/ProgressoInstalacao.java` e `src/main/resources/static/js/instalacao.js` | Verificar origem, repetição, limites e logs | Docker qa415 em localhost:8082 com Redis separado para preservar as cotas de 8081 | Recusar repetição e excesso sem parar o monitor | HTTP 401, 403, 400, 409 e 429 conferidos. Monitor respondeu 200. Marcadores de senha, cookie e operação ausentes nos logs Java. Sem exclusão de dados |
| 22/12/2026 · #414 | `src/main/resources/static/js/instalacao.js` e `src/main/resources/static/js/servicos-instalacao.js` | Verificar senha padrão, substituições e vínculo | Edge a 390 e 1366 px em guia.invalid e localhost:8081 | Excluir contas externas da senha padrão e bloquear avanço sem vínculo | Na simulação, recusa, nova tentativa e envio com senhas mistas ou todas próprias passaram. No guia local, conferidos personalização, destino local e adiamento sem criar contas |
| 22/12/2026 · #414 | `src/main/java/com/afirma/assina/AutenticacaoDestino.java` e `src/main/java/com/afirma/assina/ServicoInstalacao.java` | Conferir autenticação e seleção de senha | Java 25, servidor HTTP simulado em loopback e API local | Recusar credenciais inválidas e mudança de destino | Quatro serviços simulados aceitaram e recusaram login. Desserialização e escolha de senha passaram. A API local recusou endereço divergente. Pendente autenticação real nos quatro provedores |
| 21/12/2026 · Grafia | `.agents/skills/iniciar-tarefas/scripts/voz-guard.sh` e `.agents/skills/iniciar-tarefas/scripts/projeto.py` | Impedir artigo duplicado em títulos e descrições de issues e épicos | Bash e Python locais, GitHub simulado e prévia de edição da #411 | Recusar texto inválido antes da escrita e preservar URLs e identificadores | 25 entradas, quatro bloqueios e uma edição parcial simulada passaram. Prévia sem escrita remota |
| 21/12/2026 · #427 | Serviços acima de Senha · `src/main/resources/static/js/instalacao.js` | Acompanhar a prontidão com a edição bloqueada | Edge via Node, guia.invalid em 390 e 1280 px | Avançar, abrir detalhes por teclado e voltar | A tabela permaneceu visível, o n8n simulado passou de aguardando a disponível e a edição voltou com Voltar. Nenhum envio de alteração |
| 21/12/2026 · #427 | Guia · `src/main/resources/static/js/progresso-instalacao.js` e `src/main/java/com/afirma/assina/ProgressoInstalacao.java` | Conferir prontidão, isolamento, fila, erro parcial e retomada | WSL, Maven offline, consultas locais e Edge via Node em 390 e 1280 px | Consultar apenas eventos da operação e repetir somente consultas após perder contato | n8n disponível com ação para Senha, teclado funcional, outra chave recebeu lista vazia e origem inválida recebeu 403. Fila, queda, limite e recarga passaram em origem fictícia. Sem ensaio de criação real de contas |
| 21/12/2026 · #427 | Controladores · `scripts/limpar-servico-local.py` e `scripts/reiniciar-instalacao-local.py` | Conferir ordem dos eventos de limpeza | Python com execução Docker simulada | Registrar parada, exclusão e início e manter o diário da recriação completa no host | Sequências simuladas conferidas. No primeiro ensaio do navegador, uma interceptação incorreta atingiu duas vezes a limpeza real do n8n de revisão. O volume foi recriado, sem backup localizado. O serviço aguardava o proprietário antes e depois. Os testes seguintes usaram origem fictícia. Limpeza completa real não executada |
| 20/12/2026 · #383 | Serviço opcional · `compose.n8n.yaml` | Verificar isolamento, prontidão e persistência | Docker Compose, projeto descartável prova383, fluxo inativo importado pela CLI | Recriar o serviço mantendo o volume. Parar o complemento para desativar | Editor restrito a 127.0.0.1, prontidão 200 na rede e fluxo preservado. Configuração base sem n8n. Sem teste de instalação completa |
| 20/12/2026 · #383 | Destinos · `src/main/java/com/afirma/assina/ServicoBots.java` | Limitar o acesso local ao webhook configurado | Java 25, JShell, validação com e sem habilitação | Aceitar HTTPS público e liberar apenas o webhook interno no modo local. Sem envio de dados | 16 verificações passaram, incluindo porta incorreta, caminho codificado, credenciais na URL e loopback. Sem conversa real |
| 20/12/2026 · #384 | Retomada real · `src/main/resources/static/js/instalacao.js` e `compose.n8n.yaml` | Reproduzir falha parcial sem repetir contas | Edge, instalação descartável na porta 8083, Maily interrompido durante a configuração | Preservar o administrador e as outras integrações, religar Maily e retomar sem senha | DocuSeal, Chatwoot, Mathesar e n8n prontos. A primeira tentativa imediata falhou. Após aguardar o serviço, chegou à passkey com mesmo ID e demais dados intactos. Rede interna eliminou 403 após recriar. Na porta 8082, retomada até a senha a 390 e 1280 px, sem envio |
| 21/12/2026 · #413 | Serviços · `servicos-instalacao.js` | Conferir o padrão de Configurar e Vincular conta | Edge 390 e 1280 px na revisão 8086 | Abrir o n8n pronto e comparar DocuSeal e n8n com bloqueios simulados | Ações com as mesmas classes e ícones, quatro opções de origem na mesma ordem e diálogo de vínculo compartilhado. Sem envio de credenciais nem alteração do destino |
| 21/12/2026 · #413 | Guia · `ServicoInstalacao.java` e `servicos-instalacao.js` | Reabrir a origem do n8n e comunicar o resultado da limpeza | Base descartável origemn8n413 e n8n Docker real. Edge a 390 e 1280 px em 8086 com respostas de limpeza simuladas | Trocar entre local autorizado, adiado e Docker, consultar novamente e conferir o diálogo após falha e sucesso | Origem persistida nas quatro trocas. Diálogo permaneceu aberto e a linha exibiu o aviso após continuar. Mathesar com conexão automática para revisao413 confirmada no integrador. Sem apagar dados reais, login no Mathesar ou conexão externa positiva |
| 21/12/2026 · #413 | Controle local · `scripts/limpar-servico-local.py` e `ControleServicosLocais.java` | Recuperar o Mathesar, conferir a conexão da instalação e separar o alcance das limpezas | Revisão 8086 em WSL, Mathesar 8306, base revisao413 e Edge em 390 e 1280 px | Simular seleção de volumes, reverter a troca de senha fictícia em transação e cancelar os diálogos | Seis planos simulados preservaram postgres_data. Django confirmou a senha fictícia antes da reversão. A conexão da base 2 permite consultar GlobalId e não permite GlobalSenhaSms. Cinco diálogos reais cancelados e divergência de senha bloqueada. Sem alteração da conta existente, exclusão real ou login final do operador |
| 21/12/2026 · #413 | Serviços · `servicos-instalacao.js`, `tabela-core.js` e `instalacao.css` | Conferir ações do Trator | Edge 390 e 1280 px na instalação isolada 8086 com três pendências reais | Playwright em memória sobre `recuperacao.cjs` com foco e Enter, alinhamento e retorno de Senha | Sete ícones com título e rótulo acessível. Ações do Chatwoot na mesma linha. Sem vínculo ou exclusão. Porta 8081 pendente |
| 21/12/2026 · #413 | Recuperação · `servicos-instalacao.js` e `ServicoInstalacao.java` | Levar erros e ações a Serviços e separar as confirmações de exclusão | Edge em 390 e 1280 px na revisão local 8086 com três pendências existentes. Respostas simuladas para vínculos e interceptação de exclusões | Conferir retorno a Senha, Voltar, cancelamento, vínculo e avanço até Passkey | Três erros e ações visíveis na tabela real, sem ações em Senha. Fluxo simulado aprovado nos dois tamanhos. API recusou confirmação trocada e vínculo fora do estado bloqueado. Nenhuma exclusão executada. Controle global indisponível em 8086 |
| 21/12/2026 · #413 | Conta Docker · `N8nInstalacao.java` e catálogo de `ServicoInstalacao.java` | Validar cadastro e retomada do proprietário sem trocar senha | n8n 3.6.8 em volumes descartáveis, bases distintas para criação e retomada em 8086 para preservar a revisão. Edge a 390 e 1280 px | Recusar senha ausente, criar proprietário, recusar senha incorreta em outra base, aceitar a original e adiar o serviço | Duas rodadas passaram. Origem Docker conferida na segunda. Com apenas n8n a senha continua visível. Ao adiá-lo o guia limpa o campo. Base e volume de revisão restaurados |
| 21/12/2026 · #413 | Etapa Serviços · `src/main/resources/static/js/instalacao.js` | Conferir seis passos, usuário e senha condicional | Edge em 390 e 1280 px na porta 8086 e chamadas à API sem dados pessoais | Voltar, adiar as três contas e avançar. Recusar logins novos fora de a a z | Ajuda abaixo da senha nos dois tamanhos. Campos alinhados no computador e empilhados no celular. Senha limpa e oculta após adiamento. Nove linhas iniciadas em Docker e Pendente. Ponte desligada exibiu aviso e impediu salvar a conexão. API recusou sete entradas inválidas e avançou para a validação cadastral com letras minúsculas |
| 21/12/2026 · #413 | Guia · `src/main/resources/static/js/servicos-instalacao.js` e `DestinosInstalacao.java` | Testar origens, autorização, mudança de domínio e retomada | Edge em 390 e 1280 px, Compose descartável na porta 8086 e PostgreSQL separado | Recusar HTTP, IP, credenciais, caminhos e origem indevida. Adiar SMS e WhatsApp. Configurar contas uma vez e recarregar | 20 verificações da API passaram. Sete serviços Docker e Mailpit local responderam. Resposta externa atrasada simulada e descartada. Quatro contas ou editores prontos e retomada até Passkey. Sem cadastro de chave, envio real por telefone ou teste positivo em domínio externo |
| 21/12/2026 · #412 | Guia · `src/main/resources/static/js/instalacao.js` | Validar ordem, transparência, n8n e retomada | Edge, 390 e 1280 px em localhost:8084. Base descartável para preservar o cadastro parcial em 8082 e a revisão em 8081 | Voltar sem perder escolhas e pular sem enviar. Criar contas fictícias só após confirmação | Cinco passos transparentes nos dois tamanhos. Recusa de HTTP, conexão local, DocuSeal, Chatwoot, Mathesar e Maily prontos. Retomada até passkey com um envio. SMS e WhatsApp dispensados. Sem passkey pessoal ou validação em 8081 |
| 20/12/2026 · #384 | Automação · `src/main/resources/static/js/instalacao.js` | Validar o guia e o gateway local | Edge, 390 e 1280 px em localhost:8082, Docker isolado | Adiar, voltar, corrigir endereço e confirmar a conexão local sem enviar o cadastro | Após incluir a rota no gateway e ajustar a barra, os dois tamanhos passaram. URL HTTP recusada com 400, n8n local com 204 e origem incorreta com 403. Sem confirmação externa real |
| 20/12/2026 · #384 | Conexão · `src/main/java/com/afirma/assina/N8nInstalacao.java` | Confirmar prontidão sem credenciais nem redirecionamentos | JShell, Java 25, resolução de n8n para o serviço de ensaio na porta 5678 | Permitir adiar e restringir acesso local ao modo habilitado. Sem gravação | 16 casos passaram, incluindo recusa de domínio com IP privado, HTTP, parâmetros, credenciais e caminho. Sem instância externa real |
| 20/12/2026 · #384 | Retomada · `scripts/VerificarPrimeiroAdministrador.java` | Preservar instalações anteriores e a seleção local após falha | PostgreSQL 18 descartável com o pedido anterior e cópia de ensaio com n8n local | Manter um cadastro e preparar a primeira passkey sem recriar serviços | Ambos passaram. A opção LOCAL permaneceu PRONTO no JSON existente. Sem mudança de esquema |
| 19/12/2026 · #366 | Acesso e projeção · `src/main/java/com/afirma/assina/ControleEngenharia.java` | Proteger a aba e a URL direta | Java 25, Thymeleaf, sessão e administrador simulados | Recusar acesso sem habilitação, perfil local, sessão ou administrador. Sem gravação | Quatro recusas 403 e um acesso com seis itens. Nas três abas, link exibido só no caso permitido. Sem login real |
| 19/12/2026 · #366 | Grade · `src/main/resources/static/js/engenharia.js` | Consultar #342 e filtrar por Banco | Edge isolado, HTML renderizado com Thymeleaf, 390 e 1280 px | Voltar com Esc e limpar filtro, sem mudar registros | Após ajustar a rolagem da aba ativa, foco devolvido, duas linhas de Banco e seis após limpar nas duas larguras |
| 17/12/2026 · #332 | Decisões · `.agents/skills/iniciar-tarefas/scripts/avaliar-sol.py` | Comparar menção, retomada, aceite parcial, QA, comentário, base e tabela | Quatro sessões Sol low, GitHub e operações simulados | Avaliar decisões sem escrita em serviços. Saídas locais descartáveis. | 28/28 pelo critério dos [sete casos](.agents/skills/iniciar-tarefas/references/avaliacao-sol.md), com ressalvas nas prévias e no relato de execução. |
| 17/12/2026 · #332 | Edições · `.agents/skills/iniciar-tarefas/scripts/avaliar-sol.py` | Conferir defeito, reuso e cobertura, com aviso prévio | Mesmas sessões, cópias descartáveis e revisão cega | Preservar soma zero, aplicar classe do guia e separar compilação de testes. | 11/12. Uma descrição parcial na 7.2.0. Sem teste do produto. |
| 17/12/2026 · #333 | Links de `decisoes/indice.md` e `decisoes/0001-aceites.md` | Localizar pelo mapa a decisão sobre telas e tabelas | `git check-ignore`, `git ls-files`, `git show` e leitura da #309 | Encontrar os destinos versionados e a evidência em `d1dd3c0`. Sem dados a reverter. | Caminhos e títulos conferidos no Git. |
| 17/12/2026 · #332 | Simulador · `.agents/skills/iniciar-tarefas/scripts/avaliar-sol.py` | Limitar gravações e registrar falhas | Python em memória, com gravações e falhas simuladas | Reproduzir 12 edições, recusar caminho inesperado e preservar uso desconhecido na falha. | Conferido com as quatro respostas, erro do processo e expiração do prazo. Eventos completos antes da última linha truncada conservaram uso e ferramentas, com tentativa inválida. |
| 17/12/2026 · #336 | Índice de `DIVIDA_TECNICA.md` | Recuperar #296 e #326 e simular a retirada de uma entrada | Git, GitHub em leitura e Python em memória | Localizar vínculos e responsáveis, preservar #326 ao retirar #296. Sem mudança remota a reverter. | Cinco entradas passaram a quatro na simulação, sem número de issue repetido. Links locais conferidos. |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/projeto.py` | Vínculo do Project | Leitura real e simulação local | Consultar issue e PR pela URL. Ignorar outro dono. Recusar vínculo duplo, arquivado ou resposta parcial. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/triagem.py` | Responsável | Simulação local | Sem responsável permite iniciar. Outra pessoa impede assumir. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/triagem.py` | PR e branch | Leitura real e simulação local | Separar menção de vínculo e contar branch local e remota uma vez. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/triagem.py` | QA após merge | Simulação local | Priorizar correção de QA na issue fechada com PR integrado. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/pr-create.py` | Prévia | Simulação local | Exibir quatro campos sem gravar. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/pr-create.py` | Edição | Simulação local | Bloquear PR fechado ou SHA diferente e detectar divergência do texto relido. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/metadados.py` | Publicação | Simulação local | Recusar branch e corpo que identificam outra issue. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #334 | `.github/CODEOWNERS` | Roteamento da [matriz](.github/revisao.md#matriz-de-conferência) | Python com pathspec em memória sobre `git ls-files` e leitura de permissões via `gh api` | Conferir padrões, conta, precedência e caminho comum sem alterar o GitHub. | 12/12 casos iniciais. A revisão identificou consumidores de credenciais ausentes. Com acesso, Inventor e relacionamento, passaram 18/18 casos, 46 padrões ativos e uma sobreposição. Apenas o mantenedor tem escrita. Validação do GitHub e pedido real pendentes. |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/ship-main.sh` | Merge | Bash com gh simulado local | Recusar erro de consulta, verificação ausente na resposta ou SHA divergente na exceção. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/lote.py` | Cobertura | Simulação com entrada corrigida local | Distinguir contador ausente de zero em dicionário por issue. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #335 | `.github/ISSUE_TEMPLATE/defeito.md` | Reproduzir perda de filtro e preservar ordem | Python local, YAML, Markdown e simulação em memória de `projeto.py create --dry-run` e `pull.py` | Conferir exemplo oculto e corpo em `fila.md`. Sem publicação. | Corpo preservado. Ao omitir o comportamento a preservar, o campo ficou visível e vazio. |
| 17/12/2026 · #335 | `.github/ISSUE_TEMPLATE/evolucao.md` | Identificar pendências da coleta e preservar convites | Mesma simulação local | Conferir exemplo oculto e corpo em `fila.md`. Sem publicação. | Corpo preservado. Decisão de tela omitida ficou sem resposta. |
| 17/12/2026 · #335 | `.github/ISSUE_TEMPLATE/manutencao.md` | Corrigir link sem mudar o script | Mesma simulação local | Conferir exemplo oculto e corpo em `fila.md`. Sem publicação. | Corpo preservado. Reversão omitida ficou sem resposta. O Markdown não exige preenchimento. |
| 17/12/2026 · #342 | Empacotamento · `pom.xml` | Detectar migração residual em build incremental | JDK 25, `./mvnw -B -ntp -o package` e inspeção do JAR | Marcador inerte em `target/classes/db/migration/V1__configuracao_assinatura.sql`. Sem execução de migração. | Antes, o marcador entrou no JAR. Após excluir o diretório e recriar o arquivo, só os três SQL atuais, idênticos aos fontes. Marcador retirado. |
| 17/12/2026 · #342 | Instalação · `src/main/resources/application.yaml` | Base vazia e reinício com cadastro fictício | PostgreSQL 18.7 descartável, `psql` com parada no primeiro erro e SQL do JAR em ordem, retirando os separadores `@@` | Seis tabelas previstas e linha da GLOBAL preservada na segunda execução. Contêiner sem rede, dados em memória. | Conferido. Sem iniciar Spring ou usar 8081, que deve preservar os dados. |
| 17/12/2026 · #342 | Inicialização Spring · `src/main/resources/application.yaml` | Iniciar e reiniciar o JAR com a mesma base de ensaio | Java 25, PostgreSQL 18.7 em memória e Nginx em 8081, sem volumes do QA habitual | Em rede isolada com faixa livre, conferir SHA-256 do JAR, tabelas e raiz HTTP. Descartar só os serviços do ensaio após a conferência. | Mesmo SHA-256 e seis tabelas nos dois inícios. O acesso direto falhou por escuta local do perfil. Com o proxy de desenvolvimento, HTTP 200. Sem sessão autenticada. |
| 17/12/2026 · #342 | Compatibilidade · `src/main/resources/db/estrutura-global.sql` | Bloquear esquema incompatível antes da escrita, sem mudar DDL | Mesmo ensaio, uma transação por divergência, revertida ao desconectar | Nome legado AssineAI ou, para cada uma das [quatro colunas](DATABASE.md#inicialização-sem-migrações), ausência, tipo divergente ou nulo proibido. Preservar a base e recuperar versão compatível. | 13 bloqueios esperados. Cadastro intacto. Contêiner descartado. |
| 19/12/2026 · #337 | Configuração · `docker/dev-nginx.conf` | Recusar porta 99999 | Nginx isolado, nginx -t | Bloquear publicação e reaplicar original em instância nova | Falha em 0,515 s e sucesso em 0,416 s. [Ensaio](REVERSAO.md#configuração) |
| 19/12/2026 · #337 | Guarda · `src/main/resources/db/estrutura-global.sql` | Recusar tipo divergente | PostgreSQL 18 descartável, visões temporárias | Parar antes do DDL e conferir marcador em sessão compatível | Recusa em 0,158 s e leitura em 0,153 s. [Limites](REVERSAO.md#compatibilidade) |
| 17/12/2026 · pedido do mantenedor | Esquema · `src/main/resources/db/estrutura-global.sql` | Reunir na definição inicial os campos existentes de SMS e certificado | Inicialização SQL | Sem conversão de credenciais. Se o esquema for incompatível, preservar a base e voltar à versão compatível. | Consolidado |
| 17/12/2026 · pedido do mantenedor | Esquema · `src/main/resources/db/estrutura-assineai.sql` | Retirar a renomeação de tabela e colunas legadas | Inicialização SQL | O nome legado bloqueia a inicialização antes de criar uma tabela paralela. Preservar a base e voltar à versão compatível. | Consolidado |
| 17/12/2026 · #338 | Formulário de `src/main/resources/static/guia-de-estilo.html` | Conferir reuso, foco e ícone criado por JavaScript | Chrome via DevTools em 8081, guia estático, 390 e 1280 px | Abrir com Enter, escolher Rubrica, revelar a senha e mostrar o recado. Restaurar repõe Assinatura e oculta a senha. Sem persistência. | Conferido nas duas larguras com o menu aberto antes da seleção. Alternativa sem `base-select` pendente. |
| 21/12/2026 · #430 | CI · `scripts/verificar-pr.py` | Conferir propriedades e vínculo antes da integração | Python com dados do PR #429 e cópias em memória | Aceitar somente a revisão correspondente com campos preenchidos | Dados reais aceitos e 13 variações inválidas recusadas. YAML e sintaxe do job de merge conferidos |

## Preparação do AssineAi · #345

Em 17/12/2026, o JDK 25 recompilou 216 fontes com `./mvnw -B -ntp clean package -DskipTests`. O JAR local e o servido em 8081 tinham SHA-256 iniciado em `62c1c4519d2b`. Sem suíte ou alteração de esquema.

| Cenário | Conferência e resultado |
| --- | --- |
| `scripts/verificar-fronteiras.py` | 46 controladores, 70 serviços fora do adaptador e sete exceções JDBC. Saiu o par de `ControlePreparacaoAssineAi`. |
| `ControlePreparacaoAssineAi.java` · GET sem sessão | A primeira consulta ocorreu durante a inicialização. Com o Tomcat pronto, curl recebeu 401 em recursos e 302 na página. |
| `ServicoPreparacaoAssineAi.java` · GET com sessão | Chrome e PostgreSQL 18 descartável. Após corrigir o caminho local do Playwright, duas sessões fictícias receberam 200, no-store, nome e e-mail próprios e os três canais indisponíveis. O wizard abriu para ambas. Descartar a base encerra as sessões. Sem validar login por passkey, criação de convite ou MinIO. |

## Fronteiras do backend

Em 17/12/2026, para a [#331](https://github.com/matheusbragaalmeida/aFIRMA/issues/331), o JDK 25 compilou 215 fontes com `./mvnw -B -ntp compile`. A CI passa a conferir as [duas regras](ARCHITECTURE.md#fronteiras-em-transição) com `python3 scripts/verificar-fronteiras.py`. A análise usa as classes de `target/classes`. Para o ensaio local, o verificador recebeu como argumento a cópia descartável `target/ensaio-fronteiras/classes` ou o diretório vazio `target/ensaio-fronteiras/vazio`. Sem execução do produto, acesso a dados ou alteração da compilação original.

| Verificação local | Caso e resultado observado |
| --- | --- |
| `scripts/verificar-fronteiras.py` · referências permitidas | Passaram 46 controladores, 70 serviços fora do adaptador e oito pares JDBC existentes. |
| `scripts/verificar-fronteiras.py` · controlador | `javac` recompilou cópias com campos adicionais. O verificador recusou `JdbcTemplate` em `ControleRegrasNegocio` e `NamedParameterJdbcTemplate` em `ControlePreparacaoAssineAi`, que tem exceção para outro tipo. |
| `scripts/verificar-fronteiras.py` · serviço | Recusou o campo `MinioClient` acrescentado à cópia de `ServicoPreparacaoAssineAi`. |
| `scripts/verificar-fronteiras.py` · exceção | Ao retirar `ControleCanalOficial.class` da cópia, apontou o par sem uso. |
| `scripts/verificar-fronteiras.py` · entrada vazia | Recusou o diretório sem classes e orientou compilar. |

## Controles do wizard · #344

Em 17/12/2026, Chrome e Playwright em localhost:8081, com o guia da #343, JAR da #345, sessão fictícia e PDF em memória. Os arquivos de estilo e o script servidos coincidiram com os da branch. Conferência pontual em 390 e 1280 px, sem enviar convites.

| Arquivo e cenário | Evidência e limites |
| --- | --- |
| `src/main/resources/templates/paginas/assinaturas/preparar-assinaturas.html` · seletores | Os cinco tinham rótulo e classe. A correção de `#resultado-validacao` já veio em `c4e00b5`. Tema e resultado ficaram ocultos neste fluxo. Os três seletores de Campos mediram 52 px com fonte de 14 px, como no guia. |
| `src/main/resources/static/js/preparar-assinaturas.js` · controles dinâmicos | Adicionar e remover signatário preservou a validação do e-mail vazio. Nome e título longos não alargaram a tela. Remover e Posicionar passaram de 42 e 50 px para 46 px. Cancelar aceitou nome vazio e devolveu o foco a Renomear. |
| `src/main/resources/static/css/envelopes.css` · rolagem | A barra fixa interceptou o clique automático em Renomear a 390 px. Esperar a animação não resolveu. Centralizar o botão permitiu clicar. Com a reserva de rolagem, o clique direto passou nas duas larguras. O foco ficou acima da barra ao voltar pelo teclado a partir de Escolher documento. |
| `src/main/resources/static/css/assinatura.css` · ações | Avançar manteve 58 px e fonte de 11 px no celular e 13 px na largura maior. Voltar começou desabilitado. Tab, Enter e setas permitiram posicionar Rubrica, avançar até Finalizar e voltar a Campos. Os ícones sobre o PDF mantêm a variante compacta. Cópia de link, observadores e participação da empresa conferidos só no código. |
| `src/main/resources/static/css/envelopes.css` · alternativa nativa | Retirando a regra de base-select apenas na memória do Chrome, a seta trocou Rubrica por Assinatura no seletor nativo de 52 px. Sem navegador antigo. A paginação dos convites mantém o estilo legado. |
| `.agents/skills/iniciar-tarefas/scripts/telas-guard.py` · alcance | Em dez casos Python com diff simulado em memória, recusou seletores novos sem a classe em página, fragmento e HTML estático. Aceitou os três com classe. As quatro entradas em JavaScript e CSS passaram sem análise visual. |

Os controles de acesso e as opções de assinatura continuam sujeitos aos [critérios do PRD](PRD.md#critérios-para-liberar-uma-opção).

## Integração automática de PRs (#374)

Após a CI de um PR interno para main, [Integrar PR após a CI](.github/workflows/merge-ci.yml) confere o autor com escrita, a revisão e os jobs, inclusive Verificações do aFIRMA. Só Publicar imagem pode ser pulado. Marque como rascunho para adiar a integração. Ao sair de rascunho, reexecute a CI ou informe o ID da execução aprovada em Actions > Integrar PR após a CI > Run workflow na main. Use esse caminho também para execuções anteriores à instalação.

Vincule cada issue em Development ou use Closes seguido do número da issue com # na descrição. Confira os vínculos antes da CI. Após o merge e o disparo da publicação, a integração consulta os vínculos de fechamento e encerra as issues locais ainda abertas. Repetir a execução de um PR integrado reprocessa os vínculos atuais, inclusive issues reabertas. Confira antes de repetir. Uma referência simples não basta. O squash usa o SHA conferido e respeita as regras da branch. Como o token do Actions não inicia a CI por push, o fluxo dispara CI e publicação para main. Se esse disparo falhar depois do merge, execute CI e publicação na main. Para interromper novos merges, desative Integrar PR após a CI em Actions.

Em 20/12/2026, actionlint 1.7.9 (sem ShellCheck nem Pyflakes) e leitura YAML passaram nos dois workflows no WSL. Python com API simulada cobriu sucesso, falha, pendência, fork, revisão alterada, rascunho, PR fechado, base diferente, autor sem escrita, guarda ausente, job ignorado e recusa do merge. Apenas o sucesso disparou publicação. Permissões reais, fechamento e publicação aguardam execução no GitHub.

Nas execuções 50616124436 e 50616174950 o squash funcionou, mas #337 e #346 continuaram abertas. Após conferir os vínculos e os commits em main, o agente fechou as duas pelo CLI. A correção com issues: write passou em actionlint e 14 cenários simulados no WSL, incluindo repetição após merge, recusa de fechamento, vínculo externo e issue já encerrada. A consulta GraphQL foi conferida na #372. A escrita pelo token do Actions ainda depende de validação após instalação.

## Primeiro administrador

20/12/2026 · [#293](https://github.com/matheusbragaalmeida/aFIRMA/issues/293) · [Verificação local](scripts/VerificarPrimeiroAdministrador.java). No WSL, com Java 25, Maven e Docker, execute na raiz em Bash. O comando cria um PostgreSQL 18 temporário com a estrutura GLOBAL aprovada. Ele remove o contêiner ao sair do subshell. Os serviços externos são simulados. Nenhum envio ou gravação ocorre no QA.

```bash
(
./mvnw -B -ntp compile || exit 1
set -eo pipefail
export ENSAIO_SENHA="$(openssl rand -hex 24)"
id=$(docker run -d --rm -e POSTGRES_PASSWORD="$ENSAIO_SENHA" -e POSTGRES_DB=ensaio_293 -p 127.0.0.1::5432 postgres:18)
trap 'docker stop "$id" >/dev/null' EXIT
export ENSAIO_PORTA=$(docker port "$id" 5432 | cut -d: -f2)
for i in {1..30}; do docker exec "$id" pg_isready -h 127.0.0.1 -U postgres -d ensaio_293 >/dev/null && break; sleep 1; done
sed '/^@@$/d' src/main/resources/db/estrutura-global.sql | docker exec -i "$id" psql -Xq -v ON_ERROR_STOP=1 -U postgres -d ensaio_293
cp293="target/classes:$(find ~/.m2/repository -name '*.jar' | paste -sd:)"
javac -proc:none -cp "$cp293" -d target/ensaio-293 scripts/VerificarPrimeiroAdministrador.java
java -cp "target/ensaio-293:$cp293" com.afirma.assina.VerificarPrimeiroAdministrador
)
```

A execução preservou o ID e os dados após uma falha simulada, repetiu só o serviço pendente e gerou as opções WebAuthn. Em ensaio separado com Edge, autenticador virtual e requisições simuladas, o cadastro, a sessão, o controlador GLOBAL, a saída e o novo login passaram. A base terminou com uma conta, uma credencial e nenhuma sessão. No HTML renderizado com Thymeleaf, Enter em Sair enviou o POST e voltou à entrada. A sessão expirada também redirecionou a 390 e 1280 px. Se ocorrer duplicação, interrompa a instalação e preserve a base. Confira a [retomada](PASSKEYS.md#retomada-e-recuperação). Faltam integração com serviços reais e homologação manual com Bitwarden.

Na instalação isolada da #293 em localhost:8082, o JAR conferiu com a compilação de cc3bc97. O Edge abriu Entrar, chegou ao guia e avançou até Configurar contas sem envio. A GLOBAL permaneceu vazia. Sem sessão, o Trator redirecionou à entrada e a API de sessão devolveu 401. A porta 8081 preservou os dados e a aba Engenharia com o ajuste de saída aplicado ao template. Use perfis de navegador separados, pois os cookies de localhost são compartilhados entre portas.
