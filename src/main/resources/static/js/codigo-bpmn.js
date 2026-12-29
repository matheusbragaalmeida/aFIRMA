(() => {
  const porId = id => document.getElementById(id);
  const params = new URLSearchParams(location.search);
  const regra = encodeURIComponent(params.get('regra'));
  const no = params.get('etapa');
  const base = '/api/regras-negocio/' + regra;
  const abas = new Map();
  let editor;
  let marcacao;
  let ativa;
  let consulta = 0;
  let itens = [];

  function botao(pai, rotulo, executar) {
    const b = document.createElement('button');
    b.className = 'acao';
    b.type = 'button';
    b.textContent = rotulo;
    b.onclick = executar;
    pai.append(b);
    return b;
  }

  function erro(e) { porId('estado').textContent = e.message; }

  async function ler(caminho) {
    const resposta = await fetch(base + caminho, { cache: 'no-store' });
    if (!resposta.ok) throw new Error(resposta.status === 403 ? 'Acesso restrito à Engenharia.' : 'Fonte indisponível. Confira a sessão e o vínculo.');
    return resposta.json();
  }

  function destacar(linha) {
    const faixa = new monaco.Range(linha, 1, linha, editor.getModel().getLineMaxColumn(linha));
    editor.setPosition(faixa.getStartPosition());
    editor.revealRangeInCenter(faixa);
    marcacao.set([{ range: faixa, options: { isWholeLine: true, className: 'linha-origem' } }]);
    editor.focus();
  }

  async function abrir(item) {
    const atual = ++consulta;
    try {
      const fonte = await ler('/fontes/' + encodeURIComponent(no) + '/' + encodeURIComponent(item.id));
      if (atual !== consulta) return;
      if (ativa) ativa.vista = editor.saveViewState();
      if (!abas.has(fonte.arquivo)) {
        const linguagem = fonte.arquivo.endsWith('.java') ? 'java' : fonte.arquivo.endsWith('.sql') ? 'sql' : 'javascript';
        const modelo = monaco.editor.createModel(fonte.conteudo, linguagem);
        const aba = botao(porId('abas'), fonte.arquivo.split('/').pop(), () => selecionar(abas.get(fonte.arquivo)));
        abas.set(fonte.arquivo, { modelo, aba, fonte });
      }
      abas.get(fonte.arquivo).fonte = fonte;
      selecionar(abas.get(fonte.arquivo));
      destacar(fonte.linha);
    } catch (e) { erro(e); }
  }

  function selecionar(alvo) {
    if (ativa) ativa.vista = editor.saveViewState();
    ativa = alvo;
    for (const entrada of abas.values()) entrada.aba.setAttribute('aria-pressed', String(entrada === ativa));
    editor.setModel(ativa.modelo);
    if (ativa.vista) editor.restoreViewState(ativa.vista);
    porId('estado').textContent = ativa.fonte.arquivo + ' · Fonte da instalação · Somente leitura';
    porId('referencias').replaceChildren();
  }

  function referencias() {
    const palavra = editor.getModel().getWordAtPosition(editor.getPosition())?.word;
    if (!palavra) return;
    porId('contexto').hidden = false;
    document.querySelector('[aria-controls="contexto"]').setAttribute('aria-expanded', 'true');
    const painel = porId('referencias');
    painel.replaceChildren();
    const ocorrencias = editor.getModel().findMatches(palavra, false, false, true, " .,;:(){}[]+-*/=!&|<>?", false, 100);
    for (const { range } of ocorrencias) {
      botao(painel, palavra + ' · linha ' + range.startLineNumber, () => destacar(range.startLineNumber));
    }
  }

  async function iniciar() {
    const catalogo = await ler('/catalogo');
    itens = catalogo.recursos.filter(r => r.disponivel && r.etapas.includes(no) && r.grupo !== 'Telas' && !r.id.startsWith('s-'));
    const entrada = itens.find(r => r.id === params.get('codigo'));
    if (!entrada) throw new Error('Este recurso não está disponível para a sessão atual.');
    porId('origem').textContent = no + ' / ' + entrada.nome;
    porId('no').textContent = no;
    porId('voltar').href += '?' + new URLSearchParams({ regra: params.get('regra'), etapa: no, molde: params.get('molde') || '' });
    editor = monaco.editor.create(porId('codigo'), {
      model: null, theme: 'vs-dark', automaticLayout: true, readOnly: true, domReadOnly: true,
      minimap: { enabled: false }, links: false, ariaLabel: 'Código da atividade'
    });
    marcacao = editor.createDecorationsCollection();
    editor.addAction({ id: 'firma.referencias', label: 'Onde é utilizado neste arquivo', contextMenuGroupId: 'navigation', run: referencias });
    editor.addAction({ id: 'firma.origem', label: 'Voltar ao trecho de origem', contextMenuGroupId: 'navigation', run: () => destacar(ativa.fonte.linha) });
    editor.addAction({ id: 'firma.dados', label: 'Inspecionar dados do nó', contextMenuGroupId: 'navigation', run: () => {
      porId('contexto').hidden = false;
      document.querySelector('[aria-controls="contexto"]').setAttribute('aria-expanded', 'true');
      porId('dados').querySelector('button')?.focus();
    } });
    editor.addAction({ id: 'firma.bpmn', label: 'Ver no BPMN', contextMenuGroupId: 'navigation', run: () => porId('voltar').click() });
    for (const item of itens) {
      const destino = item.grupo === 'Dados' ? 'dados' : 'arquivos';
      const b = botao(porId(destino), item.nome + ' · ' + item.tipo, () => abrir(item));
      b.title = item.local + ' · ' + item.etapas.join(', ');
      if (destino === 'dados') {
        const descricao = document.createElement('p');
        descricao.textContent = item.local + ' · ' + item.etapas.join(', ');
        b.after(descricao);
      }
    }
    await abrir(entrada);
  }

  for (const b of document.querySelectorAll('[aria-controls]')) {
    b.onclick = () => {
      const painel = porId(b.getAttribute('aria-controls'));
      painel.hidden = !painel.hidden;
      b.setAttribute('aria-expanded', String(!painel.hidden));
    };
  }
  document.addEventListener('firma:desconectado', () => {
    consulta++;
    editor?.dispose();
    for (const aba of abas.values()) aba.modelo.dispose();
    document.body.replaceChildren();
    location.replace('/entrar');
  });
  window.MonacoEnvironment = { baseUrl: location.origin + '/js/monaco/' };
  require.config({ paths: { vs: location.origin + '/js/monaco/vs' } });
  require(['vs/editor/editor.main'], () => iniciar().catch(erro), () => erro(new Error('Não foi possível carregar o Monaco.')));
})();
