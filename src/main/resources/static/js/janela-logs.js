function limitarJanela(x, y, largura, altura, telaX, telaY){
  const margem=16;
  let larguraFinal=largura;
  if(telaX<=520) larguraFinal=telaX-margem;
  else larguraFinal=Math.min(Math.max(320, largura), telaX-margem);
  const alturaMax=telaY-margem;
  const alturaFinal=Math.min(Math.max(215, altura), alturaMax);
  const minX=Math.max(8, Math.min(x, Math.min(telaX-larguraFinal-8, telaX-8)));
  const minY=Math.max(8, Math.min(y, Math.min(telaY-alturaFinal-8, telaY-8)));
  return {x:minX,y:minY,largura:larguraFinal,altura:alturaFinal};
}

function posicionarLogs(janela, barra) {
  let quadro = { x: innerWidth - 532, y: innerHeight - 390, largura: 510, altura: 365 };
  let gesto;
  function aplicar() {
    const mini = janela.classList.contains('minimizada');
    const vista = window.visualViewport;
    const largura = vista?.width || innerWidth, altura = vista?.height || innerHeight;
    const q = limitarJanela(quadro.x, quadro.y, mini ? 390 : quadro.largura, quadro.altura, largura, altura);
    janela.style.width = q.largura + 'px';
    janela.style.height = mini ? 'auto' : q.altura + 'px';
    janela.style.left = (q.x + (vista?.offsetLeft || 0)) + 'px';
    janela.style.top = ((mini ? Math.min(Math.max(8, quadro.y), altura - janela.offsetHeight - 8) : q.y)
      + (vista?.offsetTop || 0)) + 'px';
  }
  function alterar(base, lado, dx, dy) {
    const l = window.visualViewport?.width || innerWidth, a = window.visualViewport?.height || innerHeight;
    const mover = !lado;
    const x = lado.includes('w') ? Math.min(base.x + base.largura - 320, Math.max(8, base.x + dx)) : base.x;
    const y = lado.includes('n') ? Math.min(base.y + base.altura - 215, Math.max(8, base.y + dy)) : base.y;
    const w = base.largura + base.x - x + (lado.includes('e') ? Math.min(dx, l - base.x - base.largura - 8) : 0);
    const h = base.altura + base.y - y + (lado.includes('s') ? Math.min(dy, a - base.y - base.altura - 8) : 0);
    const mini = minimizada();
    const novo = limitarJanela(x + (mover ? dx : 0), y + (mover ? dy : 0), w, h, l, a);
    if (mini) {
      quadro.x = novo.x;
      quadro.y = Math.max(8, Math.min(a - janela.offsetHeight - 8, base.y + dy));
    } else quadro = novo;
    aplicar();
  }
  function minimizada() { return janela.classList.contains('minimizada'); }
  function atual() {
    return { x: janela.offsetLeft - (window.visualViewport?.offsetLeft || 0), y: janela.offsetTop - (window.visualViewport?.offsetTop || 0),
      largura: janela.offsetWidth, altura: janela.offsetHeight };
  }
  janela.addEventListener('pointerdown', e => {
    if (!e.isPrimary || e.button !== 0 || e.target.closest('button')) return;
    const lado = e.target.dataset.borda;
    if (!lado && !barra.contains(e.target)) return;
    e.preventDefault();
    gesto = { id: e.pointerId, lado: lado || '', x: e.clientX, y: e.clientY, base: atual() };
    janela.setPointerCapture(e.pointerId);
  });
  janela.addEventListener('pointermove', e => {
    if (gesto?.id === e.pointerId) alterar(gesto.base, gesto.lado, e.clientX - gesto.x, e.clientY - gesto.y);
  });
  janela.addEventListener('lostpointercapture', e => { if (gesto?.id === e.pointerId) gesto = null; });
  barra.addEventListener('keydown', e => {
    if (e.target !== barra || !['ArrowLeft', 'ArrowRight', 'ArrowDown', 'ArrowUp'].includes(e.key)) return;
    e.preventDefault();
    if (e.shiftKey && minimizada()) return;
    alterar(atual(), e.shiftKey ? 'se' : '', (e.key === 'ArrowRight' ? 16 : e.key === 'ArrowLeft' ? -16 : 0),
      (e.key === 'ArrowDown' ? 16 : e.key === 'ArrowUp' ? -16 : 0));
  });
  window.addEventListener('resize', aplicar);
  window.visualViewport?.addEventListener('resize', aplicar);
  window.visualViewport?.addEventListener('scroll', aplicar);
  return aplicar;
}

