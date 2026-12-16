(() => {
  const registros = document.getElementById('registros-global').content;
  const dados = [...registros.querySelectorAll('[data-id]')].map(linha => ({ ...linha.dataset }));

  const colunas = [
    { id: 'nome', nome: 'Nome' },
    { id: 'sobrenome', nome: 'Sobrenome' },
    { id: 'email', nome: 'E-mail' },
    { id: 'usuario', nome: 'Usuário' }
  ];
  const endereco = '/api/global/certificado';
  const modeloDetalhes = document.getElementById('detalhes-global');
  const expansao = FirmaTrator.criarExpansao();
  let aberto;

  function fechar() {
    if (!aberto) return;
    expansao.fechar();
    aberto = null;
  }

  async function alternar(botao, instancia, registro, editar) {
    const recolher = aberto?.botao === botao;
    fechar();
    if (recolher) return;
    const painel = modeloDetalhes.content.firstElementChild.cloneNode(true);
    const sinal = expansao.abrir(botao, painel);
    aberto = { botao };

    const cadastro = painel.querySelector('.global-cadastro');
    const formulario = painel.querySelector('form');
    const estado = painel.querySelector('.assineai-situacao');
    const vencido = formulario.querySelector('#global-certificado-vencido');
    let permissaoAlterada = false;
    vencido.addEventListener('change', () => permissaoAlterada = true);
    const mostrarCadastro = dados => {
      cadastro.replaceChildren();
      for (const coluna of colunas) {
        const campo = formulario.elements.namedItem(coluna.id);
        if (editar && campo) {
          campo.value = dados[coluna.id] ?? '';
          continue;
        }
        const termo = document.createElement('dt');
        const valor = document.createElement('dd');
        termo.textContent = coluna.nome;
        valor.textContent = dados[coluna.id] || 'Não informado';
        cadastro.append(termo, valor);
      }
    };
    mostrarCadastro(registro);
    if (editar) {
      painel.querySelectorAll('[data-global-edicao]').forEach(bloco => bloco.hidden = false);
      FirmaVisibilidadeSenha.inicializar(formulario);
      const salvar = formulario.querySelector('[type="submit"]');
      const retorno = formulario.querySelector('[data-global-retorno]');
      formulario.addEventListener('submit', async evento => {
        evento.preventDefault();
        salvar.disabled = true;
        retorno.textContent = 'Salvando…';
        try {
          const campos = new FormData(formulario);
          if (permissaoAlterada || campos.get('certificado').name) {
            campos.set('permitirVencido', String(vencido.checked));
          }
          const dados = await instancia.requisitar('/api/global/cadastro', {
            method: 'POST',
            body: campos
          });
          const reabrir = aberto?.botao === botao;
          Object.assign(registro, dados);
          instancia.definirDados(instancia.estado.todos);
          const botaoEditar = instancia.raiz.querySelector('[data-global-editar]');
          if (reabrir && botaoEditar) {
            alternar(botaoEditar, instancia, registro, true);
            instancia.raiz.querySelector('[data-global-retorno]').textContent = 'Cadastro salvo.';
          }
        } catch (erro) {
          retorno.textContent = erro.message;
        } finally {
          salvar.disabled = false;
        }
      });
    } else {
      formulario.addEventListener('submit', evento => evento.preventDefault());
    }
    const mostrar = dados => {
      if (!permissaoAlterada) vencido.checked = Boolean(dados?.permitirVencido);
      const expirado = dados && new Date(dados.validoAte) < new Date() ? ' · Vencido' : '';
      estado.textContent = dados
        ? `${dados.titular}. Validade: ${new Date(dados.validoAte).toLocaleDateString('pt-BR')}${expirado}.`
        : 'Nenhum certificado cadastrado.';
    };
    try {
      mostrar(await instancia.requisitar(endereco, { signal: sinal }));
    } catch (erro) {
      if (!sinal.aborted) estado.textContent = erro.message;
    }
  }

  FirmaTrator.montar({
    elemento: '#tabela-global',
    rotulo: 'Registros da GLOBAL',
    storageId: 'firma-global',
    persistirFiltrosAtivos: true,
    dados,
    colunas,
    recursos: { detalhes: false },
    antesDeRenderizarLinhas: fechar,
    renderAcoes(registro, celula, estado, desenhar, api, instancia) {
      const visualizar = FirmaTabela.botaoAcao('visualizar', 'Visualizar cadastro GLOBAL',
        () => alternar(visualizar, instancia, registro, false));
      const editar = FirmaTabela.botaoAcao('editar', 'Editar cadastro GLOBAL',
        () => alternar(editar, instancia, registro, true));
      editar.dataset.globalEditar = '';
      FirmaTrator.preencherAcoes(celula, expansao.preparar(visualizar), expansao.preparar(editar));
    },
    templates: { comandos: '#comandos-global', rodape: '#rodape-global' }
  });
  FirmaTrator.configurarLargura(document.getElementById('pagina-global'),
    document.getElementById('alternar-largura'), 'firma-global-largura');
})();
