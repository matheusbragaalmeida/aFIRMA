# Atomic Design da FIRMA

Este documento define como organizar e compor o frontend da FIRMA com Thymeleaf, CSS e JavaScript. Aplica-se a todo o frontend. A reorganização será feita por módulos, preservando os fluxos existentes em cada etapa.

Use o [catálogo de componentes](DESIGN.md#catálogo-de-componentes) para escolher a implementação e o [guia](src/main/resources/static/guia-de-estilo.html#controles) para conferir o resultado, [TRATOR.md](TRATOR.md) para o contrato das tabelas e [PRD.md](PRD.md) para o comportamento do produto.

## Camadas

| Camada | Responsabilidade | Exemplo na FIRMA |
| --- | --- | --- |
| Átomo | Controle ou elemento visual que cumpre uma função básica. | Botão principal `.botao-navegacao-wizard`, rótulo, campo, ícone ou indicador de estado. |
| Molécula | Conjunto pequeno de elementos que cumpre uma tarefa. | Campo de busca com botão ou controle de paginação com seletor de quantidade. |
| Organismo | Seção da interface com controles e estados coordenados. | Barra de comandos do Trator, rodapé de acesso, diálogo de histórico ou tabela compartilhada. |
| Template | Estrutura de página com regiões que recebem conteúdo e configurações. | Estrutura do Trator com espaços para comandos, abas, tabela e rodapé. |
| Página | Tela concreta que liga rota, dados, eventos e regras da tarefa à estrutura compartilhada. | Trator de Assinatura, Regras de Negócio ou wizard de **+ Assinatura**. |

As camadas classificam responsabilidades. Um átomo pode ser um elemento HTML com uma classe compartilhada. Crie um fragmento quando houver marcação ou comportamento que valha a pena centralizar. Cores, fontes e espaçamentos são fundamentos visuais definidos no CSS e documentados em `DESIGN.md`.

## Antes de escrever HTML, CSS ou JavaScript

1. Procure a peça no catálogo, nos fragmentos e na montagem por JavaScript. Confira o elemento real e o CSS carregado pela página de referência. Uma classe pode depender do contêiner.
2. Antes do código, apresente no chat a função, a peça, o contêiner, os arquivos de CSS e JavaScript, a referência real e os estados a conferir. Agrupe controles idênticos.
3. Mudou só o rótulo, dado, opção ou ação? Mantenha a peça e passe os valores. Mudou a composição? Combine átomos e moléculas existentes. Se faltar um estado, proponha a menor variante no componente compartilhado. Registre no catálogo e demonstre no guia quando implementada.
4. Compare o resultado ao original, inclusive controles criados após carregar dados. Confira altura, tipografia, cor, borda, sombra, espaçamento, foco e comportamento desabilitado. Uma nova classe local para reproduzir um controle compartilhado é sinal de duplicação.

### Rodapé das abas do Trator

Use o [rodapé do AssineAi](TRATOR.md#rodapé-de-uma-nova-aba) no slot `rodape`. Combine o botão `.titulo-trator-largura` dentro de `.titulo-trator` com a ação `.acao.acao-criacao-rodape` à direita quando houver criação. Reutilize `documentos-assinatura.css`, `tabela-core.css` e `FirmaTrator.configurarLargura` com o título fixo. Confira foco, alternância e persistência da largura e a posição da ação em tela estreita.

### Mapa de reuso do formulário do guia

No [formulário de controles](src/main/resources/static/guia-de-estilo.html#controles), confira as peças em `#exemplo-controles`. Os caminhos abaixo partem de [static](src/main/resources/static). O [catálogo](DESIGN.md#catálogo-de-componentes) reúne os demais exemplos.

| Função e referência | Peça e dependências | Estados a conferir |
| --- | --- | --- |
| Escolher o campo, `#exemplo-campo` | `.campo`, rótulo associado e `select.seletor-posicionamento` em `css/assinatura.css` e `css/envelopes.css`. O navegador controla a seleção. | Tab dá foco. Enter abre, setas navegam e Enter confirma. Preserve o seletor nativo sem `base-select`. |
| Revelar a senha, `#exemplo-senha` | `.entrada-senha` e `.botao-olho` em `css/assinatura.css`. `js/visibilidade-senha.js` liga `aria-controls` ao campo e insere o ícone. | Inicia oculta. O botão alterna tipo, nome acessível e `aria-pressed`. |
| Mostrar recado | `.botao-navegacao-wizard` em `css/assinatura.css`. `js/guia-de-estilo.js` chama `FirmaMensagens.mostrar` de `js/mensagens-firma.js` com `css/mensagens-firma.css`. | Passe o mouse, compare a sombra e confira o foco com Tab. Enter mostra a opção confirmada em um recado com `role="status"`. |
| Restaurar | `button.botao-carteira[type=reset]` em `css/assinatura.css`. O evento de restauração também aciona `js/visibilidade-senha.js`. | Volta a Assinatura, oculta a senha e fecha o recado. |
| Simular erro, `#guia-simular-erro` | `.botao-carteira` e `FirmaMensagens.mostrar` com `tipo: 'erro'`. | O alerta substitui o recado. Confira a quebra do nome longo e o acesso a Fechar mensagem. |

### Outros exemplos interativos

Compare o [guia](src/main/resources/static/guia-de-estilo.html#fluxos) com o consumidor indicado no [catálogo](DESIGN.md#catálogo-de-componentes) em largura estreita e larga. [guia-de-estilo.js](src/main/resources/static/js/guia-de-estilo.js) usa dados fictícios.

- **Renomear documento** em `#guia-dialogo` usa `dialog.janela-preparacao` e `form[method=dialog]`. O foco vai ao campo. Salvar recusa nome vazio ou só com espaços. Cancelar usa `formnovalidate`. Esc descarta a edição. Reabra para conferir o último nome salvo na página.
- **Voltar** em `#exemplo-wizard` começa desabilitado. Avançar ativa o próximo indicador com `aria-current="step"` e leva o foco ao título. Voltar mantém as etapas reveladas.
- **Simular carregamento** em `#guia-carregamento` desabilita o botão durante `FirmaTrator.mostrarCarregamento`. A animação usa `FirmaMensagens.criarAnimacao`. Confira o retorno à tabela pronta.
- **Visualizar** em `#guia-acoes-trator` usa `FirmaTrator.criarExpansao`. Com Tab e Enter, abra e recolha uma linha. Confira a troca de painel ao acionar outra linha.

Na entrega, confronte este mapa com o DOM após a montagem e as folhas de estilo carregadas. Indique reuso, diferenças e estados sem conferência, inclusive em largura estreita. Para tela nova ou redesenho, siga a [aprovação de telas](DESIGN.md#aprovação-de-telas). Ajustes pontuais já especificados preservam o fluxo existente.

## Como classificar

1. A peça é a tela aberta por uma rota e integra dados e ações específicos? É uma **página**.
2. Define a estrutura da tela e recebe o conteúdo das regiões? É um **template**.
3. Forma uma seção reconhecível e coordena vários controles ou estados? É um **organismo**.
4. Reúne controles para realizar uma única tarefa? É uma **molécula**.
5. Representa um elemento básico usado em outras composições? É um **átomo**.

Em caso de dúvida, classifique pela tarefa da peça. Um campo de busca continua sendo molécula quando tem validação. A seção que combina busca, abas e comandos é organismo. Um arquivo em `templates/` ou um elemento HTML `<template>` pode exercer qualquer papel, conforme o que contém.

## Organização de destino

| Conteúdo | Local |
| --- | --- |
| Átomos compartilhados em Thymeleaf | `src/main/resources/templates/fragmentos/atomos/` |
| Moléculas compartilhadas em Thymeleaf | `src/main/resources/templates/fragmentos/moleculas/` |
| Organismos compartilhados em Thymeleaf | `src/main/resources/templates/fragmentos/organismos/` |
| Estruturas compartilhadas de página em Thymeleaf | `src/main/resources/templates/fragmentos/modelos/` |
| Páginas Thymeleaf | `src/main/resources/templates/paginas/<modulo>/`, identificadas pela tela |
| JavaScript e CSS da tela | `src/main/resources/static/js/` e `src/main/resources/static/css/`, identificados pela tela ou módulo |

Use nomes em português e arquivos em minúsculas com hífens. Ao mover uma página ou fragmento, atualize os controladores, consumidores e testes no mesmo passo. As URLs públicas continuam apontando para as mesmas telas.

O editor de e-mail em `frontend/email/` também segue as responsabilidades das camadas. Seus componentes React permanecem no projeto do editor e são organizados por camada conforme forem compartilhados. A página Thymeleaf que hospeda o editor integra o componente ao fluxo da tela.

## Composição e responsabilidades

- A página compõe templates, organismos, moléculas e átomos. Um template compõe seções e elementos menores. Organismos podem combinar outros organismos independentes, moléculas e átomos. Moléculas usam átomos. Evite ciclos e dependências de peças compartilhadas em páginas concretas.
- Declare parâmetros nos fragmentos Thymeleaf e passe dados ou use slots na composição. No JavaScript, receba o elemento de destino, a configuração e os callbacks necessários. Identificadores e seletores de uma tela pertencem à montagem daquela tela.
- Átomos podem representar estados básicos, como foco e desabilitado. Moléculas cuidam da interação da sua tarefa. Organismos podem coordenar seleção, paginação, diálogos e ordenação por interfaces compartilhadas.
- O controlador Java e o script da página ligam autenticação, endpoints e operações do domínio. Um componente compartilhado pode invocar um carregador fornecido pela página. O carregamento remoto de `FirmaTabela` segue o contrato de [TRATOR.md](TRATOR.md).
- Reuse as variáveis e classes de [DESIGN.md](DESIGN.md). Aplique variantes com classes e atributos de estado. Mantenha o estilo restrito ao componente e preserve foco, rótulos e mensagens de estado.
- Trate integrações como o editor BPMN e o editor de e-mail como organismos na interface. A página fornece o documento, as permissões e as ações de salvar ou publicar.

### Exemplo no Trator

**Regras de Negócio** é uma página. Ela usa `FirmaTrator.montar` para fornecer colunas, endpoint e comandos. A montagem compõe a estrutura compartilhada, e `FirmaTabela` fornece o organismo de tabela. **Abrir BPMN** é um botão que dispara uma ação da página. O editor é um organismo que recebe o diagrama e permite sua edição.

Consulte a [página](src/main/resources/templates/paginas/regras-de-negocio/regras-negocio.html), seu [script](src/main/resources/static/js/regras-negocio.js) e a [montagem compartilhada](src/main/resources/static/js/trator-firma.js).

## Checklist de migração

- Identifique as rotas, os componentes compartilhados e os consumidores do módulo.
- Classifique as peças. Reutilize componentes existentes e extraia marcação quando houver um padrão compartilhado.
- Atualize os caminhos dos fragmentos, scripts e estilos junto dos consumidores.
- Confira as telas afetadas com dados reais de teste, vazios e longos. Teste carregamento, falhas, navegação por teclado e tela estreita quando aplicável.
- Siga os avisos de [manutenção](MANUTENCAO.md) antes de verificar os fluxos de acesso e as ações que a tela já oferece. Para tabelas, valide a montagem compartilhada, os filtros, a ordenação, a paginação e os comandos usados pela tela.

Referência metodológica: [Atomic Design, Brad Frost](https://atomicdesign.bradfrost.com/chapter-2/).
