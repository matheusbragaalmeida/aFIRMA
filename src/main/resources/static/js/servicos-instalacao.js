function montarServicos(nomes, vincular, reiniciarChatwoot) {
  const raiz = document.getElementById('servicos-guia');
  const etapasPorId = new Map();
  const expansao = FirmaTrator.criarExpansao();
  const origens = { DOCKER: 'Docker', LOCAL: 'Local autorizado', EXTERNO: 'Externo', DEPOIS: 'Configurar depois' };
  const estados = { PRONTO: 'Pronto', DISPENSADO: 'Adiado', ACESSIVEL: 'Servidor acessível', BLOQUEADO: 'A confirmar' };
  const escolhidos = new Map();
  const salvos = new Map();
  const bloqueados = new Set();
  let ids = [];
  let comSenha = [];
  const modo = id => escolhidos.get(id)?.modo || salvos.get(id)?.origem
    || (salvos.get(id)?.estado === 'DISPENSADO' ? 'DEPOIS' : 'DOCKER');
  const tabela = FirmaTrator.montar({
    elemento: '#servicos-guia', rotulo: 'Serviços da instalação', storageId: 'instalacao-servicos',
    colunas: [{ id: 'nome', nome: 'Serviço' }, { id: 'origem', nome: 'Origem' }, { id: 'estado', nome: 'Estado' }],
    recursos: { selecao: false, edicao: false, detalhes: false, filtrosSalvos: false,
      selecionarColunas: false, filtrosHeader: false, ordenacao: false, reordenacao: false,
      redimensionamento: false, persistencia: false },
    slots: { rodape: document.getElementById('limpeza-ambiente') },
    textos: { pagina: ({ total }) => total + ' serviços', busca: 'Buscar serviço' },
    renderCelula(item, id, celula) {
      celula.textContent = item[id];
      const etapa = etapasPorId.get(item.id);
      if (id === 'estado' && etapa?.motivo && (bloqueados.has(item.id) || etapa.estado === 'PENDENTE')) {
        const aviso = document.createElement('small');
        aviso.className = 'motivo-servico';
        aviso.textContent = etapa.motivo;
        celula.append(aviso);
      }
      if (id === 'nome' && etapa && etapa.estado !== 'DISPENSADO') {
        const url = etapa.origem === 'EXTERNO' ? etapa.identificador : !etapa.origem ? raiz.dataset[item.id] : null;
        if (url && (bloqueados.has(item.id) || salvos.has(item.id))) {
          const link = document.createElement('a');
          link.href = url;
          link.target = '_blank';
          link.rel = 'noopener noreferrer';
          link.textContent = 'Abrir ' + item.nome;
          celula.append(link);
        }
      }
      celula.dataset.rotulo = { nome: "Serviço", origem: "Origem", estado: "Estado" }[id];
    },
    larguraAcoes: 205, antesDeRenderizarLinhas: expansao.fechar,
    renderAcoes({ id }, celula) {
      const botao = document.createElement('button');
      botao.type = 'button';
      botao.className = 'botao-carteira';
      botao.textContent = 'Configurar';
      botao.setAttribute('aria-label', 'Configurar ' + nomes[id]);
      if (salvos.has(id)) return;
      botao.onclick = () => configurar(id, botao);
      const acoes = [expansao.preparar(botao)];
      function adicionar(texto, executar) {
        const acao = document.createElement('button');
        acao.type = 'button';
        acao.className = 'botao-carteira';
        acao.textContent = texto;
        acao.setAttribute('aria-label', texto + ' · ' + nomes[id]);
        acao.onclick = () => { expansao.fechar(); executar(); };
        acoes.push(acao);
      }
      if (bloqueados.has(id) && comSenha.includes(id) && modo(id) === 'DOCKER') {
        adicionar('Vincular conta', () => vincular(id));
        if (id === 'chatwoot' && raiz.dataset.reinicioChatwoot === 'true')
          adicionar('Excluir dados locais', reiniciarChatwoot);
      }
      FirmaTrator.preencherAcoes(celula, ...acoes);
    }
  });

  function atualizar() {
    tabela.definirDados(ids.map(id => ({
      id, nome: nomes[id], origem: origens[modo(id)],
      estado: bloqueados.has(id) ? estados.BLOQUEADO : estados[salvos.get(id)?.estado] || (modo(id) === 'DEPOIS' ? 'Adiado'
        : escolhidos.has(id) ? 'Servidor acessível' : 'Pendente')
    })));
  }

  function configurar(id, botao) {
    if (botao.getAttribute('aria-expanded') === 'true') return expansao.fechar();
    const painel = document.querySelector('#configurar-servico').content.firstElementChild.cloneNode(true);
    painel.id = 'origem-' + id;
    const signal = expansao.abrir(botao, painel);
    const seletor = painel.querySelector('select');
    const [url, aceite] = painel.querySelectorAll('input');
    const [testar, salvar, cancelar] = painel.querySelectorAll('button');
    const aviso = painel.querySelector('p');
    seletor.value = modo(id);
    url.value = escolhidos.get(id)?.endereco || '';
    let versao = 0;
    function atualizarTeste() {
      versao++;
      const externo = seletor.value === 'EXTERNO';
      let dominio = '';
      if (externo && /^https:\/\/[a-z0-9.-]+\.[a-z]{2,}(:[0-9]+)?\/?$/i.test(url.value)) {
        try { dominio = new URL(url.value).origin; } catch { /* Domínio incompleto. */ }
      }
      url.disabled = url.parentElement.hidden = !externo;
      aceite.parentElement.hidden = !dominio;
      painel.querySelector('span').textContent = 'Autorizo testar ' + dominio + ' e usar esse destino para ' + nomes[id]
        + (id === 'maily' ? ', incluindo o conteúdo das prévias de e-mail.' : '.');
      testar.hidden = seletor.value === 'DEPOIS';
      testar.disabled = externo && (!dominio || !aceite.checked);
      salvar.disabled = !testar.hidden;
      aviso.textContent = testar.hidden ? 'Nenhuma conta será criada.'
        : externo && !dominio ? 'Informe somente o domínio HTTPS público.'
        : 'O teste não envia senhas nem confirma a conta.';
    }
    function escolha() {
      return { servico: id, modo: seletor.value, endereco: url.disabled ? null : url.value, confirmado: aceite.checked };
    }
    seletor.onchange = url.oninput = () => { aceite.checked = false; atualizarTeste(); };
    aceite.onchange = atualizarTeste;
    testar.onclick = async () => {
      const atual = ++versao;
      testar.disabled = salvar.disabled = true;
      aviso.textContent = 'Testando conexão…';
      try {
        const resposta = await fetch('/api/instalacao/destino', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(escolha()), signal
        });
        if (signal.aborted || atual !== versao) return;
        if (resposta.status !== 204) throw new Error();
        salvar.disabled = false;
        aviso.textContent = 'Servidor acessível. O teste não confirma a conta.';
      } catch {
        if (atual === versao) aviso.textContent = 'Confira a autorização e a disponibilidade do servidor.';
      } finally {
        if (atual === versao) testar.disabled = false;
      }
    };
    salvar.onclick = () => { escolhidos.set(id, escolha()); bloqueados.delete(id); atualizar(); };
    cancelar.onclick = () => { expansao.fechar(); botao.focus(); };
    atualizarTeste();
    seletor.focus();
  }

  return {
    apresentar(etapas, catalogo) {
      ids = catalogo.map(servico => servico.id);
      comSenha = catalogo.filter(servico => servico.senhaPadrao).map(servico => servico.id);
      for (const servico of catalogo) nomes[servico.id] = servico.nome;
      etapasPorId.clear();
      salvos.clear();
      bloqueados.clear();
      for (const e of etapas) {
        etapasPorId.set(e.servico, e);
        if (e.estado === 'BLOQUEADO') bloqueados.add(e.servico);
        if (['PRONTO', 'DISPENSADO', 'ACESSIVEL'].includes(e.estado)) {
          if (e.servico === 'n8n' && !e.origem && e.estado === 'PRONTO') {
            e.origem = e.identificador === 'LOCAL' ? 'DOCKER' : 'EXTERNO';
          }
          salvos.set(e.servico, e);
          escolhidos.delete(e.servico);
        }
      }
      atualizar();
    },
    validar() {
      const aviso = document.querySelector('#servicos-guia .origem-servico p');
      if (!aviso) return true;
      aviso.textContent = 'Salve ou cancele a escolha antes de avançar.';
      aviso.scrollIntoView({ block: 'center' });
      return false;
    },
    contasLocais: () => comSenha
      .filter(id => !salvos.has(id) && modo(id) === 'DOCKER').map(id => nomes[id]),
    docker: id => modo(id) === 'DOCKER',
    escolhas: () => ids.filter(id => !salvos.has(id)).map(id => escolhidos.get(id) || { servico: id, modo: modo(id) })
  };
}
