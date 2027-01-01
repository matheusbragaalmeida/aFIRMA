# Mapa da arquitetura da FIRMA

Comece pela rota e siga até o efeito observável. A aplicação reúne os módulos em um monólito Spring. Este mapa descreve o código. O [PRD](PRD.md) define o que precisa funcionar e [TECHSPECS](TECHSPECS.md) descreve os ambientes.

Consulte as [decisões de arquitetura por módulo](decisoes/indice.md) para entender por que uma solução foi adotada e quando reavaliá-la.

```text
Navegador (Thymeleaf e JavaScript)
  → Nginx local → filtros e segurança → Spring MVC
                                        → instalação → contas externas e WhatsApp
                                        → login → WebAuthn e sessão na GLOBAL
                                        → Tratores → consultas e edição no PostgreSQL
                                        → regras → rascunhos e publicações no PostgreSQL
                                        → AssineAi → PostgreSQL, MinIO, Redis e e-mail
```

Cada seta indica uma chamada ou dependência. O navegador usa o autenticador do dispositivo. A chave privada permanece nele. O [proxy local](docker/dev-nginx.conf) encaminha as rotas gerais e inclui configurações de integrações. Antes do controlador, [FiltroEtapaInstalacao](src/main/java/com/afirma/assina/FiltroEtapaInstalacao.java) restringe os caminhos disponíveis e devolve 503 para módulos fora desta etapa. Confira também [SegurancaApi](src/main/java/com/afirma/assina/SegurancaApi.java).

## Onde mexer e como observar o resultado