function montarJanelaLogs() {
  const janela = document.getElementById('janela-logs');
  const barra = janela.querySelector('.barra-logs');
  const eventos = janela.querySelector('ol');
  const estado = janela.querySelector('.estado-logs');
  const tempo = janela.querySelector('.tempo-logs');
  const pendentes = janela.querySelector('.pendencias-logs');
  const minimizar = janela.querySelector('[data-minimizar]');
  const restaurar = janela.querySelector('[data-restaurar]');
  const recentes = janela.querySelector('[data-recentes]');
  for (const lado of ['n', 's', 'e', 'w', 'nw', 'ne', 'sw', 'se']) {
    const alvo = document.createElement('div');
    alvo.dataset.borda = lado;
    janela.append(alvo);
  }
  const aplicar = posicionarLogs(janela, barra);
  let origem, fonte, leitura = 0, novos = 0, seguir = true;
  eventos.classList.add('historico-instalacao');
  const ativa = () => eventos.parentNode !== janela || !janela.hidden && !janela.classList.contains('minimizada');
  function mostrarLeitura() {
    if (!ativa()) return;
    eventos.scrollTop = seguir ? eventos.scrollHeight : leitura;
    recentes.hidden = seguir;
    if (seguir) {
      pendentes.textContent = '';
      novos = 0;
    }
  }
  eventos.addEventListener('scroll', () => {
    if (!ativa()) return;
    leitura = eventos.scrollTop;
    seguir = eventos.scrollHeight - eventos.clientHeight - leitura < 12;
    recentes.hidden = seguir;
    if (seguir) mostrarLeitura();
  });
  recentes.onclick = () => {
    seguir = true;
    mostrarLeitura();
    eventos.focus({ preventScroll: true });
  };
  function recolher(sim) {
    janela.classList.toggle('minimizada', sim);
    minimizar.hidden = sim;
    restaurar.hidden = !sim;
    aplicar();
    mostrarLeitura();
  }
  minimizar.onclick = () => { recolher(true); restaurar.focus({ preventScroll: true }); };
  restaurar.onclick = () => { recolher(false); minimizar.focus({ preventScroll: true }); };
  janela.querySelector('[data-fechar]').onclick = () => {
    janela.hidden = true;
    hospedar();
    const voltar = [origem, atalho, fonte].find(b => b?.getClientRects().length && (!janela.closest('dialog') || b.closest('dialog[open]')));
    voltar?.focus({ preventScroll: true });
  };

  // O diálogo modal torna o restante da página inerte. Leve a janela e o acesso
  // para dentro dele até o fechamento, sem desbloquear o formulário.
  const atalho = document.createElement('button');
  atalho.type = 'button';
  atalho.className = 'botao-carteira acesso-logs';
  atalho.textContent = 'Ver logs';
  atalho.onclick = () => abrir(atalho);
  function hospedar() {
    const dialogo = document.querySelector('dialog:modal');
    const destino = dialogo || document.body;
    if (janela.hidden && fonte) {
      const rodape = dialogo || document.getElementById('instalacao-estado').parentNode;
      if (atalho.parentNode !== rodape) {
        if (dialogo) dialogo.append(eventos, atalho);
        else document.getElementById('instalacao-estado').before(eventos, atalho);
        eventos.scrollTop = eventos.scrollHeight;
      }
    } else {
      atalho.remove();
      if (eventos.parentNode !== janela) recentes.before(eventos);
    }
    if (destino !== janela.parentNode) {
      destino.append(janela);
      aplicar();
      mostrarLeitura();
    }
  }
  const observador = new MutationObserver(hospedar);
  observador.observe(document.body, { subtree: true, attributes: true, attributeFilter: ['open'] });
  function abrir(botao) {
    origem = botao;
    janela.hidden = false;
    hospedar();
    recolher(false);
    barra.focus({ preventScroll: true });
  }
  new ResizeObserver(mostrarLeitura).observe(eventos);
  return {
    abrir,
    hospedar,
    iniciar(acesso, nova) {
      if (nova) {
        eventos.replaceChildren();
        leitura = novos = 0;
        seguir = true;
        atalho.textContent = 'Ver logs';
      }
      if (nova || !fonte) {
        origem = acesso;
        janela.hidden = false;
        recolher(false);
      }
      fonte = acesso;
      queueMicrotask(hospedar);
    },
    estado(texto, acesso) {
      fonte = acesso;
      estado.textContent = texto;
      estado.title = texto;
    },
    tempo(texto, acesso) {
      if (fonte === acesso) tempo.textContent = texto;
    },
    linha(texto, resultado) {
      const item = document.createElement('li');
      item.textContent = texto;
      if (resultado) item.dataset.resultado = resultado;
      eventos.append(item);
      if (resultado === 'acao' || resultado === 'falha') atalho.textContent = 'Ver logs · Atenção';
      if (!ativa() || !seguir) pendentes.textContent = '+' + (++novos);
      mostrarLeitura();
    }
  };
}
