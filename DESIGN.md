# Design da aFIRMA

O Trator GLOBAL, em `/afirma/trator`, usa a estrutura visual do Trator de assinaturas, referência para as tabelas da aFIRMA. As demais telas usam a mesma linguagem visual e organizam o conteúdo de acordo com a tarefa.

O [Guia de estilo HTML](src/main/resources/static/guia-de-estilo.html), em `/guia-de-estilo.html`, reúne exemplos interativos.

## Catálogo de componentes

Siga [Atomic Design](ATOMIC_DESIGN.md). O guia cobre exemplos selecionados. Na ausência de um exemplo, procure a implementação em uso e componha o controle com os mesmos fundamentos. Um módulo legado pode ter exceções. Não as propague.

| Peça | Reuso direto | Onde conferir |
| --- | --- | --- |
| Ação principal de formulário | `.botao-navegacao-wizard` em `assinatura.css` | [Mostrar recado](src/main/resources/static/guia-de-estilo.html#controles) |
| Ação secundária | `.botao-carteira` em `assinatura.css` | Restaurar no guia |
| Voltar no wizard | `.botao-secundario.botao-navegacao-wizard` dentro de `.navegacao-preparacao` | [Navegação](src/main/resources/static/guia-de-estilo.html#fluxos) |
| Campo com rótulo | `.campo` com `label[for]` e controle com `id`. Grade `.campos` em `assinatura.css` | Signatário no guia |
| Lista de opções | `select.seletor-posicionamento` com `envelopes.css` e os fundamentos de `assinatura.css` | Campo no guia e passo Campos do wizard |
| Senha | `.entrada-senha`, `.botao-olho` e `visibilidade-senha.js` | Senha no guia. O fragmento legado `campo-credencial` sozinho não tem o botão de olho |
| Fechar diálogo | [Átomo fechar](src/main/resources/templates/fragmentos/atomos/botao-fechar.html) com `data-firma-fechar` | [Navegação](src/main/resources/templates/fragmentos/organismos/navegacao-firma.html) |
| Ações de linha | `FirmaTabela.botaoAcao` e `FirmaTrator.preencherAcoes` | Ações por linha no guia |
| Tabela e recados | `FirmaTrator.montar` e `FirmaMensagens.mostrar` | [Fluxos e estados](src/main/resources/static/guia-de-estilo.html#fluxos) |

Use o botão da função correspondente. A classe `.acao` depende do contexto do Trator. Para um formulário fora dele, consulte os dois primeiros exemplos. Estilos locais organizam a posição das peças. A aparência e os estados do controle pertencem ao componente compartilhado.

## Aprovação de telas

Ao propor uma tela nova ou um redesenho, localize a tela anterior no código e indique o que será reaproveitado. Se for inédita, indique o componente de referência do guia de estilo. Use `grill-me` para decidir navegação, conteúdo, ações e estados. Apresente o desenho e aguarde o aceite explícito do mantenedor antes de implementá-lo. Confira no navegador se a tela corresponde ao que foi aprovado.

Registre cada alvo aprovado no quadro, com a referência anterior, o acordo de interface e a evidência do aceite. Use `template:` com o caminho completo do HTML e `rota:` com o caminho da página. Para um redesenho no mesmo caminho, registre também o novo acordo. O hook e o CI identificam novos HTMLs de página e rotas Spring declaradas em controladores de tela. A revisão confere redesenhos no mesmo caminho e a fidelidade visual.

| Alvo | Referência anterior | Desenho aprovado | Aceite do mantenedor |
| --- | --- | --- | --- |
| `rota:/assineai/convite/{token}` | Convite anterior em `paginas/assinaturas/convite.html` | Reaproveitar o template, estilos, etapas, leitura, marcas, aceite, recusa e confirmação. Restaurar o código por e-mail antes do PDF. | matheusbragaalmeida autorizou prosseguir nesta conversa após a proposta de reaproveitamento e restauração do código. |
| `rota:/assineai/convite` | Entrada sem token do convite anterior | Abrir o mesmo convite com orientação para usar o link completo, sem acesso ao PDF. | Mesmo aceite do fluxo do convite nesta conversa. |
| `rota:/assineai/trator` | Detalhes do AssineAi (`EnvelopeDetalhe.vue` e `transacoes/assinaturas/[detalhe].vue`) e visualizador BPMN da FIRMA | Visualizar expande a linha com detalhes, signatários, documentos, evidências e ações em blocos empilhados na largura visível do Trator. Histórico troca o conteúdo pelo BPMN interativo. Uma linha por vez. O botão superior direito amplia e restaura o diagrama sem perder o contexto. | matheusbragaalmeida aprovou o fluxo após o grill-me e pediu os blocos empilhados. |
| `rota:/afirma/trator` | Detalhes do Trator AssineAi | Visualizar e Editar abrem e recolhem o painel na própria linha. A consulta exibe as colunas cadastrais e os metadados do certificado. A edição permite atualizar nome, sobrenome, e-mail e cadastrar ou substituir o PFX/P12 e sua senha. | Mantenedor pediu o comportamento do AssineAi e autorizou a entrega completa nesta conversa. |
| `template:src/main/resources/templates/paginas/assinaturas/trator-assineai.html` | Trator de assinaturas e Guia de estilo HTML | Implementa o Trator de Assinatura Digital aprovado em `/assineai/trator`, com expansão na linha para Visualizar e Histórico. | Mesmo aceite do fluxo e do layout de `/assineai/trator` nesta conversa. |
| Seletor **Colunas** do Trator | Checklist existente de `FirmaTabela` e guia de estilo | Painel junto à aba, com busca, contagem, lista de caixas alinhadas e rodapé fixo para aplicar. | matheusbragaalmeida aprovou a proposta e pediu refinamento visual do checklist. |
| Filtros do cabeçalho do Trator | Filtros por coluna do WorkWithPlus e seletor Colunas da FIRMA | Menu compacto ancorado ao cabeçalho. Ordenação e fixação lateral vêm primeiro, seguidas de limpar, buscar e escolher valores com clique direto. Filtros salvos ficam recolhidos. Use a superfície, a borda e as linhas do seletor Colunas. O indicador pequeno fica no lado direito do cabeçalho. No AssineAi, data e hora em linhas distintas e atalhos de período. | matheusbragaalmeida confirmou data e hora na grade e forneceu o print filtro_de_titulo.png como referência visual. |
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
| Barra de comandos | Navegação e ações ficam na mesma faixa, com abas curvas e sobrepostas. A sequência é **aFIRMA.**, **AssineAI**, **Zapiou** e **ADVai**. A marca abre a página inicial. O perfil da empresa tem um link próprio. O Trator de assinaturas reúne ali **+ Assinatura**, **Exportar**, **Importar** e **Colunas**. |
| Cabeçalhos e linhas | Filtros e ordenação pertencem ao cabeçalho. Seleção, ações por linha, largura e ordem das colunas seguem os controles compartilhados. |
| Barra inferior | Reúne a paginação e a quantidade de registros. No AssineAi e no RDN, o título alterna a largura. **Nova Assinatura** e **Nova Regra** ocupam a direita do rodapé com o estilo de ação secundária. O [Trator AssineAi no Guia de Estilo](src/main/resources/static/guia-de-estilo.html#guia-trator-assineai) demonstra a estrutura completa. A referência usa a linguagem **ÁREA**, **TERRENO** e **Sementes**. |

Os comandos se reorganizam conforme a largura disponível. A tabela pode rolar na horizontal para acomodar colunas. Em telas estreitas, mantenha campos e ações acessíveis e respeite a preferência por movimento reduzido.

## Estados e recados

- **Ações por linha.** Use `FirmaTabela.botaoAcao` para os botões e `FirmaTrator.preencherAcoes` para a célula. Use a largura padrão do Trator (176 px) com dois ou quatro botões. Para detalhes abaixo da linha, use `FirmaTrator.criarExpansao` e forneça o conteúdo do módulo. O Guia de Estilo usa esses mesmos componentes.

- **Acesso.** O Trator carrega os registros com a sessão por passkey. A ação **Sair** encerra a sessão.
- **Espera.** O Trator identifica o carregamento com mensagens como “Carregando registros...” na área da tabela e “Carregando documentos e histórico...” no painel de detalhes.
- **Montagem do Trator.** Nos Tratores GLOBAL e de Assinatura Digital, mantenha as abas acessíveis. Aguarde as fontes da grade e, quando a espera for perceptível, exiba o trator animado do wizard junto de linhas de carregamento na área da tabela. O Guia de Estilo demonstra o estado.
- **Recados.** Use [`mensagens-firma.js`](src/main/resources/static/js/mensagens-firma.js) e [`mensagens-firma.css`](src/main/resources/static/css/mensagens-firma.css). O recado aparece acima e à direita do centro, com sombra laranja e botão de fechar acessível. Informe o que aconteceu em texto. Mantenha documentos, resultados estruturados e resumos em suas áreas.
- **Integração.** Use `data-firma-mensagem` para exibir o texto de um estado existente ou `FirmaMensagens.mostrar(texto, {id, tipo, duracao})` para um recado direto. `duracao: 0` mantém o recado até fechar. Uma atualização da tabela preserva o fechamento feito pelo usuário.

## Onde conferir no código

- [Template do Trator de assinaturas](src/main/resources/templates/paginas/assinaturas/documentos-assinatura.html) e [montagem da tela](src/main/resources/static/js/documentos-assinatura.js).
- [Estilos da barra e das abas](src/main/resources/static/css/trator-firma.css), [estilos compartilhados da tabela](src/main/resources/static/css/tabela-core.css) e [estilos da tela de documentos](src/main/resources/static/css/documentos-assinatura.css).
