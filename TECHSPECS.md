# Especificações técnicas da FIRMA

Comece pela [instalação local](README.md#instalação-local). Consulte o [PRD](PRD.md) para os requisitos e a [filosofia](FILOSOFIA.md) para as decisões de produto. Ao alterar uma tecnologia ou versão, atualize esta referência junto da configuração que a define.

## Catálogo BPMN

A grade usa a linha expansível do AssineAi. Visualizar solicita a publicação mais recente com `publicada=true` ou mostra o rascunho em leitura antes da primeira publicação. Editar abre o rascunho da mesma regra. [AssineAi.bpmn](src/main/resources/static/js/processos/AssineAi.bpmn) é a única fonte inicial. O modelo aprovado em c75158a3 ganhou o caminho de link manual. O banco mantém a chave de negócio `assinatura` e o Operaton usa a chave do processo `AssineAi`.

O Monaco Editor 0.52.2 vem do WebJar em `/js/monaco/vs/`. A consulta de código aceita identificadores de recursos cadastrados e exige Engenharia. O servidor resolve os arquivos por lista fechada, sem aceitar caminhos do cliente. O Maven copia quatro fontes Java para o recurso privado `fontes-bpmn/`. O visualizador identifica o código da instalação. A demonstração do assistente usa uma página fictícia em memória e os serviços de contagem e prévia de PDF. O ambiente de simulação com motor separado exige outra validação.

`GET /api/regras-negocio/{id}/catalogo` exige sessão e devolve a revisão, os recursos visíveis e suas confirmações. `AcessoEngenharia` restringe referências técnicas, autoria, sugestões e edição ao administrador local com Engenharia ativa. Os outros usuários veem as telas e o estado de seus vínculos. A API de rascunho omite os registros internos.

`CatalogoBpmn` associa uma chave estável a um contrato versionado. Preserve a chave ao renomear. Incremente a versão nas mudanças incompatíveis. O catálogo confere os marcadores dos arquivos empacotados, métodos Java e serviços da instalação ao iniciar. A verificação das tabelas usa o DDL distribuído e não consulta linhas de produção. O recomendador local ordena até cinco candidatos pela similaridade de cosseno entre termos do elemento e das referências disponíveis. Não envia conteúdo a provedores externos.

O PUT do rascunho aceita `vinculos` com etapa, recurso, versao e confirmar. O servidor verifica origem e revisão, bloqueia a linha, reconstitui as confirmações a partir do rascunho anterior e registra usuário e horário no atributo `firmaVinculos` do processo em `Rdn.RdnBpmn`. A versão publicada conserva essa lista. A publicação verifica novamente as chaves e as versões. Nenhuma mudança de esquema.

## Aba Engenharia do Trator

Desativada por padrão. Na instalação local, defina `APP_ENGENHARIA_ATIVA=true` antes de subir o Compose com a nova imagem. Somente o administrador da instalação com sessão válida no perfil local-test pode consultar `/afirma/engenharia`. Nas três abas atuais o mesmo controle decide se o link aparece. Para retirar o acesso, desative a variável e recrie o serviço Java na janela de manutenção.

A fase process-resources extrai apenas as linhas ENG do [inventário](MANUTENCAO.md#aba-engenharia) para um recurso interno. Recompile a cada alteração. Fonte vazia ou formato inválido indicam indisponibilidade. A grade não lê logs nem executa operações.

## Ambiente do contribuidor

Veja o [roteiro de instalação](CONTRIBUTING.md). As versões de referência orientam uma instalação nova. Só o requisito do Compose abaixo estabelece um piso numérico comprovado pelo README. Confira o terminal em que o agente executa os scripts.

| Uso | Versão ou capacidade | Verificação |
| --- | --- | --- |
| Windows | WSL 2 atualizado, Ubuntu 24.04 LTS como referência, Docker Desktop com integração Linux | `wsl -l -v` no Windows e `docker info` no Ubuntu |
| Serviços | Docker Engine para Linux, referência de cliente 29.10.2, Compose v2.24.4 ou superior com include (configuração conferida com 5.8.1) | `docker version`, `docker compose version` e configuração local válida |
| Build | JDK 25, Maven 3.10.0 pelo wrapper do projeto | `javac -version` e `./mvnw -v` |
| Editor de e-mail | Node.js 22 como na CI e npm do Node 22, referência 10 | `node -v` e `npm -v` |
| Automação | Python 3.12, Bash 5, Git 2.43, jq 1.7, curl 8, ripgrep 14 como referências do Ubuntu 24.04 | Versões e execução dos scripts no mesmo ambiente |
| GitHub | gh com Projects v2 e --slurp, validado na versão 2.108.0 | `gh project field-list --help`, `gh api --help` com --slurp e preflight da skill |

## Como as ferramentas trabalham juntas

A unidade de implantação é uma instalação por pessoa ou empresa. Negócios independentes usam instalações separadas. A autorização dentro da instalação considera a identidade, as permissões e o recurso solicitado. Referências legadas a empresa não estabelecem um requisito de multitenancy. A FIRMA oferece uma interface comum para os processos e funciona como gateway dos projetos de ERP e CRM. Cada projeto integrado deve rodar em Docker, ter um link de acesso direto na FIRMA e se comunicar por API ou webhook. Antes de construir um componente, avalie a maturidade, a licença, a manutenção e a integração de projetos open source existentes.

O [Trator](TRATOR.md) reúne consultas e ações sobre registros relacionados. A montagem usa `FirmaTrator` e `FirmaTabela`. Os módulos fornecem dados, comandos e permissões. A interface segue [DESIGN.md](DESIGN.md) e [Atomic Design](ATOMIC_DESIGN.md).

O [wizard de assinatura](src/main/resources/static/js/preparar-assinaturas.js) usa `POST /api/preparacao-assineai/convites` na preparação AssineAi. O caminho legado usa `POST /api/envelopes/lote`. Confira o fluxo ativo antes de alterar uma rota.

## Stack de desenvolvimento

| Camada | Tecnologia da FIRMA | Fonte |
| --- | --- | --- |
| Runtime e build | Java 25, Eclipse Temurin no Docker e na CI, Maven 3.10.0 via Maven Wrapper 3.3.4. O build gera `target/afirma.jar`. | [POM](pom.xml), [wrapper](.mvn/wrapper/maven-wrapper.properties), [Dockerfile](Dockerfile.dev) |
| Núcleo web | Spring Boot 4.1.3, Spring MVC, Tomcat 11.0.29, Thymeleaf e Spring Security. Jackson 3.1.9 e BOM Jackson 2.21.9 conforme o POM. | [POM](pom.xml) |
| Interface principal | HTML renderizado com Thymeleaf, CSS e JavaScript nativo. O Trator usa `FirmaTrator` e `FirmaTabela`. O visualizador BPMN interno usa bpmn-js 18.33.1 versionado no repositório. | [templates](src/main/resources/templates), [estáticos](src/main/resources/static), [Trator](TRATOR.md) |
| Editor de e-mail interno | Node.js 22 na CI, npm com lockfile, React 19.2.7, Maily Core 0.3.7, Maily Render 0.2.3, esbuild 0.28.2 e PostCSS 8.5.33. O build atualiza os assets versionados em `static/js/vendor`. | [manifesto](frontend/email/package.json), [lockfile](frontend/email/package-lock.json) |
| Dados | Imagens `postgres:18` e `redis:8` no Compose de desenvolvimento. Spring JDBC e Spring Data JPA estão no POM. A lista de scripts e a ordem vêm de `spring.sql.init.schema-locations`. O separador é `@@`. Hibernate usa `ddl-auto: none`. Consulte a [compatibilidade de esquema](DATABASE.md#inicialização-sem-migrações). | [Compose dev](compose.dev.yaml), [Spring](src/main/resources/application.yaml), [SQL](src/main/resources/db) |
| Arquivos e assinatura | MinIO `RELEASE.2025-09-07T16-13-09Z` compilado no Docker com Go 1.25, SDK MinIO 9.0.3, PDFBox 3.0.8, OpenPDF 3.0.5 e Bouncy Castle 1.86. | [Dockerfile](Dockerfile.dev), [POM](pom.xml) |
| Identidade | WebAuthn via Spring Security, com Bitwarden como autenticador do piloto. O navegador usa sessão por passkey. | [PASSKEYS.md](PASSKEYS.md), [POM](pom.xml) |
| IA no backend | Spring AI 2.1.0-RC1 com cliente compatível com OpenAI. Endpoint e modelo são configuráveis em `application.yaml`. | [POM](pom.xml), [Spring](src/main/resources/application.yaml) |

Frameworks e bibliotecas sem versão própria no POM seguem o gerenciamento de dependências do Spring Boot ou do BOM correspondente. Para uma dependência transitiva específica, consulte `./mvnw dependency:tree` ou o lockfile npm do módulo.

## Arquitetura planejada da instalação e dos serviços

Decisões do [épico #411](https://github.com/matheusbragaalmeida/aFIRMA/issues/411). A #412 trata do guia. Os contratos abaixo orientam entregas futuras e não indicam suporte já disponível.

### Cadastro de novas integrações

O campo `catalogo` da situação da instalação vem de `ServicoInstalacao.CATALOGO`. Cada entrada define identificador, nome e uso da senha padrão. A tabela de Serviços, a lista em Senha e a validação do servidor usam esse catálogo. Ao adicionar um serviço, configure também os destinos e as rotas em `DestinosInstalacao`, implemente o cadastro e a retomada e valide o acesso real. Serviços com QR ou token têm fluxo próprio.

No n8n Docker 3.6.8, testar a conexão consulta apenas a prontidão. Ao confirmar as contas, o servidor consulta `/rest/settings` e usa `/rest/owner/setup` somente quando a configuração inicial está pendente. Caso contrário, usa `/rest/login`. A resposta precisa confirmar o e-mail e o papel de proprietário. O guia descarta o cookie e não grava a senha no resultado. Em caso de recusa, corrija a credencial ou adie a integração. Repita os testes de criação e login ao mudar a versão do n8n, pois essas rotas são internas.

### Destinos no guia da #413

O guia testa cada escolha em `POST /api/instalacao/destino`. O gateway exige acesso local e a aplicação confere a origem do navegador. O teste usa uma rota fixa por serviço, sem cookies, credenciais, proxy ou redirecionamento. Para destinos externos, informe apenas um domínio HTTPS e confirme o destino. O cliente verifica os endereços resolvidos na conexão. Uma resposta de autenticação indica que o servidor respondeu. A conta continua sem confirmação.

Para autorizar um serviço local, defina por exemplo `APP_INSTALACAO_LOCAL_MAILPIT=http://mailpit:8025` no ambiente do Java. O endereço do navegador é opcional e separado, por exemplo `APP_INSTALACAO_LOCAL_MAILPIT_PUBLICO=http://localhost:8025/`. Recrie o Java ao mudar essas variáveis. O navegador não escolhe um IP interno. Docker usa serviços já iniciados no Compose. O guia não inicia contêineres.

A tabela usa o template compartilhado `#configurar-servico` e as ações `configurar` e `vincular` de `FirmaTabela.botaoAcao`. As capacidades de cada integração determinam quando as ações estão disponíveis. O rascunho fica na memória da página. Após o cadastro inicial, a troca de origem do n8n usa `POST /api/instalacao/destino?salvar=n8n` e revalida o destino antes de salvar. A origem local existente precisa estar autorizada em `APP_INSTALACAO_LOCAL_N8N`. Um endereço externo exige HTTPS e confirmação. O teste verifica prontidão sem enviar credenciais. Configurar serviços revalida os destinos selecionados e grava as escolhas por serviço em `GlobalServicosInstalacao`. O servidor exige todas as origens. O passo 3 provisiona os serviços. POST `/api/instalacao?canais` confirma os aparelhos sem receber as senhas das contas Docker. O Maily pode receber o conteúdo das prévias no destino confirmado. Para usar chaves de DocuSeal, SMS ou da ponte WhatsApp, a origem precisa coincidir com o endereço já configurado para a credencial. A seleção do Mailpit se refere à interface web e não altera o transporte SMTP. A configuração individual de credenciais faz parte da #414.

### Inicialização e diagnóstico

A [entrada de diagnóstico](CONTRIBUTING.md#antes-de-instalar) consulta o computador que executa o comando. O HTML temporário incorpora os estilos e as fontes do projeto. A página não exige servidor. A exportação usa campos predefinidos e não inclui a saída bruta dos comandos. O teste de rede indica interface ativa. O teste do guia consulta apenas localhost em 8081, sem seguir redirecionamentos. Porta ocupada pede conferência, pois pode pertencer à própria instalação.

O [cálculo por serviço](scripts/diagnostico.js) é uma estimativa de planejamento, sem medição de carga. O mínimo local soma 2 GiB de RAM e 6 GiB de disco para aplicação, PostgreSQL, Redis e MinIO. O completo soma 8 GiB de RAM e 19 GiB de disco incluindo as integrações e bancos auxiliares. Compare com memória livre e espaço no disco do sistema no Windows ou do clone no Linux. A área de dados do Docker pode ficar em outra unidade. Refaça a leitura antes de decidir. Selecionar e aplicar o plano cabe à #417 e recuperar uma instalação à #418.


O mecanismo de instalação deve funcionar antes de o Java ou o banco iniciar. Resolver as conexões de PostgreSQL, Redis e MinIO no plano inicial e verificar permissões e compatibilidade antes de aplicar o esquema. A etapa Senha exibe os destinos, mas não pode depender da própria aplicação para iniciar o banco que ela usa. Distinguir o endereço de acesso do navegador do destino alcançável pelo contêiner.

- Inventariar SO, processador, memória, armazenamento e crescimento esperado, virtualização, WSL quando aplicável, Docker, versões, permissões, portas, conectividade, instalações, bancos, volumes e configurações. Classificar os resultados pelo plano escolhido. Estimar custos de recursos por serviço sem contar dependências compartilhadas duas vezes.
- Exibir a lista de alterações antes de corrigir. Aceitar reutilização, instalação separada ou conexão externa. Não assumir controle de uma instância descoberta. Validar integridade e compatibilidade antes de importar ou atualizar. Criar backup verificável e preparar reversão antes de mudanças críticas. Confirmar operações destrutivas separadamente.
- Compartilhar plano, validações e histórico entre instalador gráfico, assistente aberto por executável local, terminal interativo ou sem tela e integração para IA. Registrar operações por identificador, resultado e ponto de retomada. Depois de falha ou reinício, conferir o estado observado antes de repetir uma ação.

### Conectores e agente de gerenciamento

Cada conector declara capacidades, dependências, credenciais necessárias e verificações de prontidão e autenticação. Separar criar no Docker, conectar a serviço local existente, conectar remotamente e adiar. Exibir apenas ações suportadas. Um serviço HTTP disponível não comprova login, entrega de mensagens ou acesso ao banco. Testar no contexto do processo que usa o destino e aplicar a configuração às chamadas reais.

Para externos, validar protocolo, certificado, endereço resolvido e porta. Bloquear redirecionamentos indevidos, credenciais na URL e acesso à rede interna por configuração pública. Usar destinos privados apenas com autorização e escopo explícitos. Proteger credenciais em repouso e em trânsito. Não enviar senha padrão para sistemas externos. Ocultar segredos em telas, logs, relatórios e exportações.

O agente local executa operações predefinidas, autentica a origem e solicita privilégio apenas quando necessário. Oferece início automático configurável, progresso em tempo real e reparo com a aplicação indisponível. Não oferecer terminal arbitrário, acesso administrativo do Java ao computador ou montagem do socket Docker no servidor web. A aba Serviços usa o mesmo mecanismo. Diferenciar acesso por conector, API nativa e agente remoto.

O agente remoto inicia a conexão autenticada por certificados individuais e mTLS, inclusive em VPN. Parear com código temporário de uso único e aprovação por passkey. Renovar certificados, revogar acesso, encerrar sessões revogadas e conferir a autorização de cada tarefa após reconexão. Recusar tarefas expiradas, repetidas ou destinadas a outro servidor. Uma transferência requer backup, validação do destino e plano de retorno.

### Segurança da API

No guia, a sessão HTTP inicial tem 30 minutos desde a abertura. A primeira passkey encerra essa modalidade. Depois, validar a sessão de passkey e o administrador da instalação em cada pedido. A confirmação do destino de uma integração não concede acesso ao guia.

O servidor confere a origem nos POSTs. Cada operação de escrita exige um novo identificador X-Guia de 32 bytes aleatórios em hexadecimal. O Redis reserva o identificador por uma hora. Consultar progresso reutiliza esse identificador sem repetir a escrita. Os contadores por instalação expiram 60 segundos após a primeira tentativa de cada grupo. São 10 para contas, 3 para operações críticas, 10 para cadastro de passkey, 30 para testes de conexão e 240 para consultas, incluindo as do monitor. O excesso recebe HTTP 429 e Retry-After. O log registra horário, grupo, operação, perfil e status HTTP. Não registrar corpo, parâmetros, cabeçalhos, usuários ou endereços na auditoria.


Aplicar desde P0 negação por padrão, autorização por recurso e operação, limites de requisição, expiração, revogação e auditoria sem segredos. Exigir confirmação adicional em ações críticas. A segmentação pode ocorrer na mesma aplicação Java. A API de administração não fica exposta diretamente à internet.

| Finalidade | Autenticação e limite |
| --- | --- |
| Aplicação | Passkey e sessão protegida, com validação de origem para alterações |
| Integrações | OAuth 2.0 e credenciais por cliente, com escopos e desativação independente |
| Infraestrutura | mTLS por agente e autorização específica por servidor e operação |
| Agentes de IA | Tokens temporários restritos a ferramentas autorizadas, sem privilégios do agente de infraestrutura |
| Webhooks | Assinatura, prazo de validade e rejeição de repetição |
| Instalação | Acesso inicial temporário e local, seguido de autenticação administrativa |

Na aba API, oferecer OpenAPI versionada, clientes, chaves, tokens, integrações, webhooks, limites, permissões por endpoint, histórico sanitizado e testador sujeito às mesmas políticas. Na aba Segurança, reunir sessões, dispositivos, passkeys, certificados, tentativas, alertas, revogações, auditoria e regras de bloqueio. Reutilizar filtros e seletor de colunas do Trator. Restringir os campos exportáveis.

## Ambiente local e integrações

Para desenvolvimento no host, use JDK 25, Node.js 22 com npm e Python 3. O fluxo de engenharia também usa GitHub CLI, jq e curl. Para subir os serviços, siga os [pré-requisitos do README](README.md#instalação-local) e execute a partir da raiz.

```bash
docker compose -f compose.local.yaml up -d --build
```

O Compose local combina [desenvolvimento](compose.dev.yaml) e [gateway](compose.gateway.yaml). O QA do produto usa o ambiente existente em `http://localhost:8081`, com seus registros e volumes. Use `compose.dev.yaml` em outro ambiente apenas quando o isolamento for indispensável. O perfil Spring dos dois ambientes é `local-test`. Nginx faz o proxy local. Para o login por passkey, abra a origem configurada em `APP_PASSKEY_ORIGEM`, por padrão `http://localhost:8081`. Use `localhost` também ao acessar links que dependem dessa origem. A porta padrão do Mailpit é 8025, com SMTP interno na 1025.

### n8n local

Para uso interno ou pessoal, confira a [licença do n8n](https://github.com/n8n-io/n8n/blob/master/LICENSE.md). O complemento baixa a imagem oficial diretamente do fornecedor. O projeto não inclui o binário. O arquivo `compose.local.yaml` inclui o n8n.

Em uma instalação local nova, na raiz, combine os serviços nesta ordem. Em ambiente existente, confirme o projeto e as opções em uso antes de recriar o Java.

```bash
docker compose -f compose.dev.yaml -f compose.gateway.yaml -f compose.n8n.yaml config --quiet
docker compose -f compose.dev.yaml -f compose.gateway.yaml -f compose.n8n.yaml up -d --build
```

Em Serviços, mantenha o n8n em Docker e confirme em Configurar contas. Entre no [editor local](http://localhost:5678) com o e-mail e a senha usados no guia. A porta externa pode ser ajustada em `AFIRMA_N8N_PORTA`. Confira [a prontidão](http://localhost:5678/healthz/readiness) na mesma porta. O volume `n8n_data` guarda fluxos e a chave das credenciais. Proteja a cópia integral desse volume. Não execute `down -v` para desligar o serviço.

O complemento liga o Java à rede privada `n8n_interna` e ativa `APP_N8N_LOCAL`. O n8n usa `n8n_saida` para acessar provedores externos. O Java mantém uma única rota padrão para que o gateway reconheça o acesso local. Para um fluxo publicado, use internamente `http://n8n:5678/webhook/atendimento`, substituindo o último segmento pelo caminho configurado. Cada segmento aceita letras ASCII, números, hífen e sublinhado. O endereço do navegador, rotas de teste e parâmetros de consulta não são aceitos nesse modo. Destinos externos continuam exigindo HTTPS público. O serviço não é pré-requisito para iniciar o Java.

Para desativar, pause os bots dependentes, pare o n8n e reaplique a configuração original sem o complemento. Preserve o mesmo nome de projeto para recuperar os fluxos ao reativar.

```bash
docker compose -f compose.dev.yaml -f compose.gateway.yaml -f compose.n8n.yaml stop n8n
docker compose -f compose.local.yaml up -d
```

## Serviços locais

| Serviço | Versão ou fonte usada no ambiente completo | Acesso local padrão |
| --- | --- | --- |
| aFIRMA | [Nginx](docker/dev-nginx.conf) e aplicação Java | [Abrir](http://localhost:8081/) |
| DocuSeal | Imagem `docuseal/docuseal:3.4.0`, configurável no gateway | [3000](http://localhost:3000/) |
| Chatwoot | Imagem `chatwoot/chatwoot:v4.10.0`, configurável no gateway, com `pgvector/pgvector:pg16` | [3100](http://localhost:3100/) |
| WhatsApp | Ponte própria em Node.js 22 no Docker, Baileys 6.7.24, Pino 9.14.0 e QRCode 1.5.4 no lockfile. O pareamento ocorre no guia de instalação. | Interna no gateway |
| SMS Gateway | Imagem capcom6 fixada por digest no gateway, com `mariadb:11.4`. O [overlay Android](compose.sms-android.yaml) oferece HTTPS na porta 18443 por padrão. | [3001](http://localhost:3001/health) |
| Mathesar | Imagem `mathesar/mathesar:0.12.0`. O catálogo se conecta à GLOBAL com o papel de integração definido no projeto. | [8000](http://localhost:8000/) |
| Mailpit | Imagem `axllent/mailpit:v1.31.1` | [8025](http://localhost:8025/) |
| Modelador BPMN | Exemplo bpmn-js fixado no commit `99b83fceb25b37dd54ba555fbb0da425a8743732`, compilado com Node.js 22. | [3201](http://localhost:3201/) |
| Maily externo | Aplicação fixada no commit `12436cef3af005a818ffe576003599910de5808b`, Node.js 22, pnpm 9.15.4 e React Router Serve 7.6.0. | [3202](http://localhost:3202/playground) |

Confira as imagens e os processos de compilação em [gateway](compose.gateway.yaml), [Mathesar](compose.mathesar.yaml), [Baileys](chat-baileys/package-lock.json), [BPMN](docker/bpmn/Dockerfile) e [Maily](docker/maily/Dockerfile). Algumas imagens usam tags móveis, como `nginx:alpine` e as tags `latest` dos serviços auxiliares em [compose.yaml](compose.yaml). Para reproduzir uma imagem exata, registre o digest usado na execução.

Use [.env.example](.env.example) e os YAML de configuração para descobrir nomes de variáveis. Mantenha senhas, tokens, chaves e certificados reais fora do Git. Em QA, use registros e destinatários fictícios e Mailpit. Reserve bancos descartáveis para testes automatizados que exigem banco vazio ou limpam dados.

Para o conector de modelos do DocuSeal, configure `APP_DOCUSEAL_API_KEY`. Para a caixa de entrada do Chatwoot, consulte as variáveis `APP_CHATWOOT_*` em [.env.example](.env.example). O Mathesar usa a conexão **FIRMA** para acessar os campos permitidos da GLOBAL. O Maily local abre o editor de demonstração. O Mailpit recebe os e-mails locais.

### SMS e WhatsApp

**SMS no Android.** Instale o [APK do SMS Gateway](https://github.com/capcom6/android-sms-gateway/releases/latest/download/app-release.apk) e conecte o aparelho ao mesmo Wi-Fi. Em **SETTINGS → Cloud Server**, informe o **API URL** e o **Private Token** exibidos no guia. Em **HOME**, ative **Cloud server**, toque em **START SERVICE** e confirme **Sign Up** se aparecer. Copie o **Username** e o **Password** da seção **Cloud Server** para o guia. Clique em **Testar conexão** para verificar o vínculo sem enviar SMS.

Para expor o gateway privado no Wi-Fi, acrescente [compose.sms-android.yaml](compose.sms-android.yaml) ao Compose. Use um certificado aceito pelo aparelho e emitido para o IP local. Guarde `servidor.crt` e `servidor.key` fora do repositório. Configure `AFIRMA_SMS_HOST`, `AFIRMA_SMS_TLS_DIR`, `APP_INSTALACAO_SMS_ANDROID`, `SMS_TOKEN_LOCAL` e `APP_CHAVE_COFRE_CERTIFICADOS` no arquivo de ambiente local usado pelo Compose. A porta HTTPS padrão é 18443. O proxy aceita apenas a API móvel e a rota de saúde.

**WhatsApp.** No guia, clique em **Gerar QR code**. No celular, abra **Aparelhos conectados → Conectar um aparelho** e leia o código. A ponte Baileys mantém os arquivos da sessão no volume próprio. A GLOBAL guarda o estado e a referência à sessão. Para convites e códigos de assinatura pelo WhatsApp, informe o UUID da sessão pareada em `APP_ASSINATURAS_WHATSAPP_SESSAO`.

Para abrir convites em outro aparelho, use um endereço de homologação acessível ao aparelho e confira as origens configuradas.

### Operação local

```bash
docker compose -f compose.local.yaml ps -a
docker compose -f compose.local.yaml logs --tail=100
docker compose -f compose.local.yaml down
```

O comando `down` interrompe os serviços e preserva os volumes. Mantenha o ambiente compartilhado de 8081 disponível.

**Excluir todos os dados da instalação local apaga os volumes do projeto Docker.** O servidor exige a frase de confirmação própria da instalação. O reinício isolado do Chatwoot usa outra confirmação e outra rota. A função é exclusiva de instalação local dedicada. Para disponibilizá-la, inclua [compose.reinicio-instalacao.yaml](compose.reinicio-instalacao.yaml) e defina `AFIRMA_INSTALACAO_CANAL` como diretório local privado. No host, [reiniciar-instalacao-local.py](scripts/reiniciar-instalacao-local.py) recebe o projeto dedicado em `--projeto`, os mesmos arquivos Compose em `-f`, arquivos de ambiente em `--env-file` e `--canal "$AFIRMA_INSTALACAO_CANAL/controle.sock"`. O Java acessa apenas esse canal. Veja [efeitos e confirmação](PRD.md#instalação-inicial).

### Recuperação dos serviços durante a instalação local

A conexão PostgreSQL usa `AFIRMA_POSTGRES_BANCO` no Java, no Mathesar e no integrador. Defina o mesmo nome de banco da URL JDBC nos três serviços quando trocar a base padrão `afirma_dev`. Reaplique o integrador e recrie os dois servidores. O caminho `/firma/` do Mathesar exige login e resolve o identificador da conexão pelo nome da base. A porta PostgreSQL permanece interna.

Para testes em projeto dedicado, habilite o controle de serviços apenas durante a recuperação. Use um diretório privado no Linux com modo 700 em `AFIRMA_CANAL_SERVICOS` e acrescente `-f compose.limpeza-servicos.yaml` à composição Java. Execute no host, com o mesmo projeto Docker e a mesma sequência de arquivos e variáveis usados para iniciar o ambiente, inclusive os complementos e as portas. Exemplo para uma instalação local de teste já configurada com esses arquivos e diretório privado.

```bash
python3 scripts/limpar-servico-local.py -p afirma-instalacao-8086 \
  -f compose.dev.yaml -f compose.gateway.yaml -f compose.n8n.yaml \
  -f compose.limpeza-servicos.yaml --recuperar-mathesar USUARIO_ADMINISTRADOR
```

O parâmetro opcional autoriza uma troca de senha por até uma hora para um administrador ativo. Para renovar, encerre o processo, inicie novamente com a conta desejada e recarregue o guia. A senha é enviada pelo canal Unix e pela entrada do processo Django. Ao encerrar o controle, o guia deixa de oferecer as ações após recarregar. A limpeza individual remove os volumes locais associados ao projeto e ao serviço escolhido. No Mailpit a recriação descarta mensagens em memória. O controle de limpeza completa usa outro canal e outra confirmação.

### Acompanhamento do guia

[ProgressoInstalacao](src/main/java/com/afirma/assina/ProgressoInstalacao.java) publica no Redis um diário por pedido por uma hora após o último evento. A aba guarda em `sessionStorage` apenas o contexto de acompanhamento com uma chave aleatória de 32 bytes. A consulta local autorizada usa POST em `/api/instalacao/estado?progresso` com o cabeçalho `X-Guia`. Cada evento traz `operacao`, `sequencia`, `horario` em milissegundos Unix, `servico`, `etapa`, `resultado` e `mensagem`. Use mensagens fixas. Preserve a chave fora das URLs, dos eventos e dos logs.

O navegador consulta o diário a cada segundo por até 180 segundos. A prontidão após limpeza usa `estado?prontidao=SERVICO` com endereços Docker fixos a cada três segundos por até 120 segundos. Para o n8n, confira a prontidão e o indicador de cadastro inicial. Consultar o diário após reiniciar o Java recupera as etapas disponíveis. Se a execução foi interrompida, confira a tabela antes de qualquer nova ação.

Reinicie os controladores locais com a versão atual dos scripts ao atualizar o guia. Na recriação completa, o controlador no host guarda os eventos da última operação em memória. A aba consulta `reiniciar?acao=estado` com a mesma chave por até 300 segundos e recupera os eventos quando a API volta. Durante a queda da API, o painel indica perda de comunicação. A retomada depende de manter o controlador em execução.

Para ensaiar exclusões, use uma origem fictícia como `https://guia.invalid` com respostas simuladas e bloqueio de toda saída por padrão. Confira a origem antes de confirmar. Nunca aponte o formulário de ensaio para uma instalação com dados. Uma falha na interceptação pode excluir volumes reais.

## Dados da instalação

A [estrutura da GLOBAL](src/main/resources/db/estrutura-global.sql) guarda a identidade e o progresso do primeiro administrador. `GlobalServicosInstalacao` registra o estado de cada serviço, seu identificador e eventual bloqueio. O Mathesar usa `GlobalUsuarioLogin`. O SMS Gateway usa `GlobalUsuarioSms` e `GlobalSenhaSms`, com senha cifrada. Os campos de certificado e as permissões estão em [DATABASE.md](DATABASE.md).

`GlobalIdentificadorWebAuthn` identifica o titular. `GlobalPasskeysUsuario` começa vazia e recebe chaves públicas e metadados para verificar e revogar cada credencial pelo identificador. A chave privada permanece no autenticador. Visões SQL adaptam a GLOBAL aos repositórios WebAuthn. Desafios, convites, sessões e eventos ficam no mesmo registro.

A substituição do esquema anterior começou pela instalação. No reinício previsto para a instalação selecionada, os serviços integrados mantêm seus esquemas nativos e começam sem os dados anteriores. Módulos dependentes do esquema retirado e suas rotinas em segundo plano só podem voltar após adaptação. A instalação atual não migra registros legados automaticamente. Confira [MANUTENCAO.md](MANUTENCAO.md) antes de intervir.

## Tecnologias em avaliação

- **Regras de negócio.** O visualizador usa [bpmn-js](https://github.com/bpmn-io/bpmn-js). Avaliar o editor e, para execução futura, o [Flowable](https://github.com/flowable/flowable-engine), considerando integração e licenças. O acompanhamento tem como referência funcional o [GeneXus GXflow](https://training.genexus.com/en/learning/pdf/first-steps-to-automate-processes-with-genexus#page=41).
- **Música.** Avaliar o [processador DDEX do Audius](https://docs.audius.co/distributors/self-serve/overview/) para ingestão e publicação e o [stardust-distro](https://github.com/daddykev/stardust-distro) para geração e entrega de pacotes DDEX. A escolha do canal continua aberta.

## Onde trabalhar e como validar

| Tarefa | Entrada no código |
| --- | --- |
| Rotas, instalação, autenticação, assinaturas e integrações Java | [src/main/java/com/afirma/assina](src/main/java/com/afirma/assina) |
| Páginas, JavaScript, CSS e guia visual | [src/main/resources](src/main/resources) |
| Editor de e-mail e ponte WhatsApp | [frontend/email](frontend/email) e [chat-baileys](chat-baileys) |
| Banco e operação | [Estruturas SQL](src/main/resources/db), [scripts](scripts) e [inventário de manutenção](MANUTENCAO.md) |

Antes de gerar arquivos ou executar testes, siga os [avisos do projeto](AGENTS.md#antes-de-criar-ou-executar). Comandos por área, a partir da raiz do repositório.

```bash
./mvnw -B -ntp compile
docker compose -f compose.dev.yaml config --quiet
docker compose -f compose.local.yaml config --quiet
(cd frontend/email && npm ci && npm run build)
```

A [CI](.github/workflows/ci-cd.yml) compila Java, confere JavaScript e Compose, registros de manutenção, telas e tabelas. Usa Trivy para segredos e dependências e CodeQL para análise de código. A publicação no GHCR usa a [imagem de produção](docker/Dockerfile.producao) com Temurin 25 JRE, perfil `prod`, SBOM e tag pelo SHA do commit. Consulte a [cobertura disponível](MANUTENCAO.md) antes de afirmar que um fluxo foi validado.

### Cadastro de agentes (#385)

Uma instalação mantém sua lista em Agente. O formulário envia JSON para a própria rota. Versão divergente retorna 409. O estado ATIVO indica configuração validada, sem disparar conversas. Somente o teste de prontidão acessa o n8n, sem transmitir instruções ou conversas. O esquema atual não inicializa chat_bot_definicao. A integração com a execução dos bots continua pendente.

### Recuperação de convites do AssineAi

A escolha de e-mail grava uma pendência na transação da assinatura. A fila protege o token com a chave de evidências da instalação e vincula o conteúdo ao signatário e endereço. Preserve as chaves antigas até concluir a fila. O consumidor só inicia com um canal registrado. A cada cinco segundos, processa até vinte itens. A reserva vence em dois minutos. Se o envio ainda não começou, outro consumidor pode assumir a reserva.

Uma recusa temporária comprovada admite até três tentativas, com esperas de dois e três minutos. Perder a resposta depois de iniciar o envio deixa a entrega INCERTA. Verifique o provedor antes de compartilhar o link manualmente. O SMTP não garante deduplicação. ACEITA registra aceite do servidor. CONFIRMADA exige evidência separada de entrega. O sistema descarta o token cifrado ao encerrar o processamento.

### Repetição da preparação do AssineAi

O assistente mantém o identificador, as chaves e os arquivos da tentativa na aba enquanto aguarda confirmação. Erros 400, 413, 415 e 422 descartam o pedido rejeitado para permitir correção. Falhas de comunicação e respostas incertas mantêm o original. Se o conteúdo mudar, consulte o Trator antes de iniciar outra assinatura. Recarregar a página perde a tentativa local.

A chave primária de AssineAi arbitra criações concorrentes. O evento ASSINATURA_CRIADA guarda resumoPedidoV1 em HistoricoDados. A comparação inclui o pedido, os PDFs originais na ordem informada e os resumos das chaves. O criador precisa coincidir. Alterações geram conflito sem gravar novos objetos ou envios. Não há migração. Em registros anteriores, a comparação usa apenas dados preservados de pessoas, documentos, canais e campos. Sem evento de criação ou com dados insuficientes, consulte o Trator.

Nos serviços anteriores de assinatura direta e envelopes, a ordem dos mapas é estável para novas gravações. Durante a janela original de 24 horas, pedidos anteriores ainda podem usar a ordem de iteração de Map.of do JDK da aplicação. A compatibilidade não altera dados persistidos nem estende o prazo.

## Execução pelo Operaton na #466

O [guia de instalação](CONTRIBUTING.md#operaton-no-guia-de-instalação) descreve as origens e a recuperação. O [contrato REST](https://docs.operaton.org/docs/get-started/quick-start/deploy/) usa uma definição identificada por ID, sem seleção implícita da última versão. O campo `definitionId` da resposta de início corresponde a `processDefinitionId` no histórico.

O servidor deriva uma chave do usuário autenticado e do UUID do pedido. Uma transação independente grava a instância e a intenção antes da chamada. A chave única local também segue como `businessKey`. O cliente envia o corpo uma vez, sem redirecionamentos. Um comando pendente ou incerto exige consulta ao histórico por chave. A confirmação exige uma única ocorrência, a mesma definição e um identificador externo. A transação do envelope grava o vínculo de negócio e lê a publicação fixada na instância. A sondagem periódica consulta somente definições e o alerta técnico não inclui segredos.

O [quadro de banco](DATABASE.md) registra as declarações autorizadas. O usuário de provisionamento do PostgreSQL de desenvolvimento tem privilégios administrativos. As contas distintas não substituem uma revisão de privilégios antes de uso em produção.

### Publicação e tarefas da #467

A publicação de + Assinatura trava a revisão, valida vínculos e compara o contrato dos subprocessos, caminhos e associações de dados. O desenho e os vínculos ficam na versão. ModeloOperaton gera a definição a partir da estrutura revisada, aplica nomes e usa expressões controladas pelo servidor. Mudanças estruturais podem ser salvas para revisão. Para executá-las, revise também o contrato e o código das atividades. O UUID da regra e a revisão determinam o identificador da publicação. O início exige correspondência única com o `versionTag` ativo.

A preparação passa por Signatarios, Documentos, Campos e Finalizar. A conta e o pedido determinam a instância. O servidor rejeita saltos e aceita repetição do passo já confirmado. A gravação valida o pedido completo e registra GRAVADO na mesma transação dos documentos. Um comando pendente bloqueia outra gravação naquela instância. O expedidor reserva cada comando por atualização condicional e confere no histórico respostas incertas.

Coletar cria uma tarefa por UUID de signatário, com o canal na mesma ordem. O link manual está disponível na criação. O e-mail aguarda aceite da fila ou abertura pelo link individual. O servidor mantém autenticação, PDFs, envio e política de repetição nos serviços do AssineAi. As tarefas do motor refletem esses resultados. O código de acesso e os documentos não seguem para o Operaton. A assinatura registrada avança Ler e AssinarTela para a mesma pessoa. A última encerra a coleta. Recusa, cancelamento e prazo encerram a instância. O descarte só vale antes da gravação.

## Central de eventos da regra

A origem escolhe um UUID estável por fato. Outra ação intencional recebe nova ocorrência. A hora da origem é independente da sequência atribuída na inserção, que admite saltos e não garante a ordem dos commits concorrentes. Em AssineAi use o mesmo UUID do histórico de domínio e consulte o autor pelo vínculo quando o fato só identifica o histórico. As duas representações contam uma vez.

A integração chama `ServicoEventos.registrar` antes de liberar o efeito obrigatório. O contexto recebe somente identificadores técnicos e códigos controlados. O adaptador declara os campos de negócio permitidos e os modos por campo. Credenciais não pertencem ao contrato. Não envie conteúdo livre com segredos. Campos omitidos ficam desativados. A máscara oculta todo o conteúdo. O resumo SHA-256 serve para conferência de integridade de dados permitidos. Para mudar a regra, defina a política no produtor da versão publicada. O histórico da assinatura envia apenas o estado, sem detalhes livres, IP ou dispositivo.

Uma lacuna retorna `LACUNA` e gera aviso operacional. O produtor deve propagar essa indicação. A retenção exige commit da fila antes de efeitos externos. Sem banco, a fila também falha. A política obrigatória lança exceção e exige rollback. Cada reentrega reserva uma linha por transação com `FOR UPDATE SKIP LOCKED`. A cada cinco segundos, o processo trata até cem itens. A confirmação e a retirada são atômicas. Uma falha adia a próxima tentativa por trinta segundos. Na décima falha o item permanece para inspeção. Consulte estado, código e identificador em `RdnEventosPendentes` sem expor o conteúdo.
