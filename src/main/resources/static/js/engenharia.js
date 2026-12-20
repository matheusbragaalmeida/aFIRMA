(() => {
  const inventario = document.getElementById('inventario').content;
  const dados = [...inventario.querySelectorAll('[data-id]')].map(item => ({ ...item.dataset }));
  const modelo = document.getElementById('detalhes-engenharia').content;
  const expansao = FirmaTrator.criarExpansao();

  function visualizar(botao, registro) {
    if (botao.getAttribute('aria-expanded') === 'true') return expansao.fechar();
    const painel = modelo.firstElementChild.cloneNode(true);
    const lista = painel.querySelector('dl');
    for (const [campo, nome] of Object.entries({
      finalidade: 'Finalidade', estado: 'Estado', arquivo: 'Arquivo', ambiente: 'Ambiente', evidencia: 'Evidência',
      impacto: 'Impacto', recuperacao: 'Recuperação'
    })) {
      const termo = document.createElement('dt');
      const valor = document.createElement('dd');
      termo.textContent = nome;
      valor.textContent = registro[campo];
      lista.append(termo, valor);
    }
    const link = painel.querySelector('a');
    link.href += registro.origem.slice(1);
    link.textContent = 'Abrir issue ' + registro.origem;
    const signal = expansao.abrir(botao, painel);
    function fechar() {
      expansao.fechar();
      botao.focus();
    }
    painel.querySelector('button').addEventListener('click', fechar, { signal });
    painel.addEventListener('keydown', evento => {
      if (evento.key === 'Escape') fechar();
    }, { signal });
    link.focus();
  }

  FirmaTrator.montar({
    elemento: '#tabela-engenharia',
    rotulo: 'Inventário de engenharia',
    storageId: 'firma-engenharia',
    dados,
    colunas: [
      { id: 'categoria', nome: 'Categoria' },
      { id: 'origem', nome: 'Origem' },
      { id: 'finalidade', nome: 'Finalidade' },
      { id: 'ambiente', nome: 'Ambiente' },
      { id: 'estado', nome: 'Estado' }
    ],
    textos: {
      pagina: ({ pagina, totalPaginas, total, tamanho }) =>
        `${total} itens · ${pagina}/${totalPaginas} · ${tamanho} por página ▾`,
      vazio: 'Inventário indisponível. Confira a compilação desta versão.',
      semResultados: 'Nenhum item encontrado. Limpe os filtros para ver o inventário.'
    },
    recursos: { selecao: false, edicao: false, detalhes: false, filtrosSalvos: false },
    antesDeRenderizarLinhas: expansao.fechar,
    renderAcoes(registro, celula) {
      const botao = FirmaTabela.botaoAcao('visualizar', 'Visualizar ' + registro.origem,
        () => visualizar(botao, registro));
      FirmaTrator.preencherAcoes(celula, expansao.preparar(botao));
    },
    templates: { comandos: '#comandos-engenharia', rodape: '#rodape-engenharia' }
  });
  document.querySelector('#tabela-engenharia .trator-aba[aria-current="page"]')
    ?.scrollIntoView({ block: 'nearest', inline: 'nearest' });
  FirmaTrator.configurarLargura(document.getElementById('pagina-engenharia'),
    document.getElementById('alternar-largura'), 'firma-engenharia-largura');
})();
