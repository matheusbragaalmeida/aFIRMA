# Banco de dados da FIRMA

A `GLOBAL` é a tabela de negócio desta primeira etapa. Ela guarda o cadastro do primeiro administrador, o estado da instalação e as passkeys vinculadas ao usuário. O Trator consulta o cadastro. No Mathesar, é possível editar nome, sobrenome e e-mail no mesmo registro.

## Nomenclatura

- O nome físico da tabela é `"GLOBAL"`.
- Cada coluna começa com `Global` e usa palavras em português, com inicial maiúscula e sem separadores. Exemplos: `"GlobalId"`, `"GlobalNomeUsuario"` e `"GlobalEmailUsuario"`.
- Use aspas duplas no SQL para preservar as maiúsculas e minúsculas dos identificadores no PostgreSQL.

## Campos atuais

| Coluna | Uso |
| --- | --- |
| `GlobalId` | Identificador do registro. |
| `GlobalNomeUsuario`, `GlobalSobrenomeUsuario`, `GlobalEmailUsuario` | Cadastro do usuário. |
| `GlobalUsuarioLogin` | Nome de usuário compartilhado pelas plataformas que aceitam login por usuário. |
| `GlobalServicosInstalacao` | Estado da configuração de cada serviço. |
| `GlobalIdentificadorWebAuthn`, `GlobalPasskeysUsuario` | Identificador do titular e dados públicos das credenciais. |
| `GlobalConvitesPasskey`, `GlobalDesafiosLogin`, `GlobalSessoesPasskey`, `GlobalEventosPasskey` | Dados de acesso e histórico de passkey no próprio registro. |
| `GlobalUsuarioSms` | Username gerado pelo aplicativo SMS Gateway. |
| `GlobalSenhaSms` | Password gerado pelo aplicativo SMS Gateway, armazenado com cifra. |
| `GlobalCertificadoDigital` | Arquivo PFX/P12 cifrado, opcional (`bytea`). |
| `GlobalSenhaCertificadoDigital` | Senha do PFX/P12 cifrada, opcional (`bytea`). |

A permissão de uso de certificado vencido fica em `GlobalServicosInstalacao.certificadoPermitirVencido`. Ausência da chave equivale a desmarcado.

A GLOBAL guarda a instalação e a identidade. A tabela `"AssineAi"` guarda os processos de assinatura. A tabela `"AssineAiDocumentos"` guarda os documentos vinculados e as referências dos PDFs no MinIO. A senha comum do cadastro fica fora do banco e a chave privada da passkey permanece no autenticador. A instalação carrega as definições SQL em `db/` na ordem configurada em `application.yaml`.

A tabela `"Rdn"` usa versão zero para o rascunho e versões positivas para publicações imutáveis. As novas assinaturas guardam o identificador da publicação em `AssineAiRegraPublicacaoId` e uma cópia do BPMN no histórico. O [SQL do RDN](src/main/resources/db/estrutura-rdn.sql) declara a tabela no bootstrap, sem alterar tabelas ou dados anteriores.

Novas tabelas, inclusive técnicas, exigem aceite prévio do mantenedor, conforme o [AGENTS.md](AGENTS.md).

## Inicialização sem migrações

