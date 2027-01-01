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

O [SQL do RDN](src/main/resources/db/estrutura-rdn.sql) acrescenta o histórico e a fila da #470 sem preencher eventos retroativos nem alterar os registros existentes. A aplicação somente acrescenta fatos em `RdnEventos`. O vínculo com a publicação vem da instância. A fila usa a mesma base. Confira os itens em `FALHA` antes de reativar uma entrega. Após corrigir a origem, retome o item com a mesma identidade, estado `PENDENTE`, tentativas zeradas e próxima tentativa atual. Preserve as duas tabelas ao retornar o aplicativo à versão anterior. Para desfazer a estrutura, restaure o backup anterior em separado e reconcilie os dados posteriores antes de substituir a base.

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
| `RdnInstancias` | Mantenedor aprovou as duas tabelas na conversa da issue #466. | `2f2366a257d48c031dc528099b8853196eaa90f5019c30e166b43a4d99670c3c` |
| `RdnEventos` | Mantenedor aprovou expressamente a estrutura proposta na conversa da #470. | `3bebf8dee8be6b28b857ca6227e9c5b30e4c2b8a8b666091c47d1077325919a4` |
| `RdnEventosPendentes` | Mantenedor aprovou expressamente a estrutura proposta na conversa da #470. | `8efdaaa884a8b6f2f830622d75c6191c00dd0a50bdb9ff1017e5c38e27ca93fb` |
| `RdnComandos` | Mantenedor aprovou as duas tabelas na conversa da issue #466. | `3e31901d20b5367f51ee6a6ab0c6799e0437e5771798900648ce1284d1bbfde5` |
| `act_ge_bytearray` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `62582b0faeb537561f05c080e30990cdad6b7e56b2ab53ee11958fbc86282708` |
| `act_ge_property` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `3eb6f4aa1d78cb615f2fb3c3897e556e196bf940e53409a31795ed15aed25955` |
| `act_ge_schema_log` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `1652ea43249c92a11550830d33e8d43df66159fd33fbfa59638fe6122719ecc7` |
| `act_hi_actinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `c0fac2325cf0ec323ea12da245a0199db68f277a7e3f71d8ffe8ca652a108e4a` |
| `act_hi_attachment` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `435a6e0bd2c922176ebbb78fa215c6c1fd44f7d3ee66d82bb0eef83ac7e99397` |
| `act_hi_batch` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `e2d49e38f9fb1b459faefaddf5444da1e7a65977653675fd26cdff521dffc89b` |
| `act_hi_caseactinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `dc38fa25d3285329c55e0d50ecbd90aef7dfb030bffc33cf3d538312b30b5bbc` |
| `act_hi_caseinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `aa4ba7a149efa2cfc73395dd98c5e3ae8c7fccb274de2a7018dfc4b147d0a473` |
| `act_hi_comment` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `9a630f40d286c515651c5b7bcc1ec9cf98b0ec7fe56951ddd725be5ada0e652e` |
| `act_hi_dec_in` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `2813b4ef57dc2e954b9117b3f41227e03a8aac443bc792ca9ff1720e9cdac822` |
| `act_hi_dec_out` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `8e7daa43f83cb337af8ffa88372c7dfaaf11b0fa540cca4df19fd914b7d63f58` |
| `act_hi_decinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `3c06aedbd09241e47a514f1e9635219b80558a4e235960932e04718cf48aae94` |
| `act_hi_detail` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `49cef74ce21218eb0973dc926ee7133950b0ee34124d617648408f550e9d585f` |
| `act_hi_ext_task_log` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `a85ed0df26b6a5d7c9efc50bd8549e392ee531ed7456705671a4af1d20595262` |
| `act_hi_identitylink` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `7d729d791166dd86d9efb6498b07db1357a8bc73fc002390dea354649b31c770` |
| `act_hi_incident` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `b5c1254c31f226becc27be8ef702b17047f8bcfe502c1b36211a5741128bb561` |
| `act_hi_job_log` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `6691976859fbec7d6413cf4fa8d200266ab04f6a44e9e76650927a8e13688d19` |
| `act_hi_op_log` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `2d2537857ba6e8d844b196dd7e6526a7b893d264e54ed40b1e3093948914411d` |
| `act_hi_procinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `a3003ef610be433fb761b3dede5ff6838066f2653783f70f51432d77cb0b4131` |
| `act_hi_taskinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `e6c3a305aafa944c657e55d2d5397b1f08eb266c84b807e2758b32b7a90ead04` |
| `act_hi_varinst` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `90f85816089e5aa05e35b01c40ac17d15a38d21c704d5b1346b77d0e56221f21` |
| `act_id_group` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `6cdb96ec13a166bc6ef364cd3e97b577bb4cc15a020ae69dfbaeea83229423ec` |
| `act_id_info` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `c450fd7fd7b32bc137e806b24c99c1705b351f4452c3b6c88f5c415cb5db543e` |
| `act_id_membership` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `b751c059471f34df4725a0c7304d7c8fe6cd8e18243b3499102de01d4530a71f` |
| `act_id_tenant` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `f631c068f67ccfb0e8b3e15ea9a0ce2ce900b7aa364b6f6b63d98494acd2675f` |
| `act_id_tenant_member` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `151c49dd31022f1ee3175d3f32fa3079732947513c2fecd0adf17d6c57dc4077` |
| `act_id_user` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `43c7e66d04fa7ee6e1ee6383d565ff57d40d7a112e062d8929fb2bceff343d71` |
| `act_re_camformdef` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `3e9457a2b30be1af29e813fc33b8b0e1f0a30d569f43d86e9e95b1387f48bdeb` |
| `act_re_case_def` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `18cedeb8f934d4f45b523288815170dbd4bde75931c6c54dbb87e006de412c8e` |
| `act_re_decision_def` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `32f4ca4833dce26fbfe1068183926c2c5f84c4e97d1e191fd880bd1bb0d60cbe` |
| `act_re_decision_req_def` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `f629de55bc10a88d89593b7475de2f267824b83355bb90b33ac9592adc1e4d52` |
| `act_re_deployment` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `cb6f1b4c611e1bae96e5e24b956c9b1aa4e861c90a10bed153b91bf9413f30ea` |
| `act_re_procdef` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `304450c220108aa8736140fd06cb42c55b687a23e56e27ca2323f3de30c81d3c` |
| `act_ru_authorization` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `31658643034614f3d123ab6fe8c9d32f081ae0484cbb2e7e60b10155ae752829` |
| `act_ru_batch` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `7224845665dd1dd5a80692b4dfdff9bbcd5abf36423dcd77ff2dee141cba8b38` |
| `act_ru_case_execution` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `fa41a437b790a3240402b82096ee0cc78611af74dcdb4be210ddf79cd620b27f` |
| `act_ru_case_sentry_part` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `10e95d6c3dcd145d8812b893fc5db2d41aa2d256a6b835cbc21a898505e97b4f` |
| `act_ru_event_subscr` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `fb5243d4a045e899ffb54051127339f5673a7c6ac21c548b6518aa5eab1de79b` |
| `act_ru_execution` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `cfb4182214befec2720737141be844f1bf04318f64c4afccfb12a4bdbeeb025a` |
| `act_ru_ext_task` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `740215e02114826ca53fda28daf75181f13b127951413d1db8c36da421d3baec` |
| `act_ru_filter` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `bf01f4c3df14b436595e8220a9b6e370877649e032aac80554b5238843597fb9` |
| `act_ru_identitylink` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `61bd3b289ca8ce6a1ee4ea11d8cfd594492415867ef8d8e0e258e1625f5b0d75` |
| `act_ru_incident` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `094b814b7b35f654975985085331831f5fb27d06fd925b0bb88aeb73992e8389` |
| `act_ru_job` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `5e7ad60936946ca70c0af467008d69862eacf5bdd29298a17cd18202a884a8d3` |
| `act_ru_jobdef` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `a6cf51c6aa39dcc3a5f2245928b722855d90ca28180ac7019c07b6fbe02d1752` |
| `act_ru_meter_log` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `4f65e14fbe4e49da44d69dc5e5949cd7437677465351cdc236e09789d3162a3d` |
| `act_ru_task` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `fb1d671a8994d72e04bc29091a06c3e78d3e20aeadfa03f60e0b7500a69f2036` |
| `act_ru_task_meter_log` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `7e56f318142b9ec4a052aaec3a898a23d628a3cba3391935fd1eae67a79c6e92` |
| `act_ru_variable` | #466, aceite explícito do mantenedor para o banco exclusivo do Operaton 2.2.3. | `c31aadb0b72d8afb6dfe896d35f3f7c5630183fa214d21a8cc4ec1cfa015f3eb` |

### Cadastro de agentes (#385)

[Agente](src/main/resources/db/estrutura-agente.sql) guarda o cadastro da instalação. AgenteId identifica a linha e AgenteVersao rejeita gravações concorrentes. Nome obrigatório, instruções, provedor, modelo, temperatura de 0 a 2, canais Chat e WhatsApp e estado RASCUNHO, ATIVO ou PAUSADO. O inicializador preserva as linhas existentes e os bots. Em reversão, mantenha a tabela e exporte os cadastros antes de qualquer remoção.

A fila `AssineAiEntregas` registra uma solicitação por signatário e canal. A instalação cria a tabela vazia. O modo manual e os convites anteriores não entram na fila. Em reversão, interrompa o consumidor e preserve a tabela e as chaves para a retomada.
