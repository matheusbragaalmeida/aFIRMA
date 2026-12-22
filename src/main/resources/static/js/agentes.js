(() => {
  const dados = [...document.getElementById('cadastros').content.children].map(({ dataset: a }) => ({
    ...a, canais: [a.chat === 'true' && 'Chat interno', a.whatsapp === 'true' && 'WhatsApp'].filter(Boolean).join(', ')
  }));
  const editor = document.getElementById('editor');
  const form = document.getElementById('cadastro');
  const aviso = form.querySelector('[role=alert]');
  const botoes = [...form.querySelectorAll('button')];
  let atual;
  let enviando = false;

  function abrir(agente = {}) {
    atual = agente;
    form.reset();
    aviso.textContent = '';
    document.getElementById('titulo').textContent = agente.id ? 'Editar agente' : 'Novo agente';
    for (const campo of form.querySelectorAll('[name]')) {
      if (campo.type === 'checkbox') campo.checked = agente[campo.name] === 'true';
      else campo.value = agente[campo.name] ?? '';
    }
    const ativo = agente.estado === 'ATIVO';
    form.querySelector('[value=PAUSADO]').hidden = !ativo;
    form.querySelector('[value=ATIVO]').textContent = ativo ? 'Salvar ativo' : 'Ativar';
    editor.showModal();
  }

  editor.addEventListener('cancel', e => { if (enviando) e.preventDefault(); });
  form.querySelector('.af-detalhes-fechar').onclick = () => editor.close();
  form.onsubmit = async e => {
    e.preventDefault();
    if (enviando || !e.submitter) return;
    const campos = new FormData(form);
    const item = { ...Object.fromEntries(campos), estado: e.submitter.value,
      id: atual.id ?? null, versao: atual.versao ?? null,
      chat: campos.has('chat'), whatsapp: campos.has('whatsapp'),
      temperatura: campos.get('temperatura') === '' ? null : Number(campos.get('temperatura')) };
    enviando = true;
    botoes.forEach(b => b.disabled = true);
    aviso.textContent = item.estado === 'ATIVO' ? 'Validando cadastro e n8n…' : 'Salvando…';
    try {
      const resposta = await fetch('/afirma/agentes', { method: 'POST',
        headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(item) });
      if (resposta.ok && !resposta.redirected) return location.reload();
      const erro = await resposta.json().catch(() => ({}));
      aviso.textContent = erro.mensagem || 'Confira os dados e a sessão de administrador.';
    } catch {
      aviso.textContent = 'Conexão interrompida. Confira a grade antes de repetir.';
    } finally {
      enviando = false;
      botoes.forEach(b => b.disabled = false);
    }
  };

  FirmaTrator.montar({
    elemento: '#tabela-agentes', rotulo: 'Agentes', storageId: 'firma-agentes', dados,
    colunas: ['Nome', 'Estado', 'Provedor', 'Modelo', 'Canais'].map(nome => ({ id: nome.toLowerCase(), nome })),
    textos: { vazio: 'Nenhum agente cadastrado. Use Novo agente para começar.',
      semResultados: 'Nenhum agente encontrado. Confira os filtros.' },
    recursos: { selecao: false, edicao: false, detalhes: false, filtrosSalvos: false },
    renderAcoes(item, celula) {
      FirmaTrator.preencherAcoes(celula, FirmaTabela.botaoAcao('editar', 'Editar ' + item.nome, () => abrir(item)));
    },
    templates: { comandos: '#comandos-agentes', rodape: '#rodape-agentes' }
  });
  document.addEventListener('click', e => { if (e.target.closest('#novo-agente')) abrir(); });
  FirmaTrator.configurarLargura(document.getElementById('pagina-agentes'),
    document.getElementById('alternar-largura-agentes'), 'firma-agentes-largura', 'TRATOR AGENTES');
})();