O [Spring](src/main/resources/application.yaml) lê [GLOBAL](src/main/resources/db/estrutura-global.sql), [AssineAi](src/main/resources/db/estrutura-assineai.sql) e [Rdn](src/main/resources/db/estrutura-rdn.sql), nessa ordem. Em base vazia, instala a estrutura atual. O JAR exclui `db/migration/`, inclusive em builds incrementais. Os 73 arquivos históricos desse diretório podem ser consultados com `git ls-tree -r 7ee3778^ -- src/main/resources/db/migration`. A [#326](https://github.com/matheusbragaalmeida/aFIRMA/issues/326) trata das conversões antigas.

Antes de qualquer escrita, o primeiro script recusa a tabela legada `AssineAI`, inclusive se coexistir com `AssineAi`. Se já houver `GLOBAL`, quatro colunas precisam existir e aceitar nulo.

| Coluna | Tipo |
| --- | --- |
| `GlobalUsuarioSms` | `varchar(63)` |
| `GlobalSenhaSms`, `GlobalCertificadoDigital`, `GlobalSenhaCertificadoDigital` | `bytea` |

O inicializador não renomeia tabelas ou colunas, não copia `GlobalCredencialSms` nem preenche o usuário de SMS. A conferência é restrita aos nomes e definições acima. Não garante a integridade das credenciais, outros campos ou vínculos. Consulte os [ensaios da #342](MANUTENCAO.md#registro-de-testes-e-mudanças-de-banco).

**Se o início for bloqueado**, interrompa a atualização e preserve a base e os volumes. Registre a mensagem sem dados privados, o SHA ou digest da versão de origem e a divergência no painel. Confira em cópia isolada se a última versão compatível consegue ler os registros antes de recuperá-la. Se a origem for desconhecida, mantenha a base preservada até definir o plano. Não use o reinício da instalação para corrigir o esquema.

### Decisão sobre as bases antigas

Em 20/12/2026, na [#326](https://github.com/matheusbragaalmeida/aFIRMA/issues/326), o mantenedor escolheu preservar os 73 scripts no histórico do Git e avaliar cada conversão necessária em uma tarefa própria. A instalação continua com os três inicializadores atuais. Esta decisão não autoriza conversões de dados.

O [inventário completo](https://github.com/matheusbragaalmeida/aFIRMA/tree/872c58cd6451ad9ea59e475036392695ea4168bf/src/main/resources/db/migration) vai de V1 a V73, sem lacunas. Para localizar um arquivo por versão, execute o comando abaixo.

```bash
git ls-tree -r --name-only 872c58cd6451ad9ea59e475036392695ea4168bf -- src/main/resources/db/migration | sort -V
```

O [PR #347](https://github.com/matheusbragaalmeida/aFIRMA/pull/347) retirou os ajustes automáticos. O [PR #355](https://github.com/matheusbragaalmeida/aFIRMA/pull/355) acrescentou a guarda de compatibilidade e a exclusão dos scripts no JAR.

| Ajuste anterior | Conduta para uma instalação existente |
| --- | --- |
| Adicionar usuário SMS, certificado digital e senha do certificado na GLOBAL | Se faltar uma coluna, preservar a base. Identificar a versão que a criou antes de propor alteração. |
| Renomear GlobalCredencialSms para GlobalSenhaSms e deduzir GlobalUsuarioSms do identificador do serviço ou do login | Conferir a origem da credencial e a conta correta sem expor valores. A presença das colunas atuais não comprova que a credencial funciona. |
| Renomear AssineAI e as colunas com esse prefixo para AssineAi | Conferir nomes, vínculos e possível coexistência das duas tabelas em cópia isolada. Preservar ambas até decidir o mapeamento. |

Para cada conversão, registrar na tarefa a versão de origem, a divergência, os dados a preservar e como verificar a recuperação. Obter a decisão do mantenedor antes de alterar scripts.

## Autorização para novas tabelas

Antes de criar uma tabela, apresente seu nome físico e todas as colunas em um quadro com **Grupo** e **Colunas propostas**. Indique chave primária, vínculos, tipos e restrições relevantes. Aguarde o aceite explícito do mantenedor para a proposta. Vale para tabelas de negócio, técnicas e geradas por ferramentas. Registre aqui o aceite e o SHA-256 do comando DDL, sem o ponto e vírgula final. O histórico de aceites inclui renomeações. Uma mudança na definição exige novo aceite antes da criação.

| Tabela | Aceite | SHA-256 do DDL |
| --- | --- | --- |
| `GLOBAL` | Consolidação da estrutura existente em 17/12/2026 a pedido do mantenedor para retirar as migrações. Mesma tabela e mesmas colunas. | `4beb088c13fc57dfc5539e04613d4d585f011aed474fa16898ca9114b9fd11f7` |
| `AssineAI` | matheusbragaalmeida, 2026-12-14, nesta conversa. Tabela principal com as 20 colunas apresentadas. | `ad34f4484bb5557f216084c48a0f9e014479d5191ba3bddf3af28e8f044188c2` |
| `AssineAi` | matheusbragaalmeida, 2026-12-14. Autorizou renomear AssineAI e suas 20 colunas para AssineAi. | `186075c591406f50d8727836091590609c8b781689437d968200577c97198532` |
| `AssineAiDocumentos` | matheusbragaalmeida, 2026-12-14. Aprovou as 15 colunas propostas, com o nome AssineAiDocumentos. | `cca48ed4ba4f6724fc335884777b810bbf0435ca5c0b0627c64dd92b984c4ca5` |
| `AssineAiEntregas` | matheusbragaalmeida, aceite explícito em 22/12/2026 para a fila da #292 e suas 13 colunas. | `7aa88af15a06d4008add491f5c3bdc4ff28794c2eded9e0f7b4bfe45f266e268` |
| `AssineAiSignatarios` | matheusbragaalmeida, aceite explícito nesta conversa para as 31 colunas apresentadas. | `6e2102616dc44b00d1d9ea2e92c6235733d8c1c311ca7737c71a4a9c70289e01` |
| `AssineAiHistoricos` | matheusbragaalmeida, aceite explícito nesta conversa para as 10 colunas apresentadas. | `f44bdd1d2f9e7150138484793424e75efdd4a230107b6d2bb67e3ae878780f6e` |
| `Agente` | Mantenedor aprovou o quadro de colunas da #385 em 22/12/2026. | `e8789f3f609da7b5a717b4942b44558db42b16598dca871d9edfd6ad8952d129` |
| `Rdn` | Mantenedor autorizou o quadro de colunas na conversa da issue #325, com rascunho na versão zero e publicações em versões positivas. | `86ed346a765d83c4c764c34b6cd6e46d33758caa1267a54a131251e98e0a0363` |

### Cadastro de agentes (#385)

[Agente](src/main/resources/db/estrutura-agente.sql) guarda o cadastro da instalação. AgenteId identifica a linha e AgenteVersao rejeita gravações concorrentes. Nome obrigatório, instruções, provedor, modelo, temperatura de 0 a 2, canais Chat e WhatsApp e estado RASCUNHO, ATIVO ou PAUSADO. O inicializador preserva as linhas existentes e os bots. Em reversão, mantenha a tabela e exporte os cadastros antes de qualquer remoção.

A fila `AssineAiEntregas` registra uma solicitação por signatário e canal. A instalação cria a tabela vazia. O modo manual e os convites anteriores não entram na fila. Em reversão, interrompa o consumidor e preserve a tabela e as chaves para a retomada.
