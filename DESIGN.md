# Design da FIRMA

O Trator GLOBAL, em `/afirma/trator`, usa a estrutura visual do Trator de assinaturas, referência para as tabelas da FIRMA. As demais telas usam a mesma linguagem visual e organizam o conteúdo de acordo com a tarefa.

O [Guia de estilo HTML](src/main/resources/static/guia-de-estilo.html), em `/guia-de-estilo.html`, reúne exemplos interativos.

## Serviços no guia de instalação

Na revisão da #466, Senha ocupa o passo 2 e Serviços o passo 3. Configurar serviços inicia a fila e mantém a tabela visível nas falhas. A tabela do Trator mostra Serviço, Origem, Estado e Ações com cabeçalhos fixos, sem seletor de colunas nem filtros nos títulos. Em Senha, Usuário e Senha padrão ficam lado a lado no computador e empilhados no celular. A lista de contas locais determina se a senha aparece. Configurar expande a linha. O seletor, os botões e o aviso de conexão seguem os componentes do guia. No celular, os rótulos acompanham cada valor para manter o serviço e sua ação juntos. Mudar o domínio invalida a confirmação. Salvar escolha mantém o rascunho até Configurar serviços.

Na #414, Personalizar por serviço expande abaixo de Usuário e Senha padrão. Cada conta Docker pendente recebe o mesmo campo com botão de visibilidade e ajuda. O resumo enumera quem ainda usará a senha padrão. Na tabela de Serviços, Aguardando vínculo mantém a ação Vincular conta. O diálogo identifica o destino antes do envio. Uma falha permite tentar novamente ou adiar pela origem.

Ao retomar, Serviços reúne os motivos das falhas e os links de acesso. Vincular conta abre um diálogo com as credenciais do serviço. A exclusão dos dados de cada serviço Docker fica na linha e a exclusão completa no rodapé. O diálogo identifica o impacto e exige a frase do serviço. O Mathesar usa a conexão automática com a base da instalação. O atalho para o PostgreSQL aparece após o acesso ser confirmado. Todas as integrações usam o ícone Configurar e o seletor Origem com Docker, Local autorizado e Externo, nessa ordem. O ícone de corrente abre Vincular conta quando o serviço permite autenticação. O n8n segue esse padrão inclusive ao trocar uma origem já salva. Após uma exclusão, Continuar em Serviços fecha a confirmação e leva o foco ao estado da linha. Voltar em Serviços retorna a Senha. Ao finalizar o passo 3, o guia abre SMS. No celular, o nome e o estado precedem as ações. A navegação reserva espaço no rodapé e os indicadores permanecem transparentes.

## Catálogo de componentes

