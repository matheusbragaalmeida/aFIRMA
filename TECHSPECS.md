# Especificações técnicas da aFIRMA

Referência para agentes que vão trabalhar no repositório. Leia primeiro [AGENTS.md](AGENTS.md) e [PRD.md](PRD.md). Consulte [DESIGN.md](DESIGN.md) e [TRATOR.md](TRATOR.md) para interface e [DATABASE.md](DATABASE.md) para esquema. Ao alterar uma tecnologia ou versão, atualize esta referência junto da configuração que a define.

## Stack de desenvolvimento

| Camada | Tecnologia da FIRMA | Fonte |
| --- | --- | --- |
| Runtime e build | Java 25, Eclipse Temurin no Docker e na CI, Maven 3.10.0 via Maven Wrapper 3.3.4. O build gera `target/afirma.jar`. | [POM](pom.xml), [wrapper](.mvn/wrapper/maven-wrapper.properties), [Dockerfile](Dockerfile.dev) |
| Núcleo web | Spring Boot 4.1.3, Spring MVC, Tomcat 11.0.29, Thymeleaf e Spring Security. Jackson 3.1.9 e BOM Jackson 2.21.9 conforme o POM. | [POM](pom.xml) |
| Interface principal | HTML renderizado com Thymeleaf, CSS e JavaScript nativo. O Trator usa `FirmaTrator` e `FirmaTabela`. O visualizador BPMN interno usa bpmn-js 18.33.1 versionado no repositório. | [templates](src/main/resources/templates), [estáticos](src/main/resources/static), [Trator](TRATOR.md) |
| Editor de e-mail interno | Node.js 22 na CI, npm com lockfile, React 19.2.7, Maily Core 0.3.7, Maily Render 0.2.3, esbuild 0.28.2 e PostCSS 8.5.33. O build atualiza os assets versionados em `static/js/vendor`. | [manifesto](frontend/email/package.json), [lockfile](frontend/email/package-lock.json) |
| Dados | Imagens `postgres:18` e `redis:8` no Compose de desenvolvimento. Spring JDBC e Spring Data JPA estão no POM. A inicialização atual executa `estrutura-global.sql`, `estrutura-assineai.sql` e `estrutura-rdn.sql`, nessa ordem, com separador `@@`. Flyway está desativado e Hibernate usa `ddl-auto: none`. | [Compose dev](compose.dev.yaml), [Spring](src/main/resources/application.yaml), [SQL](src/main/resources/db) |
| Arquivos e assinatura | MinIO `RELEASE.2025-09-07T16-13-09Z` compilado no Docker com Go 1.25, SDK MinIO 9.0.3, PDFBox 3.0.8, OpenPDF 3.0.5 e Bouncy Castle 1.86. | [Dockerfile](Dockerfile.dev), [POM](pom.xml) |
| Identidade | WebAuthn via Spring Security, com Bitwarden como autenticador do piloto. O navegador usa sessão por passkey. | [PASSKEYS.md](PASSKEYS.md), [POM](pom.xml) |
| IA no backend | Spring AI 2.1.0-RC1 com cliente compatível com OpenAI. Endpoint e modelo são configuráveis em `application.yaml`. | [POM](pom.xml), [Spring](src/main/resources/application.yaml) |

Frameworks e bibliotecas sem versão própria no POM seguem o gerenciamento de dependências do Spring Boot ou do BOM correspondente. Para uma dependência transitiva específica, consulte `./mvnw dependency:tree` ou o lockfile npm do módulo.

## Ambiente local e integrações

