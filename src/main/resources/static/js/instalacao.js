(() => {
  const formulario = document.getElementById('instalacao-form');
  const status = document.getElementById('instalacao-estado');
  const reiniciar = document.getElementById('instalacao-reiniciar');
  const resultado = document.getElementById('instalacao-resultado');
  const lista = document.getElementById('instalacao-servicos');
  const entrar = document.getElementById('instalacao-entrar');
  const cadastro = document.getElementById('cadastro');
  const android = document.getElementById('android');
  const whatsapp = document.getElementById('whatsapp');
  const senhas = document.getElementById('senhas');
  const avancar = document.getElementById('instalacao-avancar');
  const voltar = document.getElementById('instalacao-voltar');
  const navegacao = document.getElementById('instalacao-navegacao');
  const passos = navegacao.querySelectorAll('.modulo-wizard');
  const olho = senhas.querySelector('[data-visibilidade-senha]');
  const painelPasskey = document.getElementById('instalacao-passkey');
  const botaoPasskey = document.getElementById('instalacao-cadastrar-passkey');
  let servicosProntos = false;
  let retomarContas = false;
  let apenasMaily = false;
  let resumoPendencias = '';
  let n8nSalvo = null;
  let concluida = false;
  const passoCadastro = 0;
  const passoSenhas = 1;
  const passoSms = 2;
  const passoWhatsapp = 3;
  const passoPasskey = 4;
  let etapaAtual = passoCadastro;
  let pularAndroid = false;
  const pular = document.getElementById('instalacao-pular-android');
  const usuarioSms = document.getElementById('usuarioSms');
  const senhaSms = document.getElementById('senhaSms');
  const olhoSms = android.querySelector('[data-visibilidade-senha]');
  const enderecoSms = document.getElementById('instalacao-sms-endereco');
  const estadoCopia = document.getElementById('instalacao-sms-copia');

  const testarSms = document.getElementById('instalacao-testar-sms');
  const estadoTesteSms = document.getElementById('instalacao-sms-teste-estado');
  let alteracaoSms = 0;
  let smsJaVinculado = false;

  if (testarSms) {
    for (const campo of [usuarioSms, senhaSms]) {
      campo.addEventListener('input', () => {
        pularAndroid = false;
        usuarioSms.required = true;
        senhaSms.required = !smsJaVinculado || campo === usuarioSms;
        alteracaoSms++;
        estadoTesteSms.textContent = '';
      });
    }

    testarSms.addEventListener('click', async () => {
      const usuario = usuarioSms.value.trim();
      const senha = senhaSms.value;
      if (!usuario || !senha.trim()) {
        estadoTesteSms.textContent = 'Cole o Username e o Password exibidos no SMS Gateway.';
        (usuario ? senhaSms : usuarioSms).focus();
        return;
      }
      const tentativa = alteracaoSms;
      testarSms.disabled = true;
      estadoTesteSms.textContent = 'Testando a conexão com o SMS Gateway...';
      try {
        const resposta = await fetch('/api/instalacao/sms', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ usuarioSms: usuario, senhaSms: senha })
        });
        if (tentativa !== alteracaoSms) return;
        if (resposta.status === 429) {
          estadoTesteSms.textContent = 'Aguarde um momento antes de testar novamente.';
          return;
        }
        const retorno = await resposta.json();
        estadoTesteSms.textContent = retorno.mensagem || retorno.detail || 'Não foi possível confirmar a conexão.';
      } catch {
        if (tentativa === alteracaoSms) estadoTesteSms.textContent = 'Não foi possível testar a conexão. Tente novamente.';
      } finally {
        testarSms.disabled = false;
      }
    });
  }

  android.querySelectorAll('[data-copiar-sms]').forEach(botao => {
    botao.addEventListener('click', async () => {
      const campo = document.getElementById(botao.dataset.copiarSms);
      try {
        await navigator.clipboard.writeText(campo.value);
        estadoCopia.textContent = 'Copiado.';
      } catch {
        campo.focus();
        campo.select();
        estadoCopia.textContent = 'Texto selecionado. Use o comando de copiar do navegador.';
      }
    });
  });

  const abrirVinculo = document.getElementById('instalacao-abrir-vinculo-chatwoot');
  const vinculo = document.getElementById('instalacao-vinculo-chatwoot');
  const escolherOrganizacao = document.getElementById('chatwoot-organizacoes');
  const estadoVinculo = document.getElementById('chatwoot-vinculo-estado');
  const botaoVincular = vinculo.querySelector('button[type=submit]');
  let chatwootBloqueado = false;

  function fecharVinculo() {
    vinculo.hidden = true;
    vinculo.reset();
    estadoVinculo.textContent = '';
    escolherOrganizacao.hidden = true;
    vinculo.elements.organizacao.disabled = true;
    vinculo.elements.organizacao.replaceChildren();
    abrirVinculo.setAttribute('aria-expanded', 'false');
  }

  abrirVinculo.addEventListener('click', () => {
    vinculo.hidden = false;
    abrirVinculo.setAttribute('aria-expanded', 'true');
    vinculo.elements.email.focus();
  });

  document.getElementById('chatwoot-vinculo-cancelar').addEventListener('click', () => {
    fecharVinculo();
    abrirVinculo.focus();
  });

  vinculo.addEventListener('submit', async evento => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(vinculo));
    if (dados.organizacao) dados.organizacao = Number(dados.organizacao);
    const campos = vinculo.querySelector('fieldset');
    campos.disabled = botaoVincular.disabled = true;
    estadoVinculo.textContent = 'Confirmando acesso ao Chatwoot...';
    try {
      const resposta = await fetch('/api/instalacao/chatwoot', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(dados)
      });
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || 'Não foi possível vincular a conta.');
      if (vinculo.hidden) return;
      if (retorno.situacao) {
        fecharVinculo();
        apresentar(retorno.situacao, false);
        return;
      }
      const seletor = vinculo.elements.organizacao;
      seletor.replaceChildren(new Option('Selecione uma organização', ''),
        ...retorno.organizacoes.map(organizacao => new Option(organizacao.nome, organizacao.id)));
      seletor.disabled = escolherOrganizacao.hidden = false;
      estadoVinculo.textContent = 'Escolha a organização que deseja vincular.';
      campos.disabled = false;
      seletor.focus();
    } catch (erro) {
      if (!vinculo.hidden) {
        estadoVinculo.textContent = erro.message;
        vinculo.elements.senha.value = '';
        vinculo.elements.organizacao.replaceChildren();
        escolherOrganizacao.hidden = vinculo.elements.organizacao.disabled = true;
      }
    } finally {
      campos.disabled = botaoVincular.disabled = false;
    }
  });

  const abrirReinicioChatwoot = document.getElementById('instalacao-reiniciar-chatwoot');
  const janelaReinicioChatwoot = document.getElementById('chatwoot-reinicio');
  const formularioReinicioChatwoot = document.getElementById('chatwoot-reinicio-form');
  const confirmacaoChatwoot = formularioReinicioChatwoot.elements.texto;
  const estadoReinicioChatwoot = document.getElementById('chatwoot-reinicio-estado');
  const apagarChatwoot = formularioReinicioChatwoot.querySelector('button[type=submit]');
  const cancelarReinicioChatwoot = document.getElementById('chatwoot-reinicio-cancelar');

  abrirReinicioChatwoot.addEventListener('click', () => {
    formularioReinicioChatwoot.reset();
    apagarChatwoot.disabled = true;
    estadoReinicioChatwoot.textContent = '';
    janelaReinicioChatwoot.showModal();
  });

  confirmacaoChatwoot.addEventListener('input', () => {
    apagarChatwoot.disabled = confirmacaoChatwoot.value !== 'APAGAR CHATWOOT';
  });

  cancelarReinicioChatwoot.addEventListener('click', () => janelaReinicioChatwoot.close());
  janelaReinicioChatwoot.addEventListener('cancel', evento => {
    if (confirmacaoChatwoot.disabled) evento.preventDefault();
  });

  formularioReinicioChatwoot.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (confirmacaoChatwoot.value !== 'APAGAR CHATWOOT' || confirmacaoChatwoot.disabled) return;
    apagarChatwoot.disabled = cancelarReinicioChatwoot.disabled = confirmacaoChatwoot.disabled = true;
    estadoReinicioChatwoot.textContent = 'Apagando os dados do Chatwoot local...';
    try {
      const resposta = await fetch('/api/instalacao/chatwoot/reiniciar', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ texto: confirmacaoChatwoot.value })
      });
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || 'Não foi possível reiniciar o Chatwoot.');
      janelaReinicioChatwoot.close();
      fecharVinculo();
      apresentar(retorno, false);
      status.textContent = 'Chatwoot reiniciado. Informe a senha do guia para criar a nova conta.';
    } catch (erro) {
      estadoReinicioChatwoot.textContent = erro.message;
    } finally {
      apagarChatwoot.disabled = cancelarReinicioChatwoot.disabled = confirmacaoChatwoot.disabled = false;
    }
  });

  const whatsappQr = document.getElementById('instalacao-whatsapp-qr');
  const whatsappEstado = document.getElementById('instalacao-whatsapp-estado');
  const whatsappConectar = document.getElementById('instalacao-whatsapp-conectar');
  const whatsappPular = document.getElementById('instalacao-whatsapp-pular');
  let whatsappConectado = false;
  let consultaWhatsapp;
  let geracaoWhatsapp = 0;

  async function solicitarWhatsapp(acao) {
    const resposta = await fetch('/api/instalacao/whatsapp', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ acao })
    });
    const dados = await resposta.json();
    if (!resposta.ok) throw new Error(dados.mensagem || 'Não foi possível consultar o WhatsApp.');
    return dados;
  }

  function pararConsultaWhatsapp() {
    clearTimeout(consultaWhatsapp);
    geracaoWhatsapp++;
    whatsappQr.hidden = true;
    whatsappQr.removeAttribute('src');
    whatsappConectar.disabled = false;
  }

  async function consultarWhatsapp(acao, geracao) {
    whatsappConectar.disabled = true;
    try {
      const dados = await solicitarWhatsapp(acao);
      if (geracao !== geracaoWhatsapp) return;
      whatsappConectado = dados.estado === 'CONECTADO';
      whatsappQr.hidden = !dados.qr;
      if (dados.qr) {
        if (whatsappQr.getAttribute('src') !== dados.qr) whatsappQr.src = dados.qr;
      } else whatsappQr.removeAttribute('src');
      if (whatsappConectado) {
        whatsappEstado.textContent = 'WhatsApp conectado.';
        whatsappConectar.hidden = whatsappPular.hidden = true;
      } else if (dados.estado === 'CONECTANDO' || dados.estado === 'QR_PENDENTE') {
        whatsappEstado.textContent = dados.qr ? 'Leia o QR code com o WhatsApp.' : 'Aguardando o QR code...';
        consultaWhatsapp = setTimeout(() => consultarWhatsapp('ESTADO', geracao), 3000);
      } else {
        whatsappEstado.textContent = dados.erro || 'WhatsApp desconectado. Gere um novo QR code.';
        whatsappConectar.disabled = false;
      }
    } catch (erro) {
      if (geracao !== geracaoWhatsapp) return;
      whatsappEstado.textContent = erro.message;
      whatsappQr.hidden = true;
      whatsappConectar.disabled = false;
    }
  }

  whatsappConectar.addEventListener('click', () => {
    whatsappEstado.textContent = 'Aguardando o QR code...';
    consultarWhatsapp('CONECTAR', ++geracaoWhatsapp);
  });

  whatsappPular.addEventListener('click', () => {
    pararConsultaWhatsapp();
    whatsappConectado = false;
    whatsappEstado.textContent = 'WhatsApp não configurado.';
    solicitarWhatsapp('PULAR').catch(() => {});
    avancar.focus();
  });

  const modo = document.getElementById('n8n-modo');
  const endereco = document.getElementById('n8n-endereco');
  const testar = document.getElementById('n8n-testar');
  const aviso = document.getElementById('n8n-estado');
  let tentativaN8n = 0;
  let confirmado = false;

  function escolhaN8n() {
    return { modo: modo.value, endereco: modo.value === 'EXTERNO' ? endereco.value.trim() : null };
  }

  function atualizarN8n() {
    if (modo.value === 'EXTERNO' && /[@?#]/.test(endereco.value)) {
      endereco.value = '';
      aviso.textContent = 'Informe somente o domínio do n8n, sem dados de acesso.';
    } else {
      aviso.textContent = '';
    }
    tentativaN8n++;
    confirmado = false;
    testar.disabled = false;
    testar.hidden = modo.value === 'DEPOIS';
    endereco.disabled = document.getElementById('n8n-origem').hidden = modo.value !== 'EXTERNO';
    endereco.required = !endereco.disabled;
    if (endereco.disabled) endereco.value = '';
    document.getElementById('n8n-ajuda').textContent = {
      DEPOIS: 'Você pode continuar a instalação sem o n8n.',
      LOCAL: 'Use o serviço iniciado com o complemento local do n8n.',
      EXTERNO: 'Informe apenas o domínio HTTPS público, sem caminho, parâmetros ou credenciais.'
    }[modo.value];
  }

  async function verificarN8n() {
    if (testar.disabled || !endereco.reportValidity()) return;
    const tentativa = ++tentativaN8n;
    confirmado = false;
    testar.disabled = true;
    aviso.textContent = 'Testando a conexão com o n8n…';
    try {
      const resposta = await fetch('/api/instalacao/n8n', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(escolhaN8n())
      });
      if (tentativa !== tentativaN8n) return;
      confirmado = resposta.status === 204;
      aviso.textContent = confirmado ? 'Conexão com o n8n confirmada.'
        : resposta.status === 429 ? 'Aguarde um momento antes de testar novamente.'
        : modo.value === 'LOCAL' ? 'Confira se o complemento local do n8n está ativo e tente novamente.'
        : 'Confira o domínio HTTPS público e a disponibilidade do n8n. Tente novamente.';
      if (etapaAtual === passoSenhas) aviso.scrollIntoView({ block: 'nearest' });
      return confirmado;
    } catch {
      if (tentativa === tentativaN8n) aviso.textContent = 'Falha de conexão. Tente novamente.';
    } finally {
      if (tentativa === tentativaN8n) testar.disabled = false;
    }
  }

  modo.addEventListener('change', atualizarN8n);
  endereco.addEventListener('input', atualizarN8n);
  testar.addEventListener('click', verificarN8n);

  const paineis = [cadastro.closest('section'), senhas.closest('section'), android.closest('section'), whatsapp.closest('section'), painelPasskey];

  function mostrarPasso(passo, navegar = true) {
    if (etapaAtual === passoSenhas && passo !== passoSenhas) ocultarSenha();
    if (etapaAtual === passoWhatsapp && passo !== passoWhatsapp) pararConsultaWhatsapp();
    if (etapaAtual === passoSms && passo !== passoSms) ocultarSenha(olhoSms);
    etapaAtual = passo;
    abrirVinculo.hidden = passo !== passoSenhas || !chatwootBloqueado;
    abrirReinicioChatwoot.hidden = abrirVinculo.hidden || abrirReinicioChatwoot.dataset.disponivel !== 'true';
    if (abrirVinculo.hidden) fecharVinculo();
    cadastro.disabled = passo !== passoCadastro;
    android.disabled = passo !== passoSms;
    whatsapp.disabled = passo !== passoWhatsapp;
    senhas.disabled = passo !== passoSenhas;
    const painel = paineis[passo];
    for (const seguinte of paineis.slice(passo + 1)) seguinte.hidden = true;
    painel.hidden = false;
    painel.querySelector('.etapa').append(status, entrar, reiniciar);
    avancar.hidden = passo === passoPasskey;
    botaoPasskey.hidden = passo !== passoPasskey;
    voltar.disabled = passo === passoCadastro;
    avancar.textContent = concluida ? 'ABRIR TRATOR →' : passo < passoWhatsapp ? 'AVANÇAR →' : 'CONFIGURAR CONTAS →';
    if (retomarContas || apenasMaily) {
      if (passo === passoCadastro) avancar.textContent = 'RETOMAR →';
      if (passo === passoSenhas) avancar.textContent = 'TENTAR NOVAMENTE →';
      status.textContent = passo === passoCadastro || passo === passoSenhas ? resumoPendencias : '';
    }
    passos.forEach((modulo, indice) => {
      modulo.classList.toggle('ativo', indice === passo);
      modulo.classList.toggle('inativo', indice !== passo);
      if (indice === passo) modulo.setAttribute('aria-current', 'step');
      else modulo.removeAttribute('aria-current');
    });
    if (navegar) {
      painel.focus({ preventScroll: true });
      painel.scrollIntoView({ block: 'start' });
    }
  }

  function ocultarSenha(botao = olho) {
    if (botao?.getAttribute('aria-pressed') === 'true') botao.click();
  }

  pular.addEventListener('click', () => {
    pularAndroid = true;
    if (senhaSms) {
      ocultarSenha(olhoSms);
      usuarioSms.required = senhaSms.required = false;
      senhaSms.value = '';
      alteracaoSms++;
      estadoTesteSms.textContent = '';
    }
    mostrarPasso(passoWhatsapp);
  });

  voltar.addEventListener('click', () => {
    ocultarSenha();
    const anterior = paineis.findLastIndex((painel, indice) => indice < etapaAtual && !painel.hidden);
    mostrarPasso(anterior);
  });
  const nomes = { firma: 'aFIRMA', docuseal: 'DocuSeal', chatwoot: 'Chatwoot', mathesar: 'Mathesar', maily: 'Maily', sms: 'SMS Gateway', whatsapp: 'WhatsApp', n8n: 'n8n' };

  function apresentar(dados, abertura) {
    if (dados.concluida && !abertura) {
      location.replace('/afirma/trator');
      return;
    }
    const cadastroGravado = !!dados.cadastro;
    servicosProntos = dados.servicosProntos;
    chatwootBloqueado = dados.etapas.some(etapa => etapa.servico === 'chatwoot' && etapa.estado === 'BLOQUEADO');
    concluida = dados.concluida;
    reiniciar.hidden = reiniciar.dataset.disponivel !== 'true' || !cadastroGravado;
    navegacao.hidden = false;
    resultado.hidden = !cadastroGravado;
    resultado.open = cadastroGravado && !dados.servicosProntos;
    const n8n = dados.etapas.find(etapa => etapa.servico === 'n8n');
    if (n8n) {
      modo.value = n8n.estado === 'DISPENSADO' ? 'DEPOIS' : n8n.identificador === 'LOCAL' ? 'LOCAL' : 'EXTERNO';
      atualizarN8n();
      if (modo.value === 'EXTERNO') endereco.value = n8n.identificador;
    }
    const sms = dados.etapas.find(etapa => etapa.servico === 'sms');
    if (sms?.estado === 'DISPENSADO' || !enderecoSms) {
      pularAndroid = true;
      if (usuarioSms) usuarioSms.required = senhaSms.required = false;
    }
    smsJaVinculado = sms?.estado === 'PRONTO';
    if (smsJaVinculado && usuarioSms) {
      usuarioSms.value = sms.identificador || '';
      senhaSms.value = '';
      senhaSms.required = false;
    }
    const smsBloqueado = sms?.estado === 'BLOQUEADO' && enderecoSms;
    n8nSalvo = n8n ? JSON.stringify(escolhaN8n()) : null;
    confirmado = n8n?.estado === 'PRONTO';
    const pendentes = dados.etapas.filter(e => e.servico !== 'firma'
      && (e.estado === 'BLOQUEADO' || e.estado === 'PENDENTE'));
    retomarContas = cadastroGravado && !servicosProntos && !!n8n
      && !pendentes.some(e => ['sms', 'whatsapp', 'n8n'].includes(e.servico));
    apenasMaily = cadastroGravado && pendentes.length === 1 && pendentes[0].servico === 'maily';
    resumoPendencias = retomarContas
      ? 'Cadastro salvo. Falta confirmar: ' + pendentes.map(e => nomes[e.servico]).join(', ')
        + '. Os serviços prontos serão mantidos.' : '';
    if (apenasMaily) resumoPendencias = 'Só falta abrir o editor do Maily. Clique em Retomar para verificar novamente, sem informar a senha.';
    mostrarPasso(abertura || apenasMaily ? passoCadastro : servicosProntos ? passoPasskey : passoSenhas, !abertura);
    if (dados.cadastro) {
      for (const [nome, valor] of Object.entries(dados.cadastro)) {
        const campo = formulario.elements[nome];
        campo.value = valor;
        campo.readOnly = nome !== 'usuarioLogin' || dados.etapas.some(etapa => etapa.estado === 'PRONTO'
          && etapa.servico === 'mathesar');
      }
    }
    const etapas = dados.etapas.filter(etapa => etapa.servico !== 'firma'
      && (etapa.estado !== 'PENDENTE' || etapa.motivo || etapa.servico === 'chatwoot'));
    etapas.sort((a, b) => Number(pendentes.includes(b)) - Number(pendentes.includes(a)));
    lista.replaceChildren(...etapas.map(etapa => {
      const item = document.createElement('li');
      const estado = { PRONTO: 'Pronto', PENDENTE: 'Pendente', BLOQUEADO: 'A confirmar', DISPENSADO: 'Não configurado' };
      const nome = document.createElement('strong');
      nome.textContent = nomes[etapa.servico];
      item.append(nome, ' · ' + estado[etapa.estado]);
      const descricao = etapa.motivo || (etapa.servico === 'chatwoot' && etapa.estado === 'PENDENTE'
        ? 'Informe a senha do guia e clique em Configurar contas.' : null);
      if (descricao) {
        const motivo = document.createElement('p');
        motivo.textContent = descricao;
        item.append(motivo);
      }
      if (lista.dataset[etapa.servico]) {
        const link = document.createElement('a');
        link.href = lista.dataset[etapa.servico];
        link.textContent = 'Abrir ' + nomes[etapa.servico];
        link.target = '_blank';
        link.rel = 'noopener';
        item.append(' ', link);
      }
      return item;
    }));
    status.textContent = !abertura && smsBloqueado ? sms.motivo
      : apenasMaily && !abertura ? 'O Maily ainda não respondeu. Aguarde alguns segundos e clique em Retomar.' : resumoPendencias;
  }

  async function executar(caminho, dados, abertura = false) {
    const voltarDesativado = voltar.disabled;
    avancar.disabled = voltar.disabled = reiniciar.disabled = true;
    status.textContent = caminho ? 'Consultando a instalação...' : 'Confirmando os serviços pendentes…';
    try {
      const resposta = await fetch('/api/instalacao' + caminho, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(dados)
      });
      entrar.hidden = resposta.status !== 401;
      if (!entrar.hidden) {
        mostrarPasso(passoCadastro, false);
        navegacao.hidden = true;
        reiniciar.hidden = true;
        status.textContent = 'Entre como administrador para continuar a instalação.';
        return;
      }
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || 'A FIRMA recusou a operação.');
      voltar.disabled = voltarDesativado;
      apresentar(retorno, abertura);
    } catch (erro) {
      if (abertura) mostrarPasso(passoCadastro, false);
      else if (etapaAtual === passoWhatsapp) mostrarPasso(passoSenhas);
      voltar.disabled = voltarDesativado;
      status.textContent = erro.message;
      if (!abertura && !concluida) reiniciar.hidden = reiniciar.dataset.disponivel !== 'true';
    } finally {
      avancar.disabled = reiniciar.disabled = false;
      ocultarSenha();
      formulario.elements.senha.value = '';
    }
  }

  async function enviarPasskey(caminho, dados) {
    const resposta = await fetch('/api/instalacao/passkey' + caminho, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(dados)
    });
    if (!resposta.ok) throw new Error('Não foi possível cadastrar a passkey. Tente novamente.');
    return resposta;
  }

  botaoPasskey.addEventListener('click', async () => {
    if (!window.PublicKeyCredential?.parseCreationOptionsFromJSON) {
      status.textContent = 'Abra a instalação em um navegador compatível com passkeys.';
      reiniciar.hidden = reiniciar.dataset.disponivel !== 'true';
      return;
    }
    botaoPasskey.disabled = true;
    status.textContent = 'Confirme o cadastro no Bitwarden.';
    try {
      const resposta = await enviarPasskey('/opcoes', {});
      const publicKey = PublicKeyCredential.parseCreationOptionsFromJSON(await resposta.json());
      const credencial = await navigator.credentials.create({ publicKey });
      await enviarPasskey('', { credential: credencial.toJSON(), label: 'Passkey da aFIRMA' });
      await executar('/estado', {});
    } catch (erro) {
      status.textContent = erro.name === 'NotAllowedError'
        ? 'Cadastro cancelado ou expirado. Tente novamente.' : erro.message;
      reiniciar.hidden = reiniciar.dataset.disponivel !== 'true';
    } finally {
      botaoPasskey.disabled = false;
    }
  });

  reiniciar.addEventListener('click', async () => {
    const confirmacao = 'Apagar todos os dados da FIRMA e dos serviços deste ambiente local e voltar ao início?';
    if (!window.confirm(confirmacao)) return;
    reiniciar.disabled = avancar.disabled = voltar.disabled = true;
    status.textContent = 'Limpando o ambiente local. A página vai reabrir quando os serviços voltarem.';
    try {
      const resposta = await fetch('/api/instalacao/reiniciar', { method: 'POST' });
      if (!resposta.ok) throw new Error('Não foi possível iniciar a limpeza do ambiente.');
      for (let tentativa = 0; tentativa < 100; tentativa++) {
        await new Promise(resolver => setTimeout(resolver, 3000));
        const consulta = await fetch('/api/instalacao/reiniciar?acao=estado', { method: 'POST' }).catch(() => null);
        if (!consulta?.ok) continue;
        const retorno = await consulta.json();
        if (retorno.estado === 'FALHOU') throw new Error('A limpeza falhou. Você pode tentar novamente.');
        if (retorno.estado === 'CONCLUIDO') {
          location.reload();
          return;
        }
      }
      throw new Error('O ambiente ainda não voltou. Aguarde e recarregue a página.');
    } catch (erro) {
      status.textContent = erro.message;
      reiniciar.disabled = avancar.disabled = false;
      voltar.disabled = etapaAtual === passoCadastro;
    }
  });

  executar('/estado', {}, true);
  formulario.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (etapaAtual === passoCadastro && concluida) {
      location.replace('/afirma/trator');
      return;
    }
    if (etapaAtual === passoCadastro && servicosProntos) {
      mostrarPasso(passoPasskey);
      return;
    }
    if (etapaAtual === passoCadastro && apenasMaily) {
      executar('', { pularAndroid, whatsappConectado });
      return;
    }
    if (etapaAtual === passoCadastro && retomarContas) {
      mostrarPasso(passoSenhas);
      formulario.elements.senha.focus();
      return;
    }
    if (etapaAtual === passoSenhas && modo.value !== 'DEPOIS' && !confirmado) {
      if (!await verificarN8n() || etapaAtual !== passoSenhas) return;
    }
    if (etapaAtual < passoWhatsapp && !(etapaAtual === passoSenhas && retomarContas)) {
      mostrarPasso(etapaAtual + 1);
      return;
    }
    if (!formulario.elements.senha.value) {
      mostrarPasso(passoSenhas);
      formulario.elements.senha.focus();
      return;
    }
    const dados = {
      usuarioLogin: formulario.elements.usuarioLogin.value,
      senha: formulario.elements.senha.value
    };
    for (const campo of cadastro.querySelectorAll('input')) dados[campo.name] = campo.value;
    if (JSON.stringify(escolhaN8n()) !== n8nSalvo) dados.n8n = escolhaN8n();
    dados.pularAndroid = pularAndroid;
    if (!pularAndroid && usuarioSms) {
      dados.usuarioSms = usuarioSms.value;
      dados.senhaSms = senhaSms.value;
    }
    dados.whatsappConectado = whatsappConectado;
    executar('', dados);
  });
})();
