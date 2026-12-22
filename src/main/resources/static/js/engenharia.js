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

  function excluir(botao, registro) {
    if (botao.getAttribute('aria-expanded') === 'true') return expansao.fechar();
    const painel = document.querySelector('#exclusao-engenharia').content.firstElementChild.cloneNode(true);
    const campo = painel.querySelector('textarea');
    const validar = painel.querySelector('[data-validar]');
    const confirmar = painel.querySelector('[data-excluir]');
    const cancelar = painel.querySelector('[data-cancelar]');
    const aviso = painel.querySelector('[role=status]');
    painel.querySelector('[data-caminho]').textContent = registro.arquivo;
    const signal = expansao.abrir(botao, painel);
    let revisao = null;
    function fechar() {
      if (cancelar.disabled) return;
      expansao.fechar();
      botao.focus();
    }
    async function enviar(aplicar) {
      const justificativa = campo.value.trim();
      if (!justificativa) {
        aviso.textContent = 'Informe a justificativa.';
        return campo.focus();
      }
      const pedido = { caminho: registro.arquivo, justificativa, revisao: aplicar ? revisao : null };
      confirmar.disabled = validar.disabled = campo.disabled = true;
      cancelar.disabled = aplicar;
      aviso.textContent = aplicar ? 'Conferindo a versão e excluindo…' : 'Verificando dependências e validações…';
      revisao = null;
      try {
        const resposta = await fetch('/afirma/engenharia/exclusao', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(pedido)
        });
        const resultado = await resposta.json();
        aviso.textContent = resultado.mensagem || 'Não foi possível validar. Atualize a grade.';
        if (resposta.ok && resultado.excluido) return location.reload();
        if (resposta.ok) revisao = resultado.revisao;
      } catch {
        aviso.textContent = 'Conexão interrompida. Confira a grade antes de tentar novamente.';
      } finally {
        cancelar.disabled = validar.disabled = campo.disabled = false;
        confirmar.disabled = !revisao;
        if (!signal.aborted) (revisao ? confirmar : campo).focus();
      }
    }
    campo.addEventListener('input', () => { revisao = null; confirmar.disabled = true; }, { signal });
    validar.addEventListener('click', () => enviar(false), { signal });
    confirmar.addEventListener('click', () => enviar(true), { signal });
    cancelar.addEventListener('click', fechar, { signal });
    painel.addEventListener('keydown', e => { if (e.key === 'Escape') fechar(); }, { signal });
    campo.focus();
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
      if (registro.local) {
        const remover = FirmaTabela.botaoAcao('remover', 'Excluir ' + registro.arquivo,
          () => excluir(remover, registro));
        // A primeira ação só abre a prévia. A confirmação compartilhada fica no botão final.
        remover.classList.remove("destrutivo");
        return FirmaTrator.preencherAcoes(celula, expansao.preparar(remover));
      }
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
