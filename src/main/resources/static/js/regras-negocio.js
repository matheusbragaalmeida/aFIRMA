(() => {
  const porId = id => document.getElementById(id);
  const endereco = '/api/regras-negocio';
  const editor = porId('regra-editor');
  const nova = porId('regra-nova');
  const estado = porId('regra-estado');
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
  let alterado = false;
  const retorno = new URLSearchParams(location.search);
  let localizar = retorno.get('regra');
  const expansao = FirmaTrator.criarExpansao();
  const Modelador = window.BpmnJS;
  let aberta;
  let leitor;
  let modelo;
  let observador;

  function carregarLeitor() {
    if (!leitor) leitor = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = '/js/vendor/bpmn-js/bpmn-navigated-viewer.production.min.js';
      script.onload = () => {
        const Visualizador = window.BpmnJS;
        window.BpmnJS = Modelador;
        resolve(Visualizador);
      };
      script.onerror = () => { leitor = null; reject(new Error('Não foi possível carregar o visualizador.')); };
      document.head.append(script);
    });
    return leitor;
  }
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
    painel.close();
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

  function rastrearDados() {
    const identidade = objeto => objeto?.dataObjectRef?.id || objeto?.dataStoreRef?.id || objeto?.id;
    const relacoes = [];
    for (const elemento of modelo.get('elementRegistry').getAll()) {
      if (elemento.labelTarget) continue;
      const atividade = elemento.businessObject;
      for (const entrada of atividade.dataInputAssociations || []) {
        for (const objeto of entrada.sourceRef || []) relacoes.push({ atividade, objeto, papel: 'Entrada' });
      }
      for (const saida of atividade.dataOutputAssociations || []) {
        const objeto = saida.targetRef;
        if (objeto) relacoes.push({ atividade, objeto, papel: objeto.dataStoreRef ? 'Persistência' : 'Saída' });
      }
    }
    return relacoes.filter(v => v.atividade.id === etapa.id || identidade(v.objeto) === identidade(etapa.businessObject))
      .map(v => ({ ...v, outras: relacoes.filter(o => o.atividade.id !== v.atividade.id &&
        identidade(o.objeto) === identidade(v.objeto)) }));
  }

  function descricaoDo(elemento) {
    const objeto = elemento?.businessObject;
    return (objeto?.documentation || []).map(doc => doc.text).filter(Boolean).join(' ')
      || objeto?.conditionExpression?.body || objeto?.name || '';
  }

  function mostrarDescricao(elemento) {
    descricao.textContent = descricaoDo(elemento);
    descricao.hidden = !descricao.textContent;
  }

  function mostrarCaminho(linha) {
    const origem = linha.sourceRef;
    const destino = linha.targetRef;
    const padrao = origem?.default === linha;
    const condicao = linha.conditionExpression?.body?.trim() || '';
    const contrato = catalogo.caminhos?.[linha.id];
    const corresponde = contrato && contrato.origem === origem?.id && contrato.destino === destino?.id
      && contrato.condicao === condicao && !padrao;
    recado.textContent = 'Revisão ' + regra.revisao + ' · ' + linha.id;
    const bloco = texto(recursos, 'article', '');
    texto(bloco, 'strong', (origem?.name || origem?.id || '?') + ' → ' + (destino?.name || destino?.id || '?'));
    texto(bloco, 'small', 'Intenção · ' + (descricaoDo(etapa) || 'Sem descrição'));
    texto(bloco, 'small', padrao ? 'Caminho padrão · traço oblíquo na saída'
      : 'Condição · ' + (condicao || 'Sem condição'));
    if (Object.keys(catalogo.caminhos || {}).length) {
      texto(bloco, 'small', corresponde ? 'Função no motor · ' + (contrato.funcao || 'Passagem direta')
        : 'Este caminho difere do modelo instalado. Revise antes de publicar.');
    }
    for (const [rotulo, no] of [['Ver origem', origem], ['Ver destino', destino]]) {
      if (!no) continue;
      acao(bloco, rotulo, () => {
        const alvo = modelo.get('elementRegistry').get(no.id);
        if (!alvo) return;
        etapa = alvo;
        modelo.get('canvas').scrollToElement(alvo);
        if (aberta.editar) modelo.get('selection').select(alvo);
        exibir();
      });
    }
  }

  function listar() {
    recursos.replaceChildren();
    if (etapa.businessObject.$instanceOf('bpmn:SequenceFlow')) return mostrarCaminho(etapa.businessObject);
    const id = etapa.id;
    const disponiveis = catalogo.recursos.filter(r => r.etapas.includes(id));
    const registros = catalogo.registros.filter(v => v.etapa === id);
    const sugestoes = new Set(catalogo.sugestoes?.[id] || []);
    recado.textContent = disponiveis.length ? (catalogo.editar ? 'As alterações entram no rascunho ao salvar.' : 'Somente leitura.')
      : 'Nenhum recurso disponível para este elemento com seu acesso.';
    if (!disponiveis.length && catalogo.recursos.some(r => r.permissao === 'Engenharia') && rastrearDados().length)
      recado.textContent = 'Associações de dados do diagrama.';
    for (const evento of etapa.businessObject.eventDefinitions || []) {
      const mensagem = evento.messageRef;
      const erro = evento.errorRef;
      const prazo = evento.timeDate || evento.timeDuration || evento.timeCycle;
      const detalhe = mensagem?.name || mensagem?.id || erro?.name || erro?.errorCode
        || prazo?.body || evento.condition?.body || evento.signalRef?.name;
      if (!detalhe) continue;
      const tipo = mensagem ? 'Mensagem' : erro ? 'Erro' : prazo ? 'Prazo' : 'Condição';
      texto(recursos, 'strong', tipo + ' · ' + detalhe);
      if (!disponiveis.length) recado.textContent = 'Evento · revisão ' + regra.revisao;
    }
    const atalhos = document.createElement('div');
    recursos.append(atalhos);
    for (const grupo of ['Telas', 'Dados', 'Código']) {
      const itens = disponiveis.filter(r => r.grupo === grupo);
      const associacoes = grupo === 'Dados' && catalogo.recursos.some(r => r.permissao === 'Engenharia')
        ? rastrearDados() : [];
      if (!itens.length && !associacoes.length) continue;
      const secao = texto(recursos, 'h4', grupo);
      secao.tabIndex = -1;
      acao(atalhos, grupo, () => secao.focus());
      for (const { atividade, objeto, papel, outras } of associacoes) {
        const linha = document.createElement('article');
        recursos.append(linha);
        texto(linha, 'strong', papel + ' · ' + (objeto.name || objeto.id));
        texto(linha, 'small', atividade.name || atividade.id);
        for (const outra of outras) {
          acao(linha, outra.papel + ' em ' + (outra.atividade.name || outra.atividade.id), () => {
            const alvo = modelo.get('elementRegistry').get(outra.atividade.id);
            if (!alvo) return;
            if (aberta.editar) modelo.get('selection').select(alvo);
            etapa = alvo;
            modelo.get('canvas').scrollToElement(alvo);
            exibir();
          });
        }
      }
      for (const item of itens) {
        const linha = document.createElement('article');
        linha.tabIndex = -1;
        linha.id = 'recurso-' + item.id;
        recursos.append(linha);
        texto(linha, 'strong', item.nome);
        texto(linha, 'small', [item.tipo, item.versao && 'v' + item.versao, item.permissao].filter(Boolean).join(' · '));
        if (grupo === 'Dados') {
          const campos = {
            d01: 'Entrada · signatarios[] · nome, email, cpf, whatsapp, campos[]',
            d02: 'Entrada · documentos[] · nome, arquivo, paginas, pagina',
            d03: 'Processamento · identificadorPedidoCriacao · UUID da preparação',
            d04: 'Persistência · DocumentoId (UUID), DocumentoTitulo (texto), DocumentoOrdem (inteiro), DocumentoPaginaInicio e DocumentoPaginaFim (inteiros)',
            d05: 'Persistência · SignatarioId (UUID), SignatarioNome (texto), SignatarioEmail (texto), SignatarioCPF (texto)',
            d06: 'Saída · Convite · nome, e-mail e canal de notificação',
            d07: 'Persistência · AssineAiDocumentos.DocumentoColecaoDeDivArrastavel',
            d08: 'Memória · signatarios[].campos[] · tipo, pagina, posicaoX, posicaoY, largura, altura e rotacao'
          };
          texto(linha, 'small', campos[item.id] || item.tipo);
          texto(linha, 'small', 'Nós relacionados · ' + item.etapas.filter(no => no !== id).join(', '));
        }
        if (grupo !== 'Telas') texto(linha, 'small', item.local);
        if (item.tipo === 'Etapa') {
          for (const destino of disponiveis.filter(r => r.nome === item.nome && r.grupo !== grupo)) {
            acao(linha, destino.grupo, () => porId('recurso-' + destino.id).focus());
          }
        }
        if (item.disponivel && (grupo === 'Telas' || !item.id.startsWith('s-'))) {
          const tela = grupo === 'Telas';
          const link = texto(linha, 'a', tela ? 'Abrir ' + item.nome : 'Ver código');
          const parametros = new URLSearchParams({ codigo: item.id, regra: aberta.item.id, etapa: id });
          const ancora = item.local.split('#')[1] || 'step-1-signatarios';
          link.href = tela ? '/preparar-assinaturas?demonstracao=1#' + (ancora === 'camada-campos' ? 'step-3-campos' : ancora)
            : '/afirma/regras-de-negocio?' + parametros;
          link.target = '_blank';
          link.rel = 'noopener';
          link.className = 'acao';
        }
      }
    }
    const tituloVinculos = texto(recursos, 'h4', 'Vínculos');
    tituloVinculos.tabIndex = -1;
    acao(atalhos, 'Vínculos', () => tituloVinculos.focus());
    if (!catalogo.editar) texto(recursos, 'p', 'Confirmações disponíveis no rascunho com acesso à Engenharia.');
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
    if (!painel.open) painel.showModal();
    abrirPainel.setAttribute('aria-expanded', 'true');
    const titulo = porId('regra-elemento');
    titulo.textContent = etapa.businessObject.name || etapa.id;
    if (focar) titulo.focus();
    ajustar();
    recursos.replaceChildren();
    recado.textContent = 'Consultando vínculos...';
    try {
      const dados = catalogo || await requisitar('/' + aberta.item.id + '/catalogo' + aberta.sufixo);
      if (pedido !== consulta) return;
      if (dados.revisao !== regra.revisao) throw new Error('A regra mudou. Reabra o editor.');
      catalogo = aberta.editar ? dados : { ...dados, editar: false };
      listar();
    } catch (erro) {
      if (pedido === consulta) recado.textContent = erro.message;
    }
  }

  painel.addEventListener('close', () => {
    consulta++;
    abrirPainel.setAttribute('aria-expanded', 'false');
    recursos.replaceChildren();
    if (aberta && !abrirPainel.disabled) abrirPainel.focus();
  });
  abrirPainel.addEventListener('click', () => exibir());
  porId('regra-recolher').addEventListener('click', () => {
    recolher();
    abrirPainel.focus();
  });

  const objetos = porId('regra-objetos');
  const tipo = porId('regra-tipo');
  function grupo(nome, itens) {
    const grupo = document.createElement('optgroup');
    grupo.label = nome;
    for (const [chave, titulo] of Object.entries(itens)) grupo.append(new Option(titulo, chave));
    tipo.append(grupo);
  }
  grupo('Atividades', {
    Task: 'Tarefa', UserTask: 'Tarefa de usuário', ManualTask: 'Tarefa manual',
    ServiceTask: 'Serviço', ScriptTask: 'Script', BusinessRuleTask: 'Regra de negócio',
    SendTask: 'Envio', ReceiveTask: 'Recebimento', CallActivity: 'Atividade de chamada',
    SubProcess: 'Subprocesso expandido', 'SubProcess:collapsed': 'Subprocesso recolhido',
    'SubProcess:event': 'Subprocesso de evento', Transaction: 'Transação'
  });
  grupo('Decisões', {
    ExclusiveGateway: 'Exclusiva', InclusiveGateway: 'Inclusiva', ParallelGateway: 'Paralela',
    ComplexGateway: 'Complexa', EventBasedGateway: 'Baseada em eventos'
  });
  const eventos = {
    None: 'Simples', Message: 'Mensagem', Timer: 'Temporizador', Conditional: 'Condição',
    Signal: 'Sinal', Error: 'Erro', Escalation: 'Escalonamento', Cancel: 'Cancelamento',
    Compensate: 'Compensação', Link: 'Link', Terminate: 'Terminação'
  };
  function eventosDe(classe, nome, variantes) {
    grupo(nome, Object.fromEntries(variantes.split(' ').map(v =>
      [classe + ':' + v, nome + ' · ' + eventos[v]])));
  }
  eventosDe('StartEvent', 'Início', 'None Message Timer Conditional Signal Error Escalation Compensate');
  eventosDe('IntermediateCatchEvent', 'Captura', 'Message Timer Conditional Signal Link');
  eventosDe('IntermediateThrowEvent', 'Lançamento', 'None Message Signal Link Escalation Compensate');
  eventosDe('BoundaryEvent', 'Borda', 'Message Timer Conditional Signal Error Escalation Cancel Compensate');
  eventosDe('EndEvent', 'Fim', 'None Message Signal Error Escalation Cancel Compensate Terminate');
  grupo('Dados e organização', {
    DataObjectReference: 'Objeto de dados', DataStoreReference: 'Depósito de dados',
    TextAnnotation: 'Anotação', Group: 'Grupo', Participant: 'Participante / piscina',
    Lane: 'Raia no participante selecionado', Connect: 'Conectar elementos'
  });
  porId('regra-inserir').addEventListener('click', evento => {
    if (!aberta?.editar || !modelo || gravando) return;
    const [classe, variante] = tipo.value.split(':');
    if (classe === 'Connect') return modelo.get('globalConnect').start(evento);
    if (classe === 'Lane') {
      const alvo = modelo.get('selection').get()[0];
      if (!['bpmn:Participant', 'bpmn:Lane'].includes(alvo?.type)) {
        estado.textContent = 'Selecione um participante ou uma raia no diagrama.';
        return;
      }
      modelo.get('modeling').addLane(alvo, 'bottom');
      return;
    }
    const fabrica = modelo.get('elementFactory');
    const opcoes = { type: 'bpmn:' + classe };
    if (classe === 'SubProcess' || classe === 'Transaction') {
      opcoes.isExpanded = variante !== 'collapsed';
      if (variante === 'event') opcoes.triggeredByEvent = true;
    } else if (variante && variante !== 'None') {
      opcoes.eventDefinitionType = 'bpmn:' + variante + 'EventDefinition';
    }
    const forma = classe === 'Participant' ? fabrica.createParticipantShape() : fabrica.createShape(opcoes);
    estado.textContent = classe === 'BoundaryEvent' ? 'Clique na borda de uma atividade.' : 'Clique no diagrama para inserir. Esc cancela.';
    modelo.get('create').start(evento, forma);
  });

  async function abrir(item, botao, editar) {
    const repetir = aberta?.botao === botao;
    if (gravando) return;
    if (aberta?.editar && (alteracoes.size || alterado) &&
        !window.confirm('Há mudanças não salvas. Descartar e sair da edição?')) return;
    fechar();
    if (repetir) return;
    const sufixo = !editar && item.versao ? '?publicada=true' : '';
    aberta = { item, botao, editar, sufixo };
    expansao.abrir(botao, editor);
    editor.hidden = false;
    objetos.hidden = salvar.hidden = publicar.hidden = !editar;
    porId('regra-editor-titulo').textContent = item.nome;
    const atual = ++geracao;
    descricao.textContent = '';
    descricao.hidden = true;

    estado.textContent = 'Carregando o diagrama...';
    try {
      const rascunho = await requisitar('/' + item.id + sufixo);
      const Tipo = editar ? Modelador : await carregarLeitor();
      if (atual !== geracao) return;
      regra = rascunho;
      const modo = editar ? 'Editar rascunho' : item.versao ? 'Versão ' + item.versao : 'Rascunho em leitura';
      porId('regra-editor-titulo').textContent = regra.nome + ' · ' + modo;
      const instancia = new Tipo({ container: porId('regra-diagrama') });
      modelo = instancia;
      await instancia.importXML(regra.bpmn);
      if (atual !== geracao) return;
      estado.textContent = '';
      if (editar && window.matchMedia('(max-width: 760px)').matches) instancia.get('palette').close();
      const canvas = instancia.get('canvas');
      canvas.zoom('fit-viewport');
      let largura = porId('regra-diagrama').clientWidth;
      observador = new ResizeObserver(() => {
        const novaLargura = porId('regra-diagrama').clientWidth;
        if (modelo !== instancia || !novaLargura || largura === novaLargura) return;
        largura = novaLargura;
        if (editar && largura < 760) instancia.get('palette').close();
        canvas.resized();
        canvas.zoom('fit-viewport');
      });
      observador.observe(porId('regra-diagrama'));
      instancia.on('commandStack.changed', () => { alterado = true; estado.textContent = 'Alterações não salvas.'; });
      instancia.on('selection.changed', ({ newSelection }) => {
        etapa = newSelection[0]?.labelTarget || newSelection[0];
        abrirPainel.disabled = !etapa;
        if (!etapa) recolher();
        else if (painel.open) exibir(false);
        mostrarDescricao(etapa);
      });
      instancia.on('element.hover', ({ element }) => mostrarDescricao(element.labelTarget || element));
      instancia.on('element.out', () => mostrarDescricao(etapa));
      instancia.on('element.contextmenu', evento => {
        const alvo = evento.element.labelTarget || evento.element;
        if (alvo === canvas.getRootElement()) return;
        evento.originalEvent?.preventDefault();
        etapa = alvo;
        abrirPainel.disabled = false;
        if (editar) instancia.get('selection').select(alvo);
        exibir();
        return false;
      });
      if (!editar) instancia.on('element.click', evento => {
        const alvo = evento.element.labelTarget || evento.element;
        if (alvo !== instancia.get('canvas').getRootElement()) {
          etapa = alvo;
          abrirPainel.disabled = false;
        }
      });
      instancia.on('element.dblclick', 2000, evento => {
        const alvo = evento.element.labelTarget || evento.element;
        if (alvo === instancia.get('canvas').getRootElement()) return;
        if (editar) instancia.get('selection').select(alvo);
        etapa = alvo;
        abrirPainel.disabled = false;
        exibir();
        return false;
      });
      salvar.disabled = publicar.disabled = !editar;
      if (retorno.get('etapa') && retorno.get('regra') === item.id) {
        const encontrado = modelo.get('elementRegistry').get(retorno.get('etapa'));
        retorno.delete('etapa');
        if (encontrado) {
          modelo.get('canvas').scrollToElement(encontrado);
          etapa = encontrado;
          abrirPainel.disabled = false;
          exibir();
        }
      }
      estado.textContent = '';
    } catch (erro) {
      if (atual === geracao) estado.textContent = erro.message;
    }
  }

  async function gravar(publicacao) {
    if (!aberta?.editar || gravando) return;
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
      alterado = false;
      alteracoes.clear();
      catalogo = undefined;
      estado.textContent = 'Rascunho salvo.';
      if (publicacao) {
        const resultado = await requisitar('/' + regra.id + '/publicar', 'POST', { revisao: regra.revisao });
        if (atual !== geracao) return;
        estado.textContent = `Versão ${resultado.versao} publicada.`;
      }
      if (publicacao) await trator.carregar();
    } catch (erro) {
      if (atual === geracao) estado.textContent = erro.message;
    } finally {
      if (atual === geracao) {
        gravando = salvar.disabled = publicar.disabled = false;
        if (painel.open) exibir(false);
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
    antesDeRenderizarLinhas: fechar,
    renderAcoes(item, destino) {
      const ver = FirmaTabela.botaoAcao('visualizar', 'Visualizar ' + item.nome, () => abrir(item, ver, false));
      const editar = FirmaTabela.botaoAcao('editar', 'Editar ' + item.nome, () => abrir(item, editar, true));
      editar.dataset.rascunho = item.id;
      if (localizar === item.id) {
        localizar = null;
        queueMicrotask(() => {
          if (ver.isConnected) abrir(item, ver, false);
        });
      }
      FirmaTrator.preencherAcoes(destino, expansao.preparar(ver), expansao.preparar(editar));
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
  function fechar() {
    if (!aberta) return;
    aberta = undefined;
    alterado = false;
    geracao++;
    recolher();
    alteracoes.clear();
    catalogo = undefined;
    gravando = false;
    abrirPainel.disabled = true;
    observador?.disconnect();
    modelo?.destroy();
    modelo = regra = etapa = undefined;
    salvar.disabled = publicar.disabled = true;
    editor.hidden = true;
    expansao.fechar();
  }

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
      if (window.acessoFirma.ativa()) {
        const acao = document.querySelector('[data-rascunho="' + dados.id + '"]');
        if (acao) acao.click();
        else aviso('Rascunho criado. Localize a regra na grade para editar.');
      }
    } catch (erro) { aviso(erro.message, true); }
    finally { botao.disabled = false; }
  });
  editor.querySelector('[data-fechar]').addEventListener('click', () => {
    if (aberta) abrir(aberta.item, aberta.botao, aberta.editar);
  });
  nova.querySelector('[data-fechar]').addEventListener('click', () => nova.close());
  document.addEventListener('firma:acesso-conectado', () => trator.carregar());
  document.addEventListener('firma:desconectado', () => {
    fechar();
    nova.close();
    trator.limparDados();
  });
  if (window.acessoFirma.ativa()) trator.carregar();
})();
