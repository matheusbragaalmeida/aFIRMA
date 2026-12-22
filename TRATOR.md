# Trator daFIRMA

O Trator é a interface compartilhada para trabalhar com registros da FIRMA. Ele reúne navegação, comandos, tabela e rodapé. A rota `/afirma/trator` abre o Trator GLOBAL. A tela usa a estrutura visual do Trator de assinaturas. A identidade visual está em [DESIGN.md](DESIGN.md).

## Como usar

Na página inicial, abra **ENTRAR** e autentique com a passkey cadastrada. A rota `/afirma/trator` mostra o registro cadastral do usuário na GLOBAL. A sessão dura 24 horas.

1. Use os menus dos cabeçalhos para filtrar, ordenar e salvar filtros. Use **Colunas** para escolher o que aparece ou restaurar a configuração.
2. Selecione registros pelos checkboxes e confira a contagem no rodapé. Use **ÁREA** e **Sementes** para navegar e alterar a quantidade de linhas por página.
3. Nas abas com criação, clique no título do rodapé para alternar entre tela inteira, 80% e conteúdo centralizado.

## Como montar

`FirmaTrator.montar(configuração)` retorna uma instância de `FirmaTabela` com a estrutura do Trator. A tela fornece as colunas, os dados, os comandos e as regras de negócio.

Carregue os estilos e scripts antes do código que monta a tabela. Coloque o destino no corpo da página.

```html
<link rel="stylesheet" href="/css/assinatura.css">
<link rel="stylesheet" href="/css/tabela-core.css">
<link rel="stylesheet" href="/css/documentos-assinatura.css">
<link rel="stylesheet" href="/css/trator-firma.css">
<script src="/js/tabela-core.js" defer></script>
<script src="/js/trator-firma.js" defer></script>
<script src="/js/meu-trator.js" defer></script>
<div id="meu-trator"></div>
```

```javascript
// meu-trator.js
const trator = FirmaTrator.montar({
  elemento: '#meu-trator',
  rotulo: 'Registros',
  storageId: 'meu-trator',
  colunas: [{ id: 'nome', nome: 'Nome' }],
  dados: [{ id: 1, nome: 'Primeiro registro' }],
  recursos: { acoes: false }
});
```

Use IDs únicos para as colunas. Os nomes `selecao` e `acoes` são reservados. A seleção usa o `id` de cada registro. Para outra chave, informe `chaveLinha`. Use uma `storageId` própria para cada layout persistido e chame `destruir()` antes de remontar no mesmo destino.

### Dados e ações

| Necessidade | Configuração |
| --- | --- |
| Dados locais | Passe `dados` ou use `definirDados(itens)` para substituir a lista. |
| Consulta remota | Passe `endpoint` e chame `await trator.carregar()`. No modo local, a resposta é um array. Use `carregarDados` para uma consulta própria ou `mapearResposta` para adaptar o retorno. |
| Paginação remota | Use `modo: 'servidor'`. O GET padrão envia `pagina` (a partir de 1), `tamanho`, `ordem` e `filtros`. Retorne `{ itens, total }` com os registros da página e o total após os filtros. |
| Acesso | Forneça cabeçalhos dinâmicos com `credenciais()`. Chame `carregar()` após validar o acesso e `limparDados()` ao desconectar. O servidor aplica a autorização. |
| Ações por linha | Implemente `renderAcoes(item, celula, estado, render, api, instancia)`. Para comandos em lote, use `obterSelecionados()`. |
| Edição | Passe `salvar(item, alteracoes, instancia)`. Marque as colunas somente de leitura com `editavel: false`. |
| Busca | No modo local, use `interpretarBusca` ou `buscaEndpoint`. No modo servidor, implemente `buscarNoServidor` para usar o campo de busca compartilhado. |

### Comandos, abas e rodapé

Informe os seletores dos elementos `<template>` em `templates`. O Trator clona o conteúdo para a instância.

```javascript
templates: {
  comandos: '#tabela-comandos',
  abasFinais: '#tabela-telas',
  rodape: '#tabela-rodape'
}
```

Para conteúdo dinâmico, use `slots` com um nó ou uma função `(destino, instancia)`. Um slot explícito tem precedência sobre o template de mesmo nome.

### Rodapé de uma nova aba

Siga o [AssineAi no guia de estilo](src/main/resources/static/guia-de-estilo.html#guia-trator-assineai). Na barra superior, mantenha a navegação, filtros e colunas. Para criar um registro, coloque a ação à direita do rodapé. Use um link se abrir outra rota ou um botão se abrir um diálogo. O próprio título controla a largura. Não acrescente um botão separado de tela inteira.

```html
<template id="tabela-rodape">
  <h1 class="titulo-trator">
    <button id="largura-registros" type="button" class="titulo-trator-largura">TRATOR <em>REGISTROS</em></button>
  </h1>
  <button id="novo-registro" type="button" class="acao acao-criacao-rodape">Novo registro</button>
</template>
```

Defina `templates.rodape` como `#tabela-rodape`. Depois de montar a grade, associe o botão de criação ao formulário e passe o título fixo como quarto argumento. O primeiro argumento é o elemento principal do fragmento do Trator.

```javascript
FirmaTrator.configurarLargura(document.getElementById('pagina-registros'),
  document.getElementById('largura-registros'), 'firma-registros-largura', 'TRATOR REGISTROS');
```

Confira clique, Enter e Espaço. O título permanece visível enquanto a largura alterna entre tela inteira, 80% e centro. Recarregue a página e confira se a preferência da aba foi mantida. Teste a criação tanto em tela larga quanto estreita.

## Código de referência

- [Montagem do Trator](src/main/resources/static/js/trator-firma.js) e [núcleo da tabela](src/main/resources/static/js/tabela-core.js).
- [Template de referência](src/main/resources/templates/paginas/assinaturas/trator-assineai.html) e [configuração da tela](src/main/resources/static/js/trator-assineai.js).
