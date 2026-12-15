(() => {
  const canais = { email: 'E-mail', whatsapp: 'WhatsApp', sms: 'SMS' };

  function etapas(envelope) {
    const signatarios = envelope.signatarios ?? [];
    const tentativas = [];
    const assinaturas = [];
    const recusas = [];
    let notificados = 0;
    for (const pessoa of signatarios) {
      let enviado = false;
      for (const evento of pessoa.historicos ?? []) {
        const entrega = /^convite_(enviado|nao_enviado)_(email|whatsapp|sms)$/.exec(evento.acao);
        if (entrega) {
          const aceito = entrega[1] === 'enviado';
          enviado ||= aceito;
          tentativas.push({
            pessoa: pessoa.nome,
            data: evento.criadoEm,
            descricao: `${canais[entrega[2]]}: ${aceito ? 'envio registrado' : 'falha no envio'}`
          });
        }
      }
      if (enviado) notificados++;
      if (pessoa.assinadoEm) {
        assinaturas.push({ pessoa: pessoa.nome, data: pessoa.assinadoEm, descricao: 'Assinatura confirmada' });
      }
      if (pessoa.recusadoEm) {
        recusas.push({ pessoa: pessoa.nome, data: pessoa.recusadoEm, descricao: 'Assinatura recusada' });
      }
    }
    if (envelope.empresaAssinouEm) {
      assinaturas.push({ pessoa: envelope.nomeEmpresa, data: envelope.empresaAssinouEm, descricao: 'Assinatura da empresa confirmada' });
    }
    const resumoNotificacoes = `${notificados} de ${signatarios.length} com envio registrado · ${tentativas.length} tentativa(s)`;
    const totalAssinados = signatarios.filter(pessoa => pessoa.assinadoEm).length;
    const conclusao = envelope.finalizadoEm ? [{ data: envelope.finalizadoEm, descricao: 'Documento finalizado' }] : [];
    const cancelamento = envelope.canceladoEm && envelope.status !== 'Recusado'
      ? [{ data: envelope.canceladoEm, descricao: 'Envelope cancelado' }] : [];
    return {
      inicio: { nome: 'Início', resumo: 'Envelope criado', eventos: [] },
      preparar: {
        nome: 'Preparar e criar envelope',
        resumo: envelope.nomeDocumento || envelope.nome || 'Envelope criado',
        eventos: envelope.responsavel ? [{ pessoa: envelope.responsavel, descricao: 'Responsável pelo envelope' }] : []
      },
      recusado: { nome: 'Recusa registrada', resumo: recusas[0]?.descricao, eventos: recusas },
      cancelado: { nome: 'Cancelado', resumo: cancelamento[0]?.descricao, eventos: cancelamento },
      notificar: { nome: 'Notificar signatários', resumo: tentativas.length ? resumoNotificacoes : '', eventos: tentativas },
      assinar: {
        nome: 'Coletar assinaturas',
        resumo: assinaturas.length ? `${totalAssinados} de ${signatarios.length} signatários assinaram` : '',
        eventos: assinaturas
      },
      finalizar: { nome: 'Finalizar envelope', resumo: conclusao[0]?.descricao, eventos: conclusao },
      fim: { nome: 'Concluído', resumo: conclusao[0]?.descricao, eventos: conclusao }
    };
  }

  function montar(destino, envelope, opcoes) {
    const painel = document.createElement('section');
    painel.className = 'assinatura-bpmn';
    const titulo = document.createElement('h3');
    titulo.textContent = envelope.regraPublicacaoId ? 'Fluxo publicado da assinatura' : 'Fluxo de referência da assinatura';
    if (opcoes) titulo.textContent = `Regra de negócio · versão ${opcoes.versao}`;
    const diagrama = document.createElement('div');
    diagrama.className = 'assinatura-bpmn-diagrama';
    const resumo = document.createElement('p');
    resumo.setAttribute('role', 'status');
    resumo.textContent = 'Carregando diagrama...';
    const detalhes = document.createElement('ol');
    const dica = document.createElement('div');
    dica.className = 'assinatura-bpmn-dica';
    dica.setAttribute('aria-hidden', 'true');
    dica.hidden = true;
    painel.append(titulo, diagrama, resumo, detalhes);
    destino.append(painel);

    const consulta = new AbortController();
    const visualizador = new window.BpmnJS({ container: diagrama });
    const dados = opcoes?.etapas ?? etapas(envelope);
    const formatarData = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'medium' });
    const emOrdem = etapa => [...etapa.eventos].sort((a, b) => (a.data || '').localeCompare(b.data || ''));
    const horario = evento => {
      const data = evento?.data && new Date(evento.data);
      return data && Number.isFinite(data.getTime()) ? formatarData.format(data) : '';
    };
    const mostrarResumo = etapa => {
      const recente = emOrdem(etapa).at(-1);
      resumo.textContent = [
        `${etapa.nome}: ${etapa.resumo || 'Sem registro'}`, recente?.pessoa, horario(recente),
        recente?.signatario !== recente?.pessoa ? recente?.signatario : ''
      ].filter(Boolean).join(' · ');
    };
    const mostrarDetalhes = etapa => {
      mostrarResumo(etapa);
      detalhes.replaceChildren();
      for (const evento of emOrdem(etapa)) {
        const linha = document.createElement('li');
        linha.textContent = [horario(evento), evento.pessoa, evento.descricao, evento.estado, evento.signatario && evento.signatario !== evento.pessoa ? evento.signatario : ''].filter(Boolean).join(' · ');
        for (const [rotulo, valor] of Object.entries(evento.dados ?? {})) {
          const campo = document.createElement('div');
          campo.textContent = `${rotulo}: ${Array.isArray(valor) ? valor.join(', ') : valor}`;
          linha.append(campo);
        }
        detalhes.append(linha);
      }
    };

    async function carregar() {
      try {
        const endereco = envelope.regraPublicacaoId
          ? `/api/envelopes/${encodeURIComponent(envelope.identificador)}/bpmn`
          : '/js/processos/assinatura-referencia.bpmn';
        let xml = opcoes?.bpmn;
        if (!xml) {
          const resposta = await fetch(endereco, { signal: consulta.signal });
          if (!resposta.ok) throw new Error('Não foi possível abrir o diagrama.');
          xml = await resposta.text();
        }
        if (consulta.signal.aborted) return;
        await visualizador.importXML(xml);
        if (consulta.signal.aborted) return;
        const tela = visualizador.get('canvas');
        const elementos = visualizador.get('elementRegistry');
        tela.zoom('fit-viewport');
        for (const elemento of elementos.filter(item => !item.labelTarget && item.businessObject?.$instanceOf('bpmn:FlowNode'))) {
          const id = elemento.id;
          const etapa = { nome: elemento.businessObject.name || id, eventos: [], ...dados[id] };
          const no = elementos.getGraphics(elemento);
          if (!no) continue;
          tela.addMarker(id, etapa.resumo ? 'assinatura-bpmn-registrada' : 'assinatura-bpmn-sem-registro');
          no.setAttribute('tabindex', '0');
          no.setAttribute('role', 'button');
          no.setAttribute('aria-label', `${etapa.nome}: ${etapa.resumo || 'Sem registro'}`);
          no.addEventListener('mouseenter', evento => {
            mostrarResumo(etapa);
            if (!opcoes) return;
            const limites = diagrama.getBoundingClientRect();
            dica.textContent = resumo.textContent;
            dica.hidden = false;
            dica.style.left = Math.max(0, Math.min(evento.clientX - limites.left + 12, diagrama.clientWidth - dica.offsetWidth)) + 'px';
            dica.style.top = Math.max(0, Math.min(evento.clientY - limites.top + 12, diagrama.clientHeight - dica.offsetHeight)) + 'px';
          });
          no.addEventListener('mouseleave', () => dica.hidden = true);
          no.addEventListener('focus', () => mostrarResumo(etapa));
          no.addEventListener('click', () => mostrarDetalhes(etapa));
          no.addEventListener('keydown', evento => {
            if (!['Enter', ' '].includes(evento.key)) return;
            evento.preventDefault();
            mostrarDetalhes(etapa);
          });
        }
        if (opcoes) diagrama.append(dica);
        resumo.textContent = 'Selecione uma etapa para consultar o histórico.';
      } catch {
        if (!consulta.signal.aborted) resumo.textContent = 'Não foi possível abrir o diagrama. Consulte o histórico do envelope.';
      }
    }

    if (opcoes) {
      const controles = document.createElement('div');
      controles.className = 'assinatura-bpmn-controles';
      const janela = document.createElement('dialog');
      janela.className = 'assineai-bpmn-inteiro';
      janela.setAttribute('aria-label', 'Regra de negócio da assinatura');
      const botao = (rotulo, clicar) => {
        const elemento = document.createElement('button');
        elemento.type = 'button';
        elemento.className = 'acao';
        elemento.textContent = rotulo;
        elemento.addEventListener('click', clicar);
        controles.append(elemento);
        return elemento;
      };
      const tela = visualizador.get('canvas');
      botao('−', () => tela.zoom(Math.max(0.1, tela.zoom() / 1.25), 'auto')).setAttribute('aria-label', 'Diminuir zoom');
      botao('+', () => tela.zoom(Math.min(5, tela.zoom() * 1.25), 'auto')).setAttribute('aria-label', 'Aumentar zoom');
      const alternar = botao('Expandir diagrama', () => janela.open ? restaurar() : ampliar());
      painel.prepend(controles);
      const redimensionar = () => {
        dica.hidden = true;
        tela.resized();
        alternar.focus({ preventScroll: true });
      };
      function ampliar() {
        document.body.append(janela);
        janela.append(painel);
        janela.showModal();
        alternar.textContent = 'Restaurar diagrama';
        redimensionar();
      }
      function restaurar() {
        janela.close();
        destino.append(painel);
        janela.remove();
        alternar.textContent = 'Expandir diagrama';
        redimensionar();
      }
      janela.addEventListener('cancel', evento => {
        evento.preventDefault();
        restaurar();
      });
      opcoes.limpar = () => janela.remove();
    }
    carregar();
    return {
      destruir() {
        consulta.abort();
        visualizador.destroy();
        opcoes?.limpar?.();
      }
    };
  }
  window.AssinaturaBpmn = Object.freeze({ montar });
})();