Consulte o [mapa de reuso e estados](ATOMIC_DESIGN.md#mapa-de-reuso-do-formulário-do-guia). Para os formulários do [wizard](src/main/resources/templates/paginas/assinaturas/preparar-assinaturas.html) e da [instalação](src/main/resources/templates/paginas/acesso/instalacao.html), carregue [assinatura.css](src/main/resources/static/css/assinatura.css) e depois [envelopes.css](src/main/resources/static/css/envelopes.css).

| Função e camada | Implementação e consumidor | Exemplo e limite |
| --- | --- | --- |
| Progresso da instalação · componente do guia | [Painel de progresso](src/main/resources/static/js/progresso-instalacao.js) e modelo `#modelo-progresso` em `instalacao.html` | Mantenha o resumo e **Ver logs** no contexto. Use a [janela de logs](src/main/resources/static/js/janela-logs.js) com o visual da confirmação de exclusão, sem bloquear o guia. Setas movem e Shift com setas redimensiona. Anuncie mudanças de etapa em `role="status"` e mantenha o relógio fora da região de avisos. |
| Ações principal e secundária de formulário · átomos compartilhados | `.botao-navegacao-wizard` e `.botao-carteira` em `assinatura.css`. Na instalação, Avançar e Testar conexão. | [Mostrar recado e Restaurar](src/main/resources/static/guia-de-estilo.html#controles). Reserve `.acao` para o contexto do Trator. |
| Ação de linha · átomo compartilhado | [FirmaTabela.botaoAcao](src/main/resources/static/js/tabela-core.js) e [FirmaTrator.preencherAcoes](src/main/resources/static/js/trator-firma.js) em [GLOBAL](src/main/resources/static/js/trator-global.js) e [AssineAi](src/main/resources/static/js/trator-assineai.js). | [Ações por linha](src/main/resources/static/guia-de-estilo.html#guia-acoes-trator). O guia demonstra a expansão, sem excluir registros. |
| Senha · molécula compartilhada | `.entrada-senha`, `.botao-olho[data-visibilidade-senha]` em `assinatura.css` e [visibilidade-senha.js](src/main/resources/static/js/visibilidade-senha.js). Veja a senha de SMS na instalação. | [Senha de exemplo](src/main/resources/static/guia-de-estilo.html#exemplo-senha). Para campos inseridos depois, chame `FirmaVisibilidadeSenha.inicializar(raiz)`. |
| Campo com rótulo · molécula compartilhada | `.campos` agrupa `.campo` com `label[for]` e `input[id]` em `assinatura.css`. Veja Nome na instalação. | [Signatário](src/main/resources/static/guia-de-estilo.html#exemplo-nome). |
| Seletor · átomo compartilhado | `select.seletor-posicionamento` em `envelopes.css`, dentro de `.campo`. Veja `#tipo-campo` no wizard. | [Campo](src/main/resources/static/guia-de-estilo.html#exemplo-campo). Sem `base-select`, o menu é nativo. |
| Voltar · átomo, variante de navegação | `.botao-navegacao-wizard.botao-secundario` em `.navegacao-preparacao` de `envelopes.css` no wizard e na instalação. | [Etapas](src/main/resources/static/guia-de-estilo.html#exemplo-wizard). Voltar começa desabilitado. |
| Entrar · átomo, variante de acesso | [Porteira](src/main/resources/templates/paginas/acesso/entrar-passkey.html) com `.botao.botao-primario.porteira-entrar` em `inicio.css` e `entrar-passkey.css`. | Em `/entrar`, [entrar-passkey.js](src/main/resources/static/js/entrar-passkey.js) bloqueia o botão durante a tentativa e informa falhas em `#situacao-login`. |
| Diálogo · organismo compartilhado | `dialog.janela-preparacao` em `envelopes.css`. Veja [renomearDocumento](src/main/resources/static/js/preparar-assinaturas.js) e `#chatwoot-reinicio` na instalação. | [Renomear](src/main/resources/static/guia-de-estilo.html#guia-dialogo) usa o grupo flexível `.guia-acoes`. Confira o rodapé `.rodape-formulario` no wizard. |
| Fechar busca · átomo de navegação | [botao-fechar :: fechar](src/main/resources/templates/fragmentos/atomos/botao-fechar.html) em [navegacao-firma](src/main/resources/templates/fragmentos/organismos/navegacao-firma.html). | Variante de `.firma-dialog` em `sistema.css`. [sistema.js](src/main/resources/static/js/sistema.js) liga `data-firma-fechar` ao diálogo. |
| Recados · molécula compartilhada | [FirmaMensagens.mostrar](src/main/resources/static/js/mensagens-firma.js) e [mensagens-firma.css](src/main/resources/static/css/mensagens-firma.css). No wizard, `#erro-preparacao` usa `data-firma-mensagem`. | [Simular erro](src/main/resources/static/guia-de-estilo.html#guia-simular-erro) chama a função diretamente. |
| Grade · organismo compartilhado | `FirmaTrator.montar` e `mostrarCarregamento` em `trator-firma.js`. [Arquivos do Trator](#onde-conferir-no-código). | [Carregamento](src/main/resources/static/guia-de-estilo.html#guia-carregamento) simula a espera. Confira `aria-busy` na grade real. |

Quando faltar um exemplo, componha peças existentes. Estilos locais organizam a posição das peças. A aparência e os estados do controle pertencem ao componente compartilhado.

**Senha legada.** O [fragmento de credencial](src/main/resources/templates/fragmentos/moleculas/campo-credencial.html) tem uma lacuna, pois falta o olho. O [certificado da empresa](src/main/resources/templates/paginas/assinaturas/empresa-assineai.html) usa uma implementação duplicada em [empresa-assineai.js](src/main/resources/static/js/empresa-assineai.js) com `data-alvo`. Evite associar os dois scripts ao mesmo botão. A unificação visual dos legados depende de decisão do mantenedor.

## Aprovação de telas

Ao propor uma tela nova ou um redesenho, localize a tela anterior no código e indique o que será reaproveitado. Se for inédita, indique o componente de referência do guia de estilo. Use `grill-me` para decidir navegação, conteúdo, ações e estados. Apresente o desenho e aguarde o aceite explícito do mantenedor antes de implementá-lo. Confira no navegador se a tela corresponde ao que foi aprovado.

Registre cada alvo aprovado no quadro, com a referência anterior, o acordo de interface e a evidência do aceite. Use `template:` com o caminho completo do HTML e `rota:` com o caminho da página. Para um redesenho no mesmo caminho, registre também o novo acordo. O hook e o CI identificam novos HTMLs de página e rotas Spring declaradas em controladores de tela. A revisão confere redesenhos no mesmo caminho e a fidelidade visual.

| Alvo | Referência anterior | Desenho aprovado | Aceite do mantenedor |
| --- | --- | --- | --- |
| `template:src/main/resources/templates/paginas/agentes.html` | Grade de Engenharia e diálogo da tabela | Aba após AssineAi, filtros, colunas, edição, rascunho, ativação e pausa. Conforme correção do mantenedor, Novo agente à direita do rodapé e título clicável para largura. | Mantenedor aprovou o fluxo e a tela da #385 em 22/12/2026. |
| `rota:/afirma/agentes` | Trator | Cadastro exclusivo do administrador da instalação. | Mesmo aceite da #385. |
| `template:scripts/diagnostico.html` | Guia de estilo, marca no topo, painéis de trabalho e botões do wizard | Página local comum a PowerShell e Bash. Modalidade, estimativas, detalhes por verificação, prévia de correções e exportação. Abrir o guia quando disponível. | matheusbragaalmeida aprovou fluxo e layout da #416 em 22/12/2026. |
| `rota:/afirma/engenharia` | Barra de módulos do Trator em GLOBAL, Regra de Negócio e AssineAi | Aba Engenharia após AssineAi em todas as três, somente para administrador habilitado. | matheusbragaalmeida aprovou o desenho da aba única em 19/12/2026 na #346. |
| `template:src/main/resources/templates/paginas/engenharia.html` | Grade e expansão da GLOBAL, FirmaTrator e FirmaTabela | Grade única com filtros e seletor, Visualizar nas evidências e Excluir nos arquivos locais. Expandir justificativa, dependências e validação antes da confirmação. | Em 20/12/2026, matheusbragaalmeida pediu manter o catálogo da #366 junto ao P0 da #369. Conferido no Edge em 390 e 1280 px. |
| `rota:/assineai/convite/{token}` | Convite anterior em `paginas/assinaturas/convite.html` | Reaproveitar o template, estilos, etapas, leitura, marcas, aceite, recusa e confirmação. Restaurar o código por e-mail antes do PDF. | matheusbragaalmeida autorizou prosseguir nesta conversa após a proposta de reaproveitamento e restauração do código. |
| `rota:/assineai/convite` | Entrada sem token do convite anterior | Abrir o mesmo convite com orientação para usar o link completo, sem acesso ao PDF. | Mesmo aceite do fluxo do convite nesta conversa. |
| `rota:/assineai/trator` | Detalhes do AssineAi (`EnvelopeDetalhe.vue` e `transacoes/assinaturas/[detalhe].vue`) e visualizador BPMN da FIRMA | Visualizar expande a linha com detalhes, signatários, documentos, evidências e ações em blocos empilhados na largura visível do Trator. Histórico troca o conteúdo pelo BPMN interativo. Uma linha por vez. O botão superior direito amplia e restaura o diagrama sem perder o contexto. | matheusbragaalmeida aprovou o fluxo após o grill-me e pediu os blocos empilhados. |
| `rota:/afirma/trator` | Detalhes do Trator AssineAi | Visualizar e Editar abrem e recolhem o painel na própria linha. A consulta exibe as colunas cadastrais e os metadados do certificado. A edição permite atualizar nome, sobrenome, e-mail e cadastrar ou substituir o PFX/P12 e sua senha. | Mantenedor pediu o comportamento do AssineAi e autorizou a entrega completa nesta conversa. |
| `template:src/main/resources/templates/paginas/assinaturas/trator-assineai.html` | Trator de assinaturas e Guia de estilo HTML | Implementa o Trator de Assinatura Digital aprovado em `/assineai/trator`, com expansão na linha para Visualizar e Histórico. | Mesmo aceite do fluxo e do layout de `/assineai/trator` nesta conversa. |
| Seletor **Colunas** do Trator | Checklist existente de `FirmaTabela` e guia de estilo | Painel junto à aba, com busca, contagem, lista de caixas alinhadas e rodapé fixo para aplicar. | matheusbragaalmeida aprovou a proposta e pediu refinamento visual do checklist. |
| Filtros do cabeçalho do Trator | Filtros por coluna do WorkWithPlus e seletor Colunas da FIRMA | Menu compacto ancorado ao cabeçalho. Ordenação e fixação lateral vêm primeiro, seguidas de limpar, buscar e escolher valores com clique direto. Filtros salvos ficam recolhidos. Use a superfície, a borda e as linhas do seletor Colunas. O indicador pequeno fica no lado direito do cabeçalho. No AssineAi, data e hora em linhas distintas e atalhos de período. | matheusbragaalmeida confirmou data e hora na grade e forneceu o print filtro_de_titulo.png como referência visual. |
| `template:src/main/resources/templates/fragmentos/organismos/editor-bpmn.html` | Editor BPMN e botões do diálogo existente | Visualizar e Editar expandem a linha diretamente no BPMN de + Assinatura. Visualizar identifica a versão vigente e Editar indica o rascunho. O seletor Objetos BPMN agrupa as variantes disponíveis e Inserir inicia o posicionamento. Duplo clique ou Ver vínculos abre o diálogo à direita, na parte inferior em tela estreita. Recolher devolve o foco ao comando. | Painel direito e separação entre Visualizar e Editar aprovados na conversa e decisão 1 da #467. |
| `template:src/main/resources/templates/paginas/regras-de-negocio/codigo.html` | Monaco, botões do Trator e navegação da FIRMA | Explorador à esquerda, código somente leitura no centro, contexto à direita. Painéis recolhíveis. | Mantenedor aprovou o desenho B na decisão 12 da #467 e o menu na 13. |
| `rota:/afirma/regras-de-negocio` | Trator Regras de Negócio e editor BPMN existentes | Aba **Regra de Negócio** imediatamente após **GLOBAL**, com checklist de seleção das linhas e seletor Colunas. A barra segue o AssineAi. A grade abre o editor por uma ação de ícone, com rótulo acessível. Salvar rascunho e publicar ficam no editor. A ação de abrir o bpmn-js aparece quando o modelador está configurado. | Mantenedor definiu a posição e autorizou a retomada na conversa da issue #325. |

## Fundamentos visuais

As variáveis abaixo vêm de [assinatura.css](src/main/resources/static/css/assinatura.css). Reaproveite as variáveis e classes do sistema ao compor uma tela.

| Variável | Valor atual | Uso |
| --- | --- | --- |
| `--background` | `#0E2117` | Fundo da tela e de controles |
| `--card` | `#173225` | Painéis e superfície da aba ativa |
| `--secondary` | `#3B2A1A` | Superfícies e detalhes em terra |
| `--border` | `#2E5A3F` | Bordas e divisórias |
| `--foreground` | `#F2F7EC` | Texto principal |
| `--muted-foreground` | `#A9C2AC` | Texto de apoio |
| `--primary` | `#C9FF3D` | Ação principal, foco e aba ativa |
| `--accent` | `#E8792B` | Sombra de destaque e recados de erro |

**Cabeçalho.** A marca abre a página inicial em `/`. Por padrão, exiba apenas a marca **aFIRMA.** no canto superior direito, com texto claro e ponto limão, como na página inicial. Use o próprio fundo da tela. Use `topo topo-marca` e mantenha títulos, descrições, navegação e botões na área de conteúdo. Acrescente itens ao cabeçalho somente a pedido explícito do usuário.

**Tipografia.** Use Inter para textos e controles. A marca **aFIRMA.** usa Archivo Black, peso 400 e espaçamento de `-.075em`. Na barra do Trator, as abas e os comandos usam texto compacto e de peso alto. Apoio e metadados usam o tom secundário.

**Superfícies e controles.** Campos e painéis usam contornos verdes. Botões principais seguem o botão **ENTRAR** da porteira. Use fundo e borda limão, texto verde escuro, cantos retos e sombra laranja de 5 px na horizontal e na vertical. Ao passar o mouse, desloque o botão 2 px para cima e para a esquerda e amplie a sombra para 7 px. Os valores compartilhados ficam em `/css/acoes-firma.css`. No guia HTML, **Mostrar recado** é a demonstração desse botão principal.

O CSS já define as sombras sólidas e deslocadas `--hard-shadow` e `--electric-shadow`. A segunda usa laranja, como nos recados. Preserve o foco visível ao navegar por teclado.

**Espaçamento de botões.** Separe botões dos campos, textos e outros controles. Use `gap` em grupos de ações e deixe pelo menos 16 px entre campos e uma ação que fica abaixo deles. Confira o espaçamento em telas estreitas e largas.

**Wizards.** Reaproveite a barra do wizard de assinatura com etapas numeradas, `aria-current="step"` e ações Voltar e Avançar nas extremidades. Revele cada etapa abaixo da anterior e role até a etapa ativa. Preserve os painéis já abertos ao avançar ou voltar.

**Senhas.** Todo campo de senha começa oculto e inclui o botão de olho, inclusive quando a senha vem de um serviço externo. Use `.entrada-senha`, `.botao-olho` e `/js/visibilidade-senha.js`. Associe o botão ao campo com `aria-controls`, forneça um rótulo acessível e reflita o estado em `aria-pressed`. Confira se o botão alterna a visibilidade pelo teclado no [guia de estilo HTML](src/main/resources/static/guia-de-estilo.html).

**Seletores.** Reaproveite o `select.seletor-posicionamento` do passo Campos do [wizard de assinatura](src/main/resources/templates/paginas/assinaturas/preparar-assinaturas.html) com os estilos de [envelopes.css](src/main/resources/static/css/envelopes.css). Associe o rótulo ao campo. Alinhe o texto ao início do campo e ao centro na vertical, com altura e tipografia iguais às dos campos vizinhos. Preserve o seletor nativo nos navegadores sem `base-select`. O hook e o CI identificam novos `select` sem a classe nos templates, fragmentos e HTML estático. Confira manualmente controles criados por JavaScript e o CSS efetivamente carregado.

## Estrutura das tabelas

Monte cada tabela com [`FirmaTrator.montar`](src/main/resources/static/js/trator-firma.js), que usa [`FirmaTabela`](src/main/resources/static/js/tabela-core.js). O módulo declara suas colunas, ações, fonte de dados e recursos específicos. Veja o [manual do Trator](TRATOR.md).

| Área | Padrão do Trator |
| --- | --- |
| Barra de comandos | Navegação e ações ficam na mesma faixa, com abas curvas e sobrepostas. No Trator de assinaturas, a marca **aFIRMA.** abre a página inicial. Seguem as abas **GLOBAL**, **Regra de Negócio**, **AssineAi**, **Agentes** e **Engenharia**, conforme as permissões. |
| Cabeçalhos e linhas | Filtros e ordenação pertencem ao cabeçalho. Seleção, ações por linha, largura e ordem das colunas seguem os controles compartilhados. |
| Barra inferior | Reúne a paginação e a quantidade de registros. Em [cada nova aba](TRATOR.md#rodapé-de-uma-nova-aba), o título clicável alterna a largura sem mudar de texto. A ação de criação ocupa a direita do rodapé, como **Nova Assinatura**, **Nova Regra** e **Novo agente**. O [Trator AssineAi no Guia de Estilo](src/main/resources/static/guia-de-estilo.html#guia-trator-assineai) demonstra a estrutura completa. A referência usa a linguagem **ÁREA**, **TERRENO** e **Sementes**. |

Os comandos se reorganizam conforme a largura disponível. A tabela pode rolar na horizontal para acomodar colunas. Em telas estreitas, mantenha campos e ações acessíveis e respeite a preferência por movimento reduzido.

## Estados e recados

- **Ações por linha.** Use `FirmaTabela.botaoAcao` para os botões e `FirmaTrator.preencherAcoes` para a célula. Use a largura padrão do Trator (176 px) com dois ou quatro botões. Para detalhes abaixo da linha, use `FirmaTrator.criarExpansao` e forneça o conteúdo do módulo. O Guia de Estilo usa esses mesmos componentes.

- **Acesso.** O Trator carrega os registros com a sessão por passkey. A ação **Sair** encerra a sessão. Na GLOBAL, `acesso-compartilhado.js` insere o botão `.acao` no grupo de comandos do Trator e volta à entrada. Na #293, foco e Enter foram conferidos a 390 e 1280 px com sessão simulada.
- **Espera.** O Trator identifica o carregamento com mensagens como “Carregando registros...” na área da tabela e “Carregando documentos e histórico...” no painel de detalhes.
- **Montagem do Trator.** Nos Tratores GLOBAL e de Assinatura Digital, mantenha as abas acessíveis. Aguarde as fontes da grade e, quando a espera for perceptível, exiba o trator animado do wizard junto de linhas de carregamento na área da tabela. O Guia de Estilo demonstra o estado.
- **Recados.** Use [`mensagens-firma.js`](src/main/resources/static/js/mensagens-firma.js) e [`mensagens-firma.css`](src/main/resources/static/css/mensagens-firma.css). O recado aparece acima e à direita do centro, com sombra laranja e botão de fechar acessível. Informe o que aconteceu em texto. Mantenha documentos, resultados estruturados e resumos em suas áreas.
- **Integração.** Use `data-firma-mensagem` para exibir o texto de um estado existente ou `FirmaMensagens.mostrar(texto, {id, tipo, duracao})` para um recado direto. `duracao: 0` mantém o recado até fechar. Uma atualização da tabela preserva o fechamento feito pelo usuário.

## Onde conferir no código

- [Template do Trator de assinaturas](src/main/resources/templates/paginas/assinaturas/trator-assineai.html) e [montagem da tela](src/main/resources/static/js/trator-assineai.js).
- [Estilos da barra e das abas](src/main/resources/static/css/trator-firma.css), [estilos compartilhados da tabela](src/main/resources/static/css/tabela-core.css) e [estilos da tela de documentos](src/main/resources/static/css/documentos-assinatura.css).
