function montarServicos(progresso, nomes, vincular, excluir, recuperar, salvarOrigem) {
  const raiz = document.getElementById('servicos-guia');
  const etapasPorId = new Map();
  const expansao = FirmaTrator.criarExpansao();
  const origens = { DOCKER: 'Docker', LOCAL: 'Local autorizado', EXTERNO: 'Externo', DEPOIS: 'Configurar depois' };
  const estados = { PRONTO: 'Pronto', DISPENSADO: 'Adiado', ACESSIVEL: 'Servidor acessível', BLOQUEADO: 'A confirmar' };
  const escolhidos = new Map();
  const confirmados = new Set();
  const precisaVinculo = id => comSenha.includes(id) && ['EXTERNO', 'LOCAL'].includes(escolhidos.get(id)?.modo);
  const salvos = new Map();
  const bloqueados = new Set();
  let editavel = false;
  let emInstalacao = false;
  let situacao = {};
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
      if (id === 'estado' && etapa?.estado === 'PENDENTE' && modo(item.id) === 'DOCKER'
          && etapa.motivo?.startsWith('Dados locais excluídos')) {
        progresso.iniciarVerificacao(item.id, celula);
      } else if (id === 'estado' && etapa?.motivo && (bloqueados.has(item.id) || etapa.estado === 'PENDENTE')) {
        const aviso = document.createElement('small');
        aviso.className = 'motivo-servico';
        aviso.textContent = etapa.motivo;
        celula.append(aviso);
      }
      if (id === 'nome' && etapa && etapa.estado !== 'DISPENSADO' && !(item.id === 'mathesar' && modo(item.id) === 'DOCKER')) {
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
      if (id === 'nome' && item.id === 'mathesar' && modo(item.id) === 'DOCKER' && raiz.dataset.mathesar) {
        if (etapa?.estado !== 'PRONTO') {
          const texto = document.createElement('small');
          texto.className = 'motivo-servico';
          texto.textContent = 'A conexão com o PostgreSQL da FIRMA é automática. Conclua o acesso em Senha.';
          celula.append(texto);
        } else {
          const link = document.createElement('a');
          link.href = new URL('/firma/', raiz.dataset.mathesar).href;
          link.target = '_blank';
          link.rel = 'noopener noreferrer';
          link.textContent = 'Abrir PostgreSQL no Mathesar';
          celula.append(link);
        }
      }
      if (id === 'estado' && item.id === 'operaton') {
        if (situacao.operatonIndisponivel) celula.textContent = 'Operaton indisponível';
        const falhas = situacao.pendenciasOperaton || [];
        if (falhas.length) {
          const registros = document.createElement('details');
          const titulo = document.createElement('summary');
          titulo.textContent = 'Comandos em conferência (' + falhas.length + ')';
          registros.append(titulo);
          for (const falha of falhas) {
            const linha = document.createElement('p');
            linha.textContent = 'Versão ' + falha.versao + ' · ' + falha.comando + ' · ' + falha.estado + ' · ' + falha.instancia;
            registros.append(linha);
          }
          celula.append(registros);
        }
      }
      if (id === 'estado') {
        const resumo = document.createElement('small');
        resumo.dataset.progresso = item.id;
        celula.append(resumo);
      }
      celula.dataset.rotulo = { nome: "Serviço", origem: "Origem", estado: "Estado" }[id];
    },
    larguraAcoes: 144, antesDeRenderizarLinhas: expansao.fechar,
    renderAcoes({ id }, celula) {
      const botao = FirmaTabela.botaoAcao('configurar', 'Configurar ' + nomes[id], () => configurar(id, botao));
      const acoes = salvos.has(id) && id !== 'operaton' && !(id === 'n8n' && emInstalacao) ? [] : [expansao.preparar(botao)];
      function adicionar(tipo, texto, executar) {
        const acao = FirmaTabela.botaoAcao(tipo, texto + ' · ' + nomes[id], () => {
          expansao.fechar();
          return executar();
        });
        // A instalação usa confirmação digitada em vez do diálogo genérico do Trator.
        if (tipo === 'remover') acao.classList.replace('destrutivo', 'excluir-local');
        acoes.push(acao);
      }
      if (precisaVinculo(id)) {
        adicionar('vincular', 'Vincular conta', () => vincular(id));
      } else if ((bloqueados.has(id) || id === 'n8n' && emInstalacao && etapasPorId.has(id)) && comSenha.includes(id) && modo(id) === 'DOCKER') {
        adicionar('vincular', 'Vincular conta', () => vincular(id));
        if (id === 'mathesar' && raiz.dataset.recuperar) {
          const redefinir = document.createElement('button');
          redefinir.type = 'button';
          redefinir.className = 'botao-carteira';
          redefinir.textContent = 'Redefinir senha';
          redefinir.onclick = () => { expansao.fechar(); recuperar(); };
          acoes.push(redefinir);
        }
      }
      const permiteExcluir = id === 'chatwoot'
        ? raiz.dataset.reinicioChatwoot === 'true'
        : raiz.dataset.controle === 'true' && ['docuseal', 'mathesar', 'n8n', 'sms', 'whatsapp', 'mailpit'].includes(id);
      if (emInstalacao && permiteExcluir && modo(id) === 'DOCKER' && etapasPorId.has(id)
          && etapasPorId.get(id).estado !== 'DISPENSADO')
        adicionar('remover', 'Excluir dados locais', () => excluir(id));
      for (const acao of acoes) {
        acao.dataset.edicaoServico = '';
        acao.disabled = !editavel;
      }
      FirmaTrator.preencherAcoes(celula, ...acoes);
    }
  });

  function atualizar() {
    tabela.definirDados(ids.map(id => ({
      id, nome: nomes[id], origem: origens[modo(id)],
      estado: precisaVinculo(id) ? (confirmados.has(id) ? 'Pronto' : 'Aguardando vínculo')
        : bloqueados.has(id) ? estados.BLOQUEADO : estados[salvos.get(id)?.estado] || (modo(id) === 'DEPOIS' ? 'Adiado'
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
    url.value = (escolhidos.get(id)?.modo === 'EXTERNO' && escolhidos.get(id).endereco) || (salvos.get(id)?.origem === 'EXTERNO' ? salvos.get(id).identificador : '') || '';
    let local = null;
    let versao = 0;
    function atualizarTeste() {
      local = null;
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
      return { servico: id, modo: seletor.value, endereco: url.disabled ? local : url.value, confirmado: aceite.checked };
    }
    seletor.onchange = url.oninput = () => { aceite.checked = false; atualizarTeste(); };
    aceite.onchange = atualizarTeste;
    testar.onclick = async () => {
      const atual = ++versao;
      testar.disabled = salvar.disabled = true;
      aviso.textContent = 'Testando conexão…';
      try {
        const resposta = await progresso.enviar('Testar conexão', [id], '/api/instalacao/destino', {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(escolha()), signal
        });
        if (signal.aborted || atual !== versao) return;
        if (resposta.status !== 204) {
          const erro = await resposta.json().catch(() => ({}));
          throw new Error(erro.mensagem || 'Confira a autorização e a disponibilidade do servidor.');
        }
        local = resposta.headers.get("X-Destino-Local");
        salvar.disabled = false;
        aviso.textContent = id === 'operaton'
          ? 'Consulta à API concluída. A definição será conferida ao iniciar a regra.'
          : 'Servidor acessível. O teste não confirma a conta.';
      } catch (erro) {
        if (atual === versao) aviso.textContent = erro.message;
      } finally {
        if (atual === versao) testar.disabled = false;
      }
    };
    salvar.onclick = async () => {
      const destino = escolha();
      confirmados.delete(id);
      if ((id === 'operaton' && situacao.cadastro) || (id === 'n8n' && emInstalacao && !['LOCAL', 'EXTERNO'].includes(destino.modo))) {
        for (const campo of painel.querySelectorAll('button, input, select')) campo.disabled = true;
        aviso.textContent = 'Salvando a origem de ' + nomes[id] + '…';
        try {
          await salvarOrigem(destino);
        } catch (erro) {
          for (const campo of painel.querySelectorAll('button, input, select')) campo.disabled = false;
          atualizarTeste();
          aviso.textContent = erro.message;
        }
        return;
      }
      escolhidos.set(id, destino);
      bloqueados.delete(id);
      atualizar();
    };
    cancelar.onclick = () => { expansao.fechar(); botao.focus(); };
    atualizarTeste();
    seletor.focus();
  }

  return {
    permitirEdicao(permitir) {
      editavel = permitir;
      raiz.toggleAttribute('data-somente-leitura', !permitir);
      for (const acao of raiz.querySelectorAll('[data-edicao-servico]')) acao.disabled = !permitir;
    },
    apresentar(etapas, catalogo, emAndamento, dados) {
      situacao = dados;
      emInstalacao = emAndamento;
      ids = catalogo.map(servico => servico.id);
      comSenha = catalogo.filter(servico => servico.senhaPadrao).map(servico => servico.id);
      for (const servico of catalogo) nomes[servico.id] = servico.nome;
      etapasPorId.clear();
      salvos.clear();
      bloqueados.clear();
      for (const e of etapas) {
        if (e.estado !== 'PENDENTE') progresso.limpar(e.servico);
        etapasPorId.set(e.servico, e);
        if (e.estado === 'BLOQUEADO') bloqueados.add(e.servico);
        if (['PRONTO', 'DISPENSADO', 'ACESSIVEL'].includes(e.estado)) {
          if (e.servico === 'n8n' && !e.origem && e.estado === 'PRONTO') {
            e.origem = e.identificador === 'LOCAL' ? 'DOCKER' : 'EXTERNO';
          }
          salvos.set(e.servico, e);
          escolhidos.delete(e.servico);
          confirmados.delete(e.servico);
        }
      }
      atualizar();
    },
    destacar(id, mensagem) {
      const linha = [...raiz.querySelectorAll('tbody tr')].find(tr =>
        tr.querySelector('[data-rotulo="Serviço"]')?.firstChild?.textContent === nomes[id]);
      const estado = linha?.querySelector('[data-rotulo="Estado"]');
      if (!estado) return;
      if (mensagem) {
        const aviso = document.createElement('small');
        aviso.className = 'motivo-servico';
        aviso.textContent = mensagem;
        estado.append(aviso);
      }
      estado.tabIndex = -1;
      estado.focus({ preventScroll: true });
      estado.scrollIntoView({ block: 'center' });
    },
    destinoVinculo: id => precisaVinculo(id) ? escolhidos.get(id) : null,
    async confirmar(id) {
      if (id === 'n8n' && emInstalacao) await salvarOrigem(escolhidos.get(id));
      else confirmados.add(id);
      atualizar();
    },
    expirarVinculos() {
      confirmados.clear();
      atualizar();
    },
    invalidar(id) {
      confirmados.delete(id);
      atualizar();
    },
    validar() {
      const pendente = ids.find(id => precisaVinculo(id) && !confirmados.has(id));
      if (pendente && !document.querySelector('#servicos-guia .origem-servico')) {
        this.destacar(pendente, 'Vincule a conta ou escolha Configurar depois.');
        return false;
      }
      const aviso = document.querySelector('#servicos-guia .origem-servico p');
      if (!aviso) return true;
      aviso.textContent = 'Salve ou cancele a escolha antes de avançar.';
      aviso.scrollIntoView({ block: 'center' });
      return false;
    },
    contasLocais: () => comSenha
      .filter(id => !salvos.has(id) && modo(id) === 'DOCKER'),
    docker: id => modo(id) === 'DOCKER',
    escolhas: () => ids.filter(id => !salvos.has(id)).map(id => escolhidos.get(id) || { servico: id, modo: modo(id) })
  };
}
