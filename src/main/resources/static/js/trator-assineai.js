(() => {
  const armazenamento = 'firma-assineai';
  const renomearColuna = id => id.replace(/^AssineAI/, 'AssineAi');
  try {
    const atualizar = (sufixo, converter) => {
      const chave = `${armazenamento}-${sufixo}`;
      const valor = localStorage.getItem(chave);
      if (valor?.includes('AssineAI')) localStorage.setItem(chave, JSON.stringify(converter(JSON.parse(valor))));
    };
    const larguras = valores => Object.fromEntries(
      Object.entries(valores || {}).map(([id, largura]) => [renomearColuna(id), largura])
    );
    atualizar('layout', layout => ({
      ...layout,
      visiveis: layout.visiveis?.map(renomearColuna),
      larguras: larguras(layout.larguras)
    }));
    atualizar('larguras', larguras);
    atualizar('filtros', filtros => filtros.map(filtro => ({ ...filtro, coluna: renomearColuna(filtro.coluna) })));
  } catch {
    // A tabela continua disponível se o navegador bloquear a persistência.
  }

  const colunas = [...document.getElementById('colunas-assineai').content.children].map(({ dataset }) => ({
    id: dataset.id,
    nome: dataset.nome,
    tipo: dataset.tipo,
    render: dataset.tipo === 'data' ? (registro, celula) => FirmaTabela.exibirData(
      celula, registro[dataset.id], dataset.id === 'AssineAiFinalizadaEm' ? 'Ainda não concluído' : 'Sem registro'
    ) : undefined,
    visivel: dataset.visivel === 'true',
    editavel: dataset.id === 'AssineAiNome',
    detalhes: dataset.id === 'AssineAiNome'
  }));
  const dados = [...document.getElementById('registros-assineai').content.children].map(linha => ({
    id: linha.dataset.id,
    ...Object.fromEntries([...linha.children].map(campo => [campo.dataset.coluna, campo.textContent]))
  }));

  const toast = document.getElementById('lista-toast');
  const expansao = FirmaTrator.criarExpansao();
  let aberta;
  const endereco = registro => `/assineai/assinaturas/${encodeURIComponent(registro.id)}`;
  const formatador = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'medium' });
  const horario = data => data ? formatador.format(new Date(data)) : '';
  const rotulo = valor => (valor || '').toLowerCase().replaceAll('_', ' ').replace(/^./, letra => letra.toUpperCase());
  window.addEventListener('pageshow', e => { if (e.persisted) location.reload(); });

  const avisar = mensagem => {
    toast.textContent = mensagem;
    toast.hidden = !mensagem;
  };

  function adicionar(pai, tag, texto = '') {
    const elemento = document.createElement(tag);
    elemento.textContent = texto;
    pai.append(elemento);
    return elemento;
  }

  function fechar() {
    if (!aberta) return;
    aberta.visualizador?.destruir();
    expansao.fechar();
    aberta = null;
  }

  function visualizar(painel, dados, registro, acoes) {
    const titulo = adicionar(painel, 'header');
    adicionar(titulo, 'h2', dados.assinatura.nome);
    adicionar(titulo, 'p', rotulo(dados.assinatura.estado)).className = 'assineai-situacao';
    const secao = nome => {
      const bloco = adicionar(painel, 'section');
      bloco.className = 'assineai-detalhes-bloco';
      adicionar(bloco, 'h3', nome);
      return bloco;
    };
    const detalhes = adicionar(secao('Detalhes'), 'dl');
    for (const [nome, valor] of Object.entries({
      Empresa: dados.assinatura.empresa, Responsável: dados.assinatura.responsavel,
      'Criada em': horario(dados.assinatura.criadaEm), 'Expira em': horario(dados.assinatura.expiraEm),
      'Finalizada em': horario(dados.assinatura.finalizadaEm)
    })) {
      if (!valor) continue;
      adicionar(detalhes, 'dt', nome);
      adicionar(detalhes, 'dd', valor);
    }
    const pessoas = adicionar(secao('Signatários'), 'ul');
    pessoas.className = 'assineai-lista-detalhes';
    for (const pessoa of dados.signatarios) {
      const item = adicionar(pessoas, 'li');
      adicionar(item, 'strong', pessoa.nome);
      if (pessoa.email) adicionar(item, 'div', pessoa.email);
      if (pessoa.papel) adicionar(item, 'div', rotulo(pessoa.papel));
      if (pessoa.estado) adicionar(item, 'span', rotulo(pessoa.estado)).className = 'assineai-situacao';
    }
    if (!dados.signatarios.length) adicionar(pessoas, 'li', 'Nenhum signatário registrado.');
    const documentos = adicionar(secao('Documentos'), 'ul');
    documentos.className = 'assineai-lista-detalhes';
    for (const documento of dados.documentos) {
      const item = adicionar(documentos, 'li');
      if (documento.finalizado) {
        const link = adicionar(item, 'a', `PDF final · ${documento.titulo}`);
        link.href = endereco(registro) + '/documentos/' + encodeURIComponent(documento.id);
      } else {
        item.textContent = documento.titulo;
      }
    }
    if (!dados.documentos.length) adicionar(documentos, 'li', 'Nenhum documento registrado.');
    const eventos = adicionar(secao('Rastro de Evidências'), 'ol');
    eventos.className = 'assineai-lista-detalhes assineai-evidencias';
    for (const evento of dados.eventos) {
      const item = adicionar(eventos, 'li');
      adicionar(item, 'strong', rotulo(evento.acao));
      const envolvidos = [...new Set([evento.responsavel, evento.signatario].filter(Boolean))];
      if (envolvidos.length) adicionar(item, 'div', envolvidos.join(' · '));
      if (evento.quando) adicionar(item, 'time', horario(evento.quando)).dateTime = evento.quando;
    }
    if (!dados.eventos.length) adicionar(eventos, 'li', 'Nenhuma evidência registrada.');
    const botoes = adicionar(secao('Ações'), 'div');
    botoes.className = 'assineai-detalhes-acoes';
    for (const [nome, acao] of Object.entries(acoes)) {
      const botao = adicionar(botoes, 'button', nome);
      botao.className = 'acao';
      botao.type = 'button';
      botao.addEventListener('click', acao);
    }
  }

  function montarHistorico(painel, dados) {
    if (!dados.regra) {
      adicionar(painel, 'p', 'Histórico BPMN indisponível para esta assinatura.');
      return;
    }
    const vinculos = {
      ASSINATURA_CRIADA: ['inicio', 'Preparar', 'Criar'], CONVITE_GERADO: ['Coletar'],
      CODIGO_EMAIL_ENVIADO: ['Acessar', 'Codigo'], CONVITE_ABERTO: ['Informar', 'ConferirCodigo'], ASSINATURA_REGISTRADA: ['Ler', 'AssinarTela', 'Aceitar'], ASSINATURA_RECUSADA: ['Recusar', 'FimRecusa'],
      ASSINATURA_CANCELADA: ['Cancelamento', 'FimCancelado'],
      ASSINATURA_FINALIZADA: ['Concluir', 'fim']
    };
    const etapas = {};
    for (const evento of dados.eventos) {
      for (const id of vinculos[evento.acao] ?? []) {
        const etapa = etapas[id] ??= { eventos: [] };
        etapa.eventos.push({
          pessoa: evento.responsavel, signatario: evento.signatario, data: evento.quando,
          descricao: rotulo(evento.acao), estado: rotulo(evento.estado), dados: JSON.parse(evento.dados ?? '{}')
        });
        etapa.resumo = [rotulo(evento.estado), rotulo(evento.acao),
          etapa.eventos.length > 1 ? `${etapa.eventos.length} registros` : ''].filter(Boolean).join(' · ');
      }
    }
    return AssinaturaBpmn.montar(painel, {}, { ...dados.regra, etapas });
  }

  async function alternar(registro, instancia, botao, modo, acoes) {
    const mesmaLinha = aberta?.id === registro.id;
    const recolher = mesmaLinha && aberta.modo === modo;
    const consulta = mesmaLinha ? aberta.consulta : null;
    fechar();
    if (recolher) return;
    const painel = document.createElement('div');
    painel.id = `assineai-expansao-${registro.id}`;
    expansao.abrir(botao, painel);
    const atual = { id: registro.id, modo,
      consulta: consulta ?? instancia.requisitar(endereco(registro) + (modo === 'preparacao' ? '/preparacao' : '/historico')) };
    aberta = atual;
    adicionar(painel, 'p', 'Carregando assinatura…').setAttribute('role', 'status');
    try {
      const dados = await atual.consulta;
      if (aberta !== atual) return;
      painel.replaceChildren();
      if (modo === 'preparacao') {
        const etapa = ['Signatarios', 'Documentos', 'Campos', 'Finalizar'][registro.etapaPreparacao];
        adicionar(painel, 'p', registro.AssineAiStatus);
        atual.visualizador = AssinaturaBpmn.montar(painel, {}, {
          ...dados, etapas: { [etapa]: { resumo: 'Etapa atual', eventos: [] } }
        });
      } else if (modo === 'historico') atual.visualizador = montarHistorico(painel, dados);
      else visualizar(painel, dados, registro, acoes);
    } catch (erro) {
      if (aberta === atual) painel.textContent = erro.message;
    }
  }

  FirmaTrator.montar({
    elemento: '#tabela-assineai',
    rotulo: 'Assinaturas',
    storageId: armazenamento,
    persistirFiltrosAtivos: true,
    dados,
    colunas,
    recursos: { detalhes: false },
    toast: avisar,
    antesDeRenderizarLinhas: fechar,
    async salvar(registro, alteracoes, instancia) {
      const titulo = alteracoes.AssineAiNome.trim();
      await instancia.requisitar(endereco(registro), {
        method: 'PATCH',
        body: JSON.stringify({ titulo })
      });
      return { AssineAiNome: titulo };
    },
    renderAcoes(registro, celula, estado, desenhar, api, instancia) {
      if (registro.etapaPreparacao !== undefined) {
        const abrir = FirmaTabela.botaoAcao('visualizar', 'Abrir preparação', () => {
          if (registro.etapaPreparacao !== '0' && !window.confirm(
            'Reabrir esta preparação? Os dados e PDFs ficam na aba original e precisarão ser informados novamente.')) return;
          sessionStorage.setItem('assineai-preparacao', registro.id);
          sessionStorage.setItem('assineai-etapa-' + registro.id, registro.etapaPreparacao);
          location.assign('/preparar-assinaturas');
        });
        const fluxo = FirmaTabela.botaoAcao('historico', 'Ver fluxo da preparação',
          () => alternar(registro, instancia, fluxo, 'preparacao'));
        FirmaTrator.preencherAcoes(celula, abrir, expansao.preparar(fluxo));
        return;
      }
      const nome = registro.AssineAiNome || registro.AssineAiNomeDocumento;
      const editar = FirmaTabela.botaoAcao('editar', 'Editar título do documento');
      const apagar = async () => {
        try {
          await instancia.requisitar(endereco(registro), { method: 'DELETE' });
          instancia.definirDados(instancia.estado.todos.filter(item => item.id !== registro.id));
        } catch (erro) {
          avisar(erro.message);
        }
      };
      const excluir = FirmaTabela.botaoAcao('remover', `Excluir ${nome}`, apagar);
      const historico = FirmaTabela.botaoAcao('historico', `Histórico de ${nome}`,
        () => alternar(registro, instancia, historico, 'historico'));
      const visualizar = FirmaTabela.botaoAcao('visualizar', `Visualizar detalhes de ${nome}`,
        () => alternar(registro, instancia, visualizar, 'detalhes', {
          'Editar título': () => editar.click(),
          'Ver histórico': () => historico.click(),
          ...(registro.AssineAiStatus === 'AGUARDANDO_ASSINATURA' ? {
            'Cancelar assinatura': async () => {
              if (!window.confirm('Cancelar a assinatura e invalidar todos os convites pendentes?')) return;
              try {
                await instancia.requisitar(endereco(registro) + '/cancelar', { method: 'POST' });
                location.reload();
              } catch (erro) {
                avisar(erro.message);
              }
            }
          } : {}),
          Excluir: () => excluir.click()
        }));
      FirmaTrator.preencherAcoes(celula, expansao.preparar(visualizar), editar, expansao.preparar(historico), excluir);
    },
    templates: { comandos: '#comandos-assineai', rodape: '#rodape-assineai' }
  });
  FirmaTrator.configurarLargura(document.getElementById('pagina-assineai'),
    document.getElementById('alternar-largura-assineai'), 'firma-assineai-largura', 'TRATOR DE ASSINATURA DIGITAL');
})();
