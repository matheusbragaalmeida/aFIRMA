(() => {
  const porId = id => document.getElementById(id);
  const endereco = '/api/regras-negocio';
  const editor = porId('regra-editor');
  const nova = porId('regra-nova');
  const estado = porId('regra-estado');
  const vinculo = porId('regra-vinculo');
  const descricao = porId('regra-etapa-descricao');
  const salvar = porId('regra-salvar');
  const publicar = porId('regra-publicar');
  const painel = porId('regra-painel');
  const abrirPainel = porId('regra-abrir');
  const recado = porId('regra-recado');
  const recursos = porId('regra-recursos');
  const alteracoes = new Map();
  let catalogo;
  let consulta = 0;
  let gravando = false;
  let modelo;
  let regra;
  let etapa;
  let geracao = 0;

  function aviso(texto, erro = false) {
    window.FirmaMensagens.mostrar(texto, { id: 'regras-negocio', tipo: erro ? 'erro' : 'sucesso' });
  }

  async function requisitar(caminho, metodo = 'GET', dados) {
    const resposta = await fetch(endereco + caminho, {
      method: metodo,
      cache: 'no-store',
      ...(dados && { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(dados) })
    });
    const retorno = await resposta.json().catch(() => ({}));
    if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || `Falha na consulta (${resposta.status}).`);
    return retorno;
  }

  function ajustar() {
    modelo?.get('canvas').resized();
  }

  function recolher() {
    consulta++;
    painel.hidden = true;
    abrirPainel.setAttribute('aria-expanded', 'false');
    recursos.replaceChildren();
    recado.textContent = '';
    ajustar();
  }

  function texto(pai, tipo, valor) {
    const item = document.createElement(tipo);
    item.textContent = valor;
    pai.append(item);
    return item;
  }

  function acao(pai, rotulo, executar) {
    const botao = texto(pai, 'button', rotulo);
    botao.className = 'acao';
    botao.type = 'button';
    botao.disabled = gravando;
    botao.addEventListener('click', executar);
    return botao;
  }

  function listar() {
    recursos.replaceChildren();
    const id = etapa.id;
    const disponiveis = catalogo.recursos.filter(r => r.etapas.includes(id));
    const registros = catalogo.registros.filter(v => v.etapa === id);
    const sugestoes = new Set(catalogo.sugestoes?.[id] || []);
    recado.textContent = disponiveis.length ? (catalogo.editar ? 'As alterações entram no rascunho ao salvar.' : 'Consulta de telas.')
      : 'Nenhum recurso disponível para este elemento com seu acesso.';
    const atalhos = document.createElement('div');
    recursos.append(atalhos);
    for (const grupo of ['Telas', 'Dados', 'Código']) {
      const itens = disponiveis.filter(r => r.grupo === grupo);
      if (!itens.length) continue;
      const secao = texto(recursos, 'h4', grupo);
      secao.tabIndex = -1;
      acao(atalhos, grupo, () => secao.focus());
      for (const item of itens) {
        const linha = document.createElement('article');
        linha.tabIndex = -1;
        linha.id = 'recurso-' + item.id;
        recursos.append(linha);
        texto(linha, 'strong', item.nome);
        texto(linha, 'small', item.tipo + ' · v' + item.versao + ' · ' + item.permissao);
        texto(linha, 'small', item.local);
        if (item.tipo === 'Etapa') {
          for (const destino of disponiveis.filter(r => r.nome === item.nome && r.grupo !== grupo)) {
            acao(linha, destino.grupo, () => porId('recurso-' + destino.id).focus());
          }
        }
        if (item.tipo === 'Rota' && item.disponivel) {
          const link = texto(linha, 'a', 'Abrir preparação em outra aba');
          link.href = item.local;
          link.target = '_blank';
          link.rel = 'noopener';
          link.className = 'acao';
        }
      }
    }
    const tituloVinculos = texto(recursos, 'h4', 'Vínculos');
    tituloVinculos.tabIndex = -1;
    acao(atalhos, 'Vínculos', () => tituloVinculos.focus());
    if (!catalogo.editar) texto(recursos, 'p', 'A confirmação exige acesso à Engenharia.');
    if (catalogo.editar) {
      for (const v of catalogo.registros) {
        if (modelo.get('elementRegistry').get(v.etapa)) continue;
        const chave = v.etapa + ':' + v.recurso;
        const removendo = alteracoes.has(chave);
        texto(recursos, 'p', 'Etapa ausente: ' + v.etapa + ' · ' + v.recurso);
        acao(recursos, removendo ? 'Desfazer remoção' : 'Remover vínculo quebrado', () => {
          if (removendo) alteracoes.delete(chave);
          else alteracoes.set(chave, { etapa: v.etapa, recurso: v.recurso, versao: v.versao, confirmar: false });
          listar();
        });
      }
    }
    const candidatos = [...disponiveis];
    for (const v of registros) {
      if (!disponiveis.some(r => r.id === v.recurso))
        candidatos.push({ id: v.recurso, versao: v.versao, nome: v.recurso, tipo: 'Recurso ausente' });
    }
    for (const item of candidatos) {
      const chave = id + ':' + item.id;
      const atual = registros.find(v => v.recurso === item.id);
      const pedido = alteracoes.get(chave);
      const linha = document.createElement('article');
      recursos.append(linha);
      const quebrado = !item.disponivel || (atual && atual.versao !== item.versao);
      const situacao = pedido ? (pedido.confirmar ? 'Confirmação a salvar' : 'Remoção a salvar')
        : quebrado ? 'Quebrado' : atual ? 'Válido' : 'Pendente';
      texto(linha, 'strong', item.nome + ' · ' + situacao);
      texto(linha, 'small', item.tipo + (sugestoes.has(item.id) && !atual ? ' · Sugestão da IA local' : ''));
      if (!catalogo.editar) continue;
      if (atual) texto(linha, 'small', 'Confirmado por #' + atual.autor + ' em ' + new Date(atual.instante).toLocaleString('pt-BR'));
      if (!atual && !item.disponivel) continue;
      const botao = acao(linha, pedido ? 'Desfazer' : atual ? 'Remover vínculo' : 'Confirmar vínculo', () => {
        if (gravando) return;
        if (pedido) alteracoes.delete(chave);
        else alteracoes.set(chave, { etapa: id, recurso: item.id, versao: item.versao, confirmar: !atual });
        listar();
        recursos.querySelector('[data-recurso="' + item.id + '"]')?.focus();
        estado.textContent = alteracoes.size ? 'Vínculos alterados. Salve o rascunho.' : '';
      });
      botao.dataset.recurso = item.id;
    }
  }

  async function exibir(focar = true) {
    if (!etapa) return;
    const pedido = ++consulta;
    painel.hidden = false;
    abrirPainel.setAttribute('aria-expanded', 'true');
    const titulo = porId('regra-elemento');
    titulo.textContent = etapa.businessObject.name || etapa.id;
    if (focar) titulo.focus();
    ajustar();
    recursos.replaceChildren();
    recado.textContent = 'Consultando vínculos...';
    try {
      const dados = catalogo || await requisitar('/' + regra.id + '/catalogo');
      if (pedido !== consulta) return;
      if (dados.revisao !== regra.revisao) throw new Error('A regra mudou. Reabra o editor.');
      catalogo = dados;
      listar();
    } catch (erro) {
      if (pedido === consulta) recado.textContent = erro.message;
    }
  }

  abrirPainel.addEventListener('click', () => exibir());
  porId('regra-recolher').addEventListener('click', () => {
    recolher();
    abrirPainel.focus();
  });

  async function abrir(id) {
    const atual = ++geracao;
    descricao.textContent = '';
    descricao.hidden = true;
    editor.showModal();
    estado.textContent = 'Carregando o diagrama...';
    try {
      const rascunho = await requisitar('/' + id);
      if (atual !== geracao) return;
      regra = rascunho;
      porId('regra-editor-titulo').textContent = regra.nome;
      const instancia = new window.BpmnJS({ container: porId('regra-diagrama') });
      modelo = instancia;
      await instancia.importXML(regra.bpmn);
      if (atual !== geracao) return;
      estado.textContent = '';
      if (window.matchMedia('(max-width: 760px)').matches) instancia.get('palette').close();
      instancia.get('canvas').zoom('fit-viewport');
      instancia.on('selection.changed', ({ newSelection }) => {
        etapa = newSelection[0];
        abrirPainel.disabled = !etapa;
        if (!etapa) recolher();
        else if (!painel.hidden) exibir(false);
        descricao.textContent = (etapa?.businessObject?.documentation || [])
          .map(documento => documento.text).filter(Boolean).join(' ');
        descricao.hidden = !descricao.textContent;
        vinculo.disabled = !etapa?.businessObject?.$instanceOf('bpmn:FlowNode');
        vinculo.value = Array.from(vinculo.options).some(opcao => opcao.value === etapa?.id) ? etapa.id : '';
      });
      instancia.on('element.dblclick', 2000, evento => {
        const alvo = evento.element.labelTarget || evento.element;
        if (alvo === instancia.get('canvas').getRootElement()) return;
        instancia.get('selection').select(alvo);
        exibir();
        return false;
      });
      salvar.disabled = publicar.disabled = false;
      estado.textContent = '';
    } catch (erro) {
      if (atual === geracao) estado.textContent = erro.message;
    }
  }

  vinculo.addEventListener('change', () => {
    if (!etapa || !vinculo.value || etapa.id === vinculo.value) return;
    if (modelo.get('elementRegistry').get(vinculo.value)) {
      estado.textContent = 'Esse vínculo já está em uso no diagrama.';
      vinculo.value = '';
      return;
    }
    if (alteracoes.size) {
      estado.textContent = 'Salve ou desfaça as confirmações antes de trocar a etapa.';
      vinculo.value = etapa.id;
      return;
    }
    modelo.get('modeling').updateProperties(etapa, { id: vinculo.value });
    if (!painel.hidden) exibir(false);
    estado.textContent = '';
  });

  async function gravar(publicacao) {
    const atual = geracao;
    gravando = true;
    salvar.disabled = publicar.disabled = true;
    recursos.querySelectorAll('button').forEach(botao => { botao.disabled = true; });
    try {
      if (publicacao && catalogo?.editar) {
        const falha = catalogo.registros.find(v => !alteracoes.has(v.etapa + ':' + v.recurso)
          && (!modelo.get('elementRegistry').get(v.etapa) || !catalogo.recursos.some(r =>
            r.id === v.recurso && r.versao === v.versao && r.disponivel && r.etapas.includes(v.etapa))));
        if (falha) throw new Error('Vínculo quebrado em ' + falha.etapa + '. Revise os vínculos antes de publicar.');
      }
      const { xml } = await modelo.saveXML({ format: true });
      if (atual !== geracao) return;
      const rascunho = await requisitar('/' + regra.id, 'PUT', { bpmn: xml, revisao: regra.revisao, vinculos: [...alteracoes.values()] });
      if (atual !== geracao) return;
      regra = rascunho;
      alteracoes.clear();
      catalogo = undefined;
      estado.textContent = 'Rascunho salvo.';
      if (publicacao) {
        const resultado = await requisitar('/' + regra.id + '/publicar', 'POST', { revisao: regra.revisao });
        if (atual !== geracao) return;
        estado.textContent = `Versão ${resultado.versao} publicada.`;
      }
      await trator.carregar();
    } catch (erro) {
      if (atual === geracao) estado.textContent = erro.message;
    } finally {
      if (atual === geracao) {
        gravando = salvar.disabled = publicar.disabled = false;
        if (!painel.hidden) exibir(false);
      }
    }
  }

  const trator = FirmaTrator.montar({
    elemento: '#regras-tabela',
    rotulo: 'Trator de Regra de Negócio',
    storageId: 'trator-regras-negocio',
    endpoint: endereco,
    recursos: { buscaIA: false, detalhes: false },
    templates: { comandos: '#regras-comandos', rodape: '#regras-rodape' },
    textos: { vazio: 'Entre na aFIRMA para carregar as regras.' },
    colunas: [
      { id: 'nome', nome: 'REGRA', largura: 300 },
      { id: 'versao', nome: 'VERSÃO PUBLICADA', valor: item => item.versao ?? 'Rascunho' },
      { id: 'publicadoEm', nome: 'PUBLICADA EM', tipo: 'data' },
      { id: 'publicadoPor', nome: 'PUBLICADA POR' }
    ],
    renderAcoes(item, destino) {
      const editar = FirmaTabela.botaoAcao('editar', `Abrir BPMN de ${item.nome}`, () => abrir(item.id));
      editar.setAttribute('aria-haspopup', 'dialog');
      FirmaTrator.preencherAcoes(destino, editar);
      if (porId('regras-tabela').dataset.modelador === 'true') {
        const modelador = document.createElement('a');
        modelador.className = 'icone';
        modelador.textContent = '↗';
        modelador.title = `Editar ${item.nome} no bpmn-js`;
        modelador.setAttribute('aria-label', modelador.title);
        modelador.href = '/integracoes/bpmn/?regra=' + encodeURIComponent(item.id);
        destino.append(modelador);
      }
    },
    toast: aviso
  });

  FirmaTrator.configurarLargura(porId('regras-negocio'), porId('alternar-largura-rdn'),
    'trator-regras-negocio-largura', 'TRATOR DE REGRA DE NEGÓCIO');

  salvar.addEventListener('click', () => gravar(false));
  publicar.addEventListener('click', () => gravar(true));
  editor.addEventListener('close', () => {
    geracao++;
    recolher();
    alteracoes.clear();
    catalogo = undefined;
    gravando = false;
    abrirPainel.disabled = true;
    modelo?.destroy();
    modelo = regra = etapa = undefined;
    vinculo.value = '';
    vinculo.disabled = salvar.disabled = publicar.disabled = true;
  });

  porId('regras-nova').addEventListener('click', () => {
    if (window.acessoFirma.ativa()) nova.showModal();
    else aviso('Entre na aFIRMA para criar uma regra.', true);
  });
  nova.querySelector('form').addEventListener('submit', async evento => {
    evento.preventDefault();
    const formulario = evento.currentTarget;
    const botao = formulario.querySelector('[type="submit"]');
    botao.disabled = true;
    try {
      const dados = await requisitar('', 'POST', { nome: new FormData(formulario).get('nome') });
      formulario.reset();
      nova.close();
      await trator.carregar();
      if (window.acessoFirma.ativa()) await abrir(dados.id);
    } catch (erro) { aviso(erro.message, true); }
    finally { botao.disabled = false; }
  });
  for (const dialogo of [editor, nova]) {
    dialogo.querySelector('[data-fechar]').addEventListener('click', () => dialogo.close());
  }
  document.addEventListener('firma:acesso-conectado', () => trator.carregar());
  document.addEventListener('firma:desconectado', () => {
    editor.close();
    nova.close();
    trator.limparDados();
  });
  if (window.acessoFirma.ativa()) trator.carregar();
})();
