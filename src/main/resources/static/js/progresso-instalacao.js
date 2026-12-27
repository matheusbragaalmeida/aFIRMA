// O acompanhamento só consulta estados. Nunca reproduz o pedido original.
function montarProgresso(nomes, status, avancarParaSenha, atualizar) {
  const chave = 'guia.operacao';
  const verificacoes = new Map();
  const logs = montarJanelaLogs();
  const rotulos = { executando: 'Em execução', concluido: 'Concluído', acao: 'Ação necessária', falha: 'Falha' };
  const hora = ms => new Date(ms).toLocaleTimeString('pt-BR');
  const nome = id => nomes[id] || id;
  const aguardar = ms => new Promise(resolve => setTimeout(resolve, ms));
  let atual;
  function guardar(dados) {
    try {
      if (dados) sessionStorage.setItem(chave, JSON.stringify(dados));
      else sessionStorage.removeItem(chave);
    } catch { /* A consulta permanece ativa sem armazenamento na aba. */ }
  }

  function painel(inicio, limite, servico = '') {
    const raiz = document.getElementById('modelo-progresso').content.firstElementChild.cloneNode(true);
    const titulo = raiz.querySelector('strong');
    const tempo = raiz.querySelector('small');
    const botao = raiz.querySelector('[data-acao]');
    const acesso = raiz.querySelector('[data-ver-logs]');
    acesso.onclick = () => logs.abrir(acesso);
    logs.iniciar(acesso, !servico);
    let ultima, proxima, fim;
    function relogio() {
      const segundos = Math.max(0, Math.floor(((fim || Date.now()) - inicio) / 1000));
      tempo.textContent = segundos + ' s' + (ultima ? ' · Última resposta às ' + hora(ultima) : ' · Sem resposta')
        + (!fim ? ' · Nova consulta ' + (proxima > Date.now() ? 'às ' + hora(proxima) : 'em curso')
          + ' · Limite de ' + limite + ' s' : '');
      logs.tempo(tempo.textContent, acesso);
    }
    const intervalo = setInterval(relogio, 1000);
    function mostrar(texto, horario, espera = 0) {
      if (titulo.textContent !== texto) titulo.textContent = texto;
      logs.estado(texto, acesso);
      if (horario) ultima = horario;
      proxima = Date.now() + espera;
      relogio();
    }
    function linha(texto, horario, resultado) {
      if (resultado === 'falha' || resultado === 'acao') {
        acesso.dataset.alerta = resultado;
        acesso.textContent = 'Ver logs · ' + rotulos[resultado];
      }
      logs.linha(hora(horario) + ' · ' + (servico ? servico + ' · ' : '') + texto, resultado);
    }
    function parar(acao, texto = 'Verificar novamente') {
      clearInterval(intervalo);
      fim = Date.now();
      relogio();
      botao.hidden = !acao;
      botao.textContent = texto;
      botao.onclick = acao;
    }
    return { raiz, mostrar, linha, parar, inicio, limite, get finalizado() { return !!fim; } };
  }

  function colocar(p) {
    const dialogo = document.querySelector('dialog[open]');
    if (dialogo) {
      dialogo.append(p.raiz);
      dialogo.addEventListener('close', () => {
        if (atual === p && dialogo.contains(p.raiz)) status.before(p.raiz);
      }, { once: true });
    } else status.before(p.raiz);
  }

  function criar(dados) {
    atual?.parar();
    atual?.raiz.remove();
    const p = painel(dados.inicio, dados.total ? 300 : 180);
    atual = p;
    colocar(p);
    p.mostrar('Aguardando resposta · ' + dados.acao, null, 1000);
    p.fila = new Map();
    for (const id of dados.fila) {
      const item = document.createElement('li');
      item.textContent = nome(id) + ' · Aguardando';
      p.raiz.querySelector('ul').append(item);
      p.fila.set(id, item);
    }
    return p;
  }

  async function consultar(url, segredo) {
    const resposta = await fetch('/api/instalacao/' + url, {
      method: 'POST', headers: segredo ? { 'X-Guia': segredo } : {}, signal: AbortSignal.timeout(8000)
    });
    if (resposta.status === 401 && url === 'reiniciar?acao=estado') {
      // A recriação remove a sessão antiga. Reabrir o guia só para consultar a mesma operação.
      const guia = await fetch('/instalacao', { cache: 'no-store', redirect: 'error',
        signal: AbortSignal.timeout(8000) });
      if (!guia.ok) throw new Error();
      const consulta = await fetch('/api/instalacao/' + url, {
        method: 'POST', headers: { 'X-Guia': segredo }, signal: AbortSignal.timeout(8000)
      });
      if (consulta.ok) return consulta.json();
    }
    if (!resposta.ok) throw new Error();
    return resposta.json();
  }

  function exibir(p, evento) {
    const { servico, horario, resultado, mensagem } = evento;
    if (evento.etapa === 'comando') {
      p.linha(nome(servico) + ' · ' + mensagem, horario, resultado);
      return;
    }
    const texto = nome(servico) + ' · ' + rotulos[resultado] + ' · ' + mensagem;
    const etapas = { inicio: 'Início', criacao: 'Criação', vinculo: 'Vínculo', recuperacao: 'Recuperação',
      conta: 'Conta', login: 'Login', banco: 'Banco', teste: 'Teste', limpeza: 'Limpeza', fim: 'Fim', resultado: 'Resultado' };
    const etapa = etapas[evento.etapa];
    p.linha(etapa ? etapa + ' · ' + texto : texto, horario, resultado);
    p.mostrar(texto, horario, 1000);
    const item = p.fila.get(servico);
    if (item) {
      item.textContent = texto;
      item.dataset.resultado = resultado;
    }
  }

  async function acompanhar(p, dados, retomada) {
    let sequencia = 0, ultimo = dados.inicio, aguardando = false;
    while (p === atual && !p.finalizado && Date.now() - dados.inicio < p.limite * 1000) {
      try {
        if (dados.total) {
          const { estado, eventos } = await consultar('reiniciar?acao=estado', dados.segredo);
          if (p !== atual || p.finalizado) return;
          for (const evento of eventos.slice(sequencia)) {
            exibir(p, evento);
            sequencia = evento.sequencia;
          }
          aguardando = false;
          const recente = eventos.at(-1);
          p.mostrar(recente.mensagem, Date.now(), 3000);
          if (estado === 'CONCLUIDO' || estado === 'FALHOU') {
            guardar(null);
            p.parar();
            if (estado === 'CONCLUIDO') {
              location.replace('/instalacao');
            } else {
              status.textContent = 'A recriação falhou. Confira o log antes de tentar outra vez.';
              atualizar();
            }
            return;
          }
        } else {
          const eventos = await consultar('estado?progresso', dados.segredo);
          if (p !== atual || p.finalizado) return;
          for (const evento of eventos.slice(sequencia)) {
            exibir(p, evento);
            sequencia = evento.sequencia;
            ultimo = evento.horario;
          }
          const fim = eventos.at(-1);
          if (fim?.etapa === 'fim') {
            guardar(null);
            for (const [id, item] of p.fila) {
              if (!item.dataset.resultado || item.dataset.resultado === 'executando')
                item.textContent = nome(id) + ' · Sem confirmação. Confira em Serviços.';
            }
            p.parar();
            if (retomada || dados.perdeuContato) atualizar();
            return;
          }
          if (Date.now() - ultimo > 4000 || !fim)
            p.mostrar('Aguardando resposta · ' + (fim?.mensagem || dados.acao), null, 1000);
          else p.mostrar(nome(fim.servico) + ' · ' + rotulos[fim.resultado] + ' · ' + fim.mensagem, ultimo, 1000);
        }
      } catch {
        if (p !== atual || p.finalizado) return;
        if (dados.total) {
          const aviso = 'Aguardando o guia voltar. A exclusão não será reenviada.';
          if (!aguardando) p.linha(aviso, Date.now(), 'executando');
          aguardando = true;
          p.mostrar(aviso, null, 3000);
        } else p.mostrar('Sem comunicação. O resultado ainda não foi confirmado.', null, 3000);
        if (!dados.total) await aguardar(2000);
      }
      await aguardar(dados.total ? 3000 : 1000);
    }
    if (p !== atual || p.finalizado) return;
    const aviso = 'Tempo de espera esgotado. Verifique o resultado sem repetir a operação.';
    p.mostrar(aviso);
    p.linha(aviso, Date.now(), 'acao');
    p.parar(() => {
      dados.inicio = Date.now();
      guardar(dados);
      acompanhar(criar(dados), dados, true);
    });
  }

  function enviar(acao, fila, url, opcoes) {
    const total = url.endsWith('/reiniciar') && !url.includes('chatwoot');
    const segredo = Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('');
    const dados = { inicio: Date.now(), segredo, fila, acao, total };
    guardar(dados);
    const p = criar(dados);
    opcoes.headers = { ...opcoes.headers, 'X-Guia': segredo };
    const pedido = fetch(url, opcoes);
    if (!total) setTimeout(() => acompanhar(p, dados, false), 400);
    return pedido.then(async resposta => {
      if (p === atual && !p.finalizado) {
        if (resposta.status >= 500 && resposta.headers.get('content-type')?.includes('text/html')) {
          dados.perdeuContato = true;
          p.mostrar('Sem comunicação. Aguardando o servidor.');
          if (total) acompanhar(p, dados, true);
        } else if (total && resposta.ok) acompanhar(p, dados, false);
        else if (!resposta.ok && (total || [401, 403, 429].includes(resposta.status))) {
          const erro = await resposta.clone().json().catch(() => ({}));
          if (p !== atual || p.finalizado) return resposta;
          guardar(null);
          const motivo = erro.mensagem || 'HTTP ' + resposta.status + ' · Confira a sessão e tente novamente.';
          p.linha(motivo, Date.now(), 'falha');
          p.mostrar(motivo, Date.now());
          p.parar();
        }
      }
      return resposta;
    }, erro => {
      dados.perdeuContato = true;
      p.mostrar('Sem comunicação. Consultando o resultado sem repetir o pedido.');
      if (total) acompanhar(p, dados, true);
      throw erro;
    });
  }

  async function verificar(id, p) {
    let anterior;
    while (verificacoes.get(id) === p && Date.now() - p.inicio < 120000) {
      try {
        const { estado, horario } = await consultar('estado?prontidao=' + encodeURIComponent(id));
        if (verificacoes.get(id) !== p) return;
        const criar = estado === 'CRIAR' || estado === 'DISPONIVEL' && ['chatwoot', 'mathesar', 'docuseal'].includes(id);
        const texto = estado === 'AGUARDANDO' ? 'Aguardando resposta de ' + nome(id) + '.'
          : nome(id) + ' disponível. ' + (criar ? 'Avance para Senha para criar a conta.'
            : estado === 'VINCULAR' ? 'Vincule a conta existente.' : 'Continue a instalação.');
        if (anterior !== estado) p.linha(texto, horario);
        anterior = estado;
        p.mostrar(texto, horario, 3000);
        if (estado !== 'AGUARDANDO') {
          p.raiz.toggleAttribute('data-avancar-senha', criar);
          p.parar(criar ? () => {
            p.raiz.closest('dialog')?.close();
            avancarParaSenha();
          } : null, 'Voltar para Senha');
          return;
        }
      } catch {
        if (anterior !== 'offline') p.linha('Sem comunicação com o guia.', Date.now());
        anterior = 'offline';
        p.mostrar('Sem comunicação. Disponibilidade desconhecida.', null, 3000);
      }
      await aguardar(3000);
    }
    if (verificacoes.get(id) !== p) return;
    p.mostrar('Limite de espera atingido. Disponibilidade não confirmada.');
    p.parar(() => iniciarVerificacao(id, p.raiz.parentNode, true));
  }

  function iniciarVerificacao(id, celula, repetir = false) {
    let p = verificacoes.get(id);
    if (!p || repetir) {
      p?.parar();
      p = painel(Date.now(), 120, nome(id));
      verificacoes.set(id, p);
      p.mostrar('Verificando ' + nome(id) + '…');
      verificar(id, p);
    }
    celula.replaceChildren(p.raiz);
  }

  return {
    enviar, iniciarVerificacao,
    noDialogo(id, dialogo) {
      const p = verificacoes.get(id);
      if (!p) return;
      const celula = p.raiz.parentNode;
      dialogo.append(p.raiz);
      dialogo.addEventListener('close', () => celula.prepend(p.raiz), { once: true });
    },
    mover() {
      if (atual && !atual.raiz.closest('dialog[open]')) status.before(atual.raiz);
      logs.hospedar();
    },
    limpar(id) {
      verificacoes.get(id)?.parar();
      verificacoes.delete(id);
    },
    retomar() {
      let dados;
      try { dados = JSON.parse(sessionStorage.getItem(chave)); } catch { return; }
      if (!dados || Date.now() - dados.inicio > 3600000) {
        guardar(null);
        return;
      }
      if (dados.total && !dados.encerrada) dados.inicio = Date.now();
      acompanhar(criar(dados), dados, true);
    }
  };
}