Use Git, Docker e Docker Compose v2.24.4 ou mais recente. Para executar os gates no host, tenha JDK 25, Node.js 22 com npm, Python 3, GitHub CLI, jq e curl. A CI instala também as ferramentas Poppler para conferência de PDFs. A primeira instalação completa segue a [receita do README](README.md#instalação-local).

```bash
docker compose -f compose.local.yaml up -d --build
```

O Compose local combina [desenvolvimento](compose.dev.yaml) e [gateway](compose.gateway.yaml). O QA do produto usa o ambiente existente em `http://localhost:8081`, com seus registros e volumes. Use `compose.dev.yaml` em outro ambiente apenas quando o isolamento for indispensável. O perfil Spring dos dois ambientes é `local-test`. Nginx faz o proxy local. Para o login por passkey, abra a origem configurada em `APP_PASSKEY_ORIGEM`, por padrão `http://localhost:8081`. Use `localhost` também ao acessar links que dependem dessa origem. A porta padrão do Mailpit é 8025, com SMTP interno na 1025.

| Serviço | Versão ou fonte usada no ambiente completo | Porta local padrão |
| --- | --- | --- |
| DocuSeal | Imagem `docuseal/docuseal:3.4.0`, configurável no gateway | 3000 |
| Chatwoot | Imagem `chatwoot/chatwoot:v4.10.0`, configurável no gateway, com `pgvector/pgvector:pg16` | 3100 |
| WhatsApp | Ponte própria em Node.js 22 no Docker, Baileys 6.7.24, Pino 9.14.0 e QRCode 1.5.4 no lockfile. O pareamento ocorre no guia de instalação. | Interna no gateway |
| SMS Gateway | Imagem capcom6 fixada por digest no gateway, com `mariadb:11.4`. O [overlay Android](compose.sms-android.yaml) oferece HTTPS na porta 18443 por padrão. | 3001 |
| Mathesar | Imagem `mathesar/mathesar:0.12.0`. O catálogo se conecta à GLOBAL com o papel de integração definido no projeto. | 8000 |
| Mailpit | Imagem `axllent/mailpit:v1.31.1` | 8025 |
| Modelador BPMN | Exemplo bpmn-js fixado no commit `99b83fceb25b37dd54ba555fbb0da425a8743732`, compilado com Node.js 22. | 3201 |
| Maily externo | Aplicação fixada no commit `12436cef3af005a818ffe576003599910de5808b`, Node.js 22, pnpm 9.15.4 e React Router Serve 7.6.0. | 3202 |

Fontes das imagens e builds: [gateway](compose.gateway.yaml), [Mathesar](compose.mathesar.yaml), [Baileys](chat-baileys/package-lock.json), [BPMN](docker/bpmn/Dockerfile) e [Maily](docker/maily/Dockerfile). Algumas imagens usam tags móveis, como `nginx:alpine` e as tags `latest` dos serviços auxiliares em [compose.yaml](compose.yaml). Para reproduzir uma imagem exata, registre o digest usado na execução.

Use [.env.example](.env.example) e os YAML de configuração para descobrir nomes de variáveis. Mantenha senhas, tokens, chaves e certificados reais fora do Git. Em QA, use registros e destinatários fictícios e Mailpit. Reserve bancos descartáveis para testes automatizados que exigem banco vazio ou limpam dados.

## Onde trabalhar e como validar

| Tarefa | Entrada no código |
| --- | --- |
| Rotas, instalação, autenticação, assinaturas e integrações Java | [src/main/java/com/afirma/assina](src/main/java/com/afirma/assina) |
| Páginas, JavaScript, CSS e guia visual | [src/main/resources](src/main/resources) |
| Editor de e-mail e ponte WhatsApp | [frontend/email](frontend/email) e [chat-baileys](chat-baileys) |
| Testes Java e scripts de navegador | [src/test/java](src/test/java), [src/test/js](src/test/js) e [scripts](scripts) |

Execute os comandos pertinentes ao escopo:

```bash
./mvnw -B -ntp verify
docker compose -f compose.dev.yaml config --quiet
docker compose -f compose.local.yaml config --quiet
(cd frontend/email && npm ci && npm run build)
node --test src/test/js/chatwoot-instalacao.test.cjs
```

A CI usa PostgreSQL 18 vazio e injeta `AFIRMA_GLOBAL_TEST_URL`. Sem essa variável, testes condicionados a ela são pulados. Confira também as condições de execução das outras suítes no código de teste. A [CI no GitHub Actions](.github/workflows/ci-cd.yml) valida Java e PostgreSQL, JavaScript e Compose, aceites de tabelas e telas, segredos e dependências com Trivy e análise CodeQL. A publicação em GHCR usa imagem de [produção](docker/Dockerfile.producao) com Temurin 25 JRE, perfil `prod`, SBOM e tag por SHA do commit.