| Entrada | Responsável, dados e integração | Falha e conferência em homologação |
| --- | --- | --- |
| `/instalacao` e `/api/instalacao` | [AutorizacaoInstalacao](src/main/java/com/afirma/assina/AutorizacaoInstalacao.java) confere operação, acesso local, origem, perfil, limites e repetição antes do [controlador](src/main/java/com/afirma/assina/ControleInstalacao.java). Registra o resultado HTTP sem dados do pedido. [ServicoInstalacao.executar](src/main/java/com/afirma/assina/ServicoInstalacao.java) coordena [contas externas](src/main/java/com/afirma/assina/ContasServicosInstalacao.java) e WhatsApp. Grava o progresso em `GLOBAL.GlobalServicosInstalacao`. Para destinos existentes, `/api/instalacao/vincular?destino` usa [AutenticacaoDestino](src/main/java/com/afirma/assina/AutenticacaoDestino.java) sem seguir redirecionamentos. A sessão guarda por serviço o destino confirmado e o limite de 15 minutos, sem credenciais. A gravação confere essa confirmação. | Em instalação de teste, conferir o estado por serviço após recarregar. Uma etapa pendente deve continuar identificável. Preservar as contas já configuradas. |
| `/entrar`, `/afirma/trator` | [Login e sessão](#do-login-à-página-protegida). [ControleTratorGlobal](src/main/java/com/afirma/assina/ControleTratorGlobal.java) lê o cadastro pelo usuário da sessão. Em `/api/global/cadastro`, delega o certificado ao [cofre](src/main/java/com/afirma/assina/CofreCertificadoEmpresa.java). | Sem sessão, a página redireciona. Com sessão, conferir o cadastro após recarregar. A API recusa e-mail inválido. |
| `/assineai/trator` | [ControleTratorAssineAI.pagina](src/main/java/com/afirma/assina/ControleTratorAssineAI.java) consulta assinaturas. [trator-assineai.js](src/main/resources/static/js/trator-assineai.js) usa a [montagem comum](src/main/resources/static/js/trator-firma.js). | Conferir ordem e filtros após recarregar no mesmo navegador. Distinguir uma grade vazia de uma sessão expirada. Ver [Trator](TRATOR.md). |
| `/preparar-assinaturas`, `/assineai/convite/{token}` | [Preparação e coleta](#do-convite-ao-histórico-e-ao-pdf) ligam signatários, arquivos e histórico. A sessão pública do convite é própria. | Verificar código recusado, versão do PDF e resultado após o último aceite com documentos fictícios. Não registrar o token. |
| `/afirma/regras-de-negocio`, `/api/regras-negocio` | [ControlePaginaAssinatura.regrasNegocio](src/main/java/com/afirma/assina/ControlePaginaAssinatura.java) serve o editor. [ControleRegrasNegocio](src/main/java/com/afirma/assina/ControleRegrasNegocio.java) exige acesso. [RegrasNegocio.salvar e publicar](src/main/java/com/afirma/assina/RegrasNegocio.java) usam `Rdn`, com rascunho na versão zero e publicação em versão positiva. | Edição com revisão antiga retorna 409. Conferir que uma nova publicação preserva a regra gravada no histórico de assinaturas anteriores. |

**Cobertura**. As cinco linhas descrevem conferências propostas. A [retirada das suítes](MANUTENCAO.md#cobertura-retirada-na-integração) deixou os fluxos sem regressão automatizada. Consulte os [avisos prévios](AGENTS.md#antes-de-criar-ou-executar) antes de executar e os [critérios de liberação](PRD.md#critérios-para-liberar-uma-opção) antes de considerar uma opção pronta.

## Do login à página protegida

1. [ControleLoginPasskey.pagina](src/main/java/com/afirma/assina/ControleLoginPasskey.java) pode encaminhar o primeiro acesso local para a instalação. No login, [entrar-passkey.js](src/main/resources/static/js/entrar-passkey.js) pede opções em `POST /api/passkey/login/opcoes`. O controlador verifica a origem. [LoginPasskey.iniciar](src/main/java/com/afirma/assina/LoginPasskey.java) gera o desafio e o vincula a um cookie temporário.
2. O navegador chama `navigator.credentials.get` e envia a credencial a `POST /api/passkey/login`. `LoginPasskey.autenticar` consome o desafio válido, confere a credencial e o titular e registra o login. [SessaoPasskey.abrir](src/main/java/com/afirma/assina/SessaoPasskey.java) associa o resumo do segredo à credencial e à expiração em `GLOBAL.GlobalSessoesPasskey`. A resposta entrega o cookie da sessão e expira o do desafio.
3. O navegador segue para `/afirma/trator`. `ControleTratorGlobal.pagina` chama `SessaoPasskey.buscar`, que verifica validade e presença da credencial. Sem sessão, volta a `/entrar`. Para páginas como `/preparar-assinaturas`, o [FiltroPaginasPasskey](src/main/java/com/afirma/assina/FiltroPaginasPasskey.java) faz essa barreira antes do controlador.
4. O [FiltroSessaoPasskey](src/main/java/com/afirma/assina/FiltroSessaoPasskey.java) trata APIs administrativas selecionadas. Sem sessão ele deixa a cadeia prosseguir. Confira a autorização da rota e do controlador. Para verificar a saída, encerre pelo fluxo de [passkeys](PASSKEYS.md) e reabra uma página protegida.

## Do convite ao histórico e ao PDF

1. [ControlePreparacaoAssineAi.convites](src/main/java/com/afirma/assina/ControlePreparacaoAssineAi.java) exige sessão e origem em `POST /api/preparacao-assineai/convites`. [ServicoPreparacaoAssineAi.criar](src/main/java/com/afirma/assina/ServicoPreparacaoAssineAi.java) valida PDFs, grava o envelope e os signatários, guarda originais no [MinIO](src/main/java/com/afirma/assina/ArmazenamentoMinio.java) e registra `CONVITE_GERADO`. A geração do link por si só não comprova entrega.
2. Para aplicar uma regra ao novo envelope, `RegrasNegocio.modeloAssinatura` seleciona a última publicação de **+ Assinatura** ou o BPMN de referência sem identificador de publicação. A criação grava o vínculo em `AssineAiRegraPublicacaoId` e copia versão e BPMN para o histórico. Executar processos personalizados completos continua previsto no [PRD](PRD.md#acompanhar-e-executar).
3. [ControleConviteAssineAi](src/main/java/com/afirma/assina/ControleConviteAssineAi.java) abre a página. Sob `/api/assineai-convites/{token}`, [ApiConviteAssineAi](src/main/java/com/afirma/assina/ApiConviteAssineAi.java) consulta o resumo do token e os prazos. Em `/codigo` e `/autenticar`, [AcessoConviteAssineAi](src/main/java/com/afirma/assina/AcessoConviteAssineAi.java) coordena e-mail, limites e sessão temporária no Redis. Após a confirmação, `registrarAcesso` registra `CONVITE_ABERTO`. Sem a sessão, o PDF exige autenticação.
4. Em `/assinar`, [ServicoColetaAssineAi.assinar](src/main/java/com/afirma/assina/ServicoColetaAssineAi.java) confere o aceite e a versão apresentada, aplica as marcas, guarda o PDF atualizado e grava `ASSINATURA_REGISTRADA` por [HistoricoAssineAi.registrar](src/main/java/com/afirma/assina/HistoricoAssineAi.java). Se a transação falhar, há uma tentativa de remover novos objetos. Confira banco e armazenamento separadamente.
5. Após o último aceite, `concluirDocumentos` usa o certificado do criador quando disponível ou conserva a chave atual. Grava a chave do documento assinado. A coleta marca o envelope como finalizado e registra `ASSINATURA_FINALIZADA`. Confira eventos e documentos em [ControleDetalhesAssineAi.historico](src/main/java/com/afirma/assina/ControleDetalhesAssineAi.java), na rota `/assineai/assinaturas/{id}/historico`.
6. **Download pelo convite (#442).** Após conferir acesso e aceite, `ApiConviteAssineAi.finalizado` entrega a cópia parcial somente enquanto a coleta está aberta. Depois lê `DocumentoAssinadoChaveMinio` como o Trator. Um PDF segue diretamente. Para vários, cria um ZIP em memória com nomes numerados por ordem. A falta de versão final impede a entrega do conjunto. A prévia de leitura usa o documento atual ou original.

## Fronteiras em transição

Siga as [responsabilidades do backend](.agents/skills/iniciar-tarefas/references/engenharia.md#backend). O controlador traduz HTTP, o serviço coordena regras e transações, o repositório concentra SQL e o adaptador acessa a integração.

**Preparação do AssineAi · [#345](https://github.com/matheusbragaalmeida/aFIRMA/issues/345)**

- Em `GET /api/preparacao-assineai/recursos`, [ControlePreparacaoAssineAi](src/main/java/com/afirma/assina/ControlePreparacaoAssineAi.java) exige sessão (401 na ausência) e envia `no-store` no sucesso. Antes consultava a GLOBAL e montava a resposta. Agora [ServicoPreparacaoAssineAi.recursos](src/main/java/com/afirma/assina/ServicoPreparacaoAssineAi.java) compõe empresa, usuário e disponibilidade dos canais. Para mudar os dados consultados, edite [RepositorioPreparacaoAssineAi.buscarCadastro](src/main/java/com/afirma/assina/RepositorioPreparacaoAssineAi.java). A chave continua sendo o usuário da sessão. A leitura não grava histórico nem acessa arquivos.
- No [POST de convites](#do-convite-ao-histórico-e-ao-pdf), o controlador também confere a origem (403). O serviço mantém o SQL de escrita na transação de `criar`. Em repetição, confere criador e resumo das chaves (409 em conflito). Valida cada PDF e seus campos antes de guardar os originais em `ArmazenamentoMinio`. Em caso de rollback, tenta remover as chaves gravadas e registra falhas de limpeza. O armazenamento externo não participa da transação SQL.

Depois de `./mvnw -B -ntp compile`, rode `python3 scripts/verificar-fronteiras.py`. A CI usa o mesmo [verificador](scripts/verificar-fronteiras.py). O compilador aceita dependências que violam a divisão de responsabilidades. O `jdeps` do JDK 25 permite conferi-las sem biblioteca ou suíte adicional.

| Regra | Exemplo permitido | Exemplo que bloqueia a CI |
| --- | --- | --- |
| Controladores delegam a persistência | `ControleRegrasNegocio` chama `RegrasNegocio`. | Ligar `ControleRegrasNegocio` diretamente a `JdbcTemplate` ou `NamedParameterJdbcTemplate`. |
| Serviços usam o adaptador de arquivos | `ServicoPreparacaoAssineAi` chama `ArmazenamentoMinio`. | Ligar `ServicoPreparacaoAssineAi` diretamente a `io.minio.MinioClient`. |

**Dívida após a #345 · [#331](https://github.com/matheusbragaalmeida/aFIRMA/issues/331).** Para preservar as consultas atuais sem reorganizar os fluxos, `EXCECOES` admite somente os pares de classe e dependência já encontrados em `com.afirma.assina`.

- `JdbcTemplate` em `ApiConviteAssineAi`, `ControleDetalhesAssineAi`, `ControleProntidaoAssinatura`, `ControleTratorAssineAI` e `ControleTratorGlobal`.
- `NamedParameterJdbcTemplate` em `ControleCanalOficial` e `ControleEmpresaRelacionamento`.

Ao extrair uma consulta ou retirar a classe, apague o par que perdeu o uso no mesmo trabalho e atualize este inventário. A CI aponta exceções ociosas. O adaptador `ArmazenamentoMinio` também usa `@Service`. Ele é o ponto de integração permitido enquanto encapsular o cliente.

**Limites.** O verificador identifica classes de `com.afirma` pela referência direta a `Controller`, `RestController` ou `Service` do Spring. Uma referência à própria classe da anotação pode gerar falso positivo. Revise manualmente anotações compostas, reflexão, dependências indiretas, outros clientes e novos usos de um par já permitido. Confira os [ensaios](MANUTENCAO.md#fronteiras-do-backend).

Atualize o mapa ao trocar rota, responsável, limite de acesso, integração, persistência ou evidência esperada. Use [DATABASE.md](DATABASE.md) para definições de esquema e [MANUTENCAO.md](MANUTENCAO.md) para resultados observados.

### Engenharia local do Trator (#369)

O GET `/afirma/engenharia` mantém o catálogo compilado de MANUTENCAO.md e consulta separadamente os arquivos locais. A descoberta segue as convenções de nomes em InventarioEngenharia, sem seguir links. Arquivos fora dessas convenções precisam de uma regra de identificação. O POST `/afirma/engenharia/exclusao` exige origem da passkey, perfil local-test, aba ativa e administrador da instalação. A prévia vale dez minutos, uma única vez, para o caminho, justificativa e revisão conferidos. A confirmação repete as verificações.

Para desenvolvimento no WSL, execute a aplicação localmente com Git e defina APP_ENGENHARIA_ATIVA=true e APP_ENGENHARIA_REPO com a raiz absoluta de uma árvore Git dedicada. O JRE isolado do Compose não inclui Git nem o checkout. Não monte o socket Docker no servidor web. A consulta ao catálogo continua disponível sem checkout.

As regressões Java independentes em `scripts/Verificar*.java` entram em Testes. Os guardas estruturais da CI e os inicializadores de banco ficam fora do inventário. A exclusão de uma regressão Java independente requer o validador adicional.

Para excluir, use uma branch limpa como 369-inventario e um arquivo versionado. Instale uma cópia revisada de `scripts/validar-exclusao-engenharia.sh` em diretório confiável fora do checkout e indique seu caminho absoluto em APP_ENGENHARIA_VALIDADOR. Prepare o cache com o wrapper Maven 3.10.0 e disponibilize a imagem indicada no script. A validação roda verify sem rede em cópia do commit sem o arquivo. O serviço indica possíveis dependências por busca textual e bloqueia até que as referências sejam tratadas na branch.

Se houver migrações ou suítes fora do Maven, configure APP_ENGENHARIA_VALIDAR_EXTRAS com um executável confiável externo. Ele recebe o caminho relativo a excluir e o commit, executa as verificações adicionais em cópia isolada e só pode retornar zero após confirmar que a migração alvo não foi aplicada, simular as migrações afetadas, verificar compatibilidade e executar as suítes afetadas. Na ausência de evidência ou de adaptador, bloquear. A aplicação desta revisão não tem mecanismo ativo de migração nem adaptador para essas suítes.

A operação move o arquivo para `engenharia-excluidos/<id>/arquivo` no diretório Git da árvore local e registra a justificativa ao lado. Não altera o índice. Para desfazer, após conferir que o caminho continua vazio, recupere a cópia ou use git restore no caminho excluído antes de qualquer commit. Nenhuma tabela é criada.

### Agentes (#385)

GET e POST /afirma/agentes passam por ControleAgentes. A sessão de passkey deve pertencer ao administrador da instalação. A gravação exige também a origem configurada. ServicoAgentes limita a escrita à tabela Agente, confere versão na atualização e valida a prontidão do n8n no destino salvo antes da ativação. Não chama o motor de bots.

## Histórico de execução da regra

[ServicoEventos](src/main/java/com/afirma/assina/ServicoEventos.java) recebe fatos internos da aplicação. A confirmação do início no Operaton, a preparação de comandos e o histórico da assinatura usam a transação do chamador. O repositório resolve a publicação e valida o vínculo do comando antes de gravar. Uma notificação PostgreSQL em `rdn_eventos` transporta apenas o identificador após o commit. O consumidor precisa consultar o histórico com autorização e reconciliar o estado ao reconectar. O canal não retém notificações.

O [BPMN documental](docs/bpmn/ServicoEventos.bpmn) descreve o serviço. A central não publica eventos sobre seu próprio funcionamento.
