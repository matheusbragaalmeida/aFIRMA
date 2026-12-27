(() => {
  const formulario = document.getElementById('instalacao-form');
  const status = document.getElementById('instalacao-estado');
  const reiniciar = document.getElementById('instalacao-reiniciar');
  const limpeza = document.getElementById('limpeza-ambiente');
  const permiteLimpeza = reiniciar.dataset.disponivel === 'true';
  document.getElementById('limpeza-indisponivel').hidden = permiteLimpeza;
  const entrar = document.getElementById('instalacao-entrar');
  const cadastro = document.getElementById('cadastro');
  const android = document.getElementById('android');
  const whatsapp = document.getElementById('whatsapp');
  const servicos = document.getElementById('escolha-servicos');
  const usuario = document.getElementById('usuarioLogin');
  usuario.addEventListener('input', () => {
    const limpar = texto => texto.toLowerCase().replace(/[^a-z]/g, '');
    const cursor = limpar(usuario.value.slice(0, usuario.selectionStart)).length;
    const valor = limpar(usuario.value);
    if (valor !== usuario.value) {
      usuario.value = valor;
      usuario.setSelectionRange(cursor, cursor);
    }
  });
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

  let concluida = false;
  const [passoCadastro, passoServicos, passoSenhas, passoSms, passoWhatsapp, passoPasskey] = [0, 1, 2, 3, 4, 5];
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
        const resposta = await progresso.enviar('Testar SMS', ['sms'], '/api/instalacao/sms', {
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

  const dialogo = document.getElementById('dialogo-vinculo');
  const vinculo = document.getElementById('instalacao-vinculo-chatwoot');
  const escolherOrganizacao = document.getElementById('chatwoot-organizacoes');
  const estadoVinculo = document.getElementById('chatwoot-vinculo-estado');
  const botaoVincular = vinculo.querySelector('button[type=submit]');
  let servicoVinculo;

  function fecharVinculo() {
    dialogo.close();
    vinculo.reset();
    estadoVinculo.textContent = '';
    escolherOrganizacao.hidden = true;
    vinculo.elements.organizacao.disabled = true;
    vinculo.elements.organizacao.replaceChildren();
  }

  function abrirVinculo(id) {
    servicoVinculo = id;
    const destino = grade.destinoVinculo(id);
    const login = vinculo.elements.email;
    const mathesar = id === 'mathesar';
    document.getElementById('titulo-vinculo-chatwoot').textContent = 'Vincular conta · ' + nomes[id]
      + (destino ? ' · ' + (destino.endereco || 'Local autorizado') : '');
    login.type = mathesar ? 'text' : 'email';
    login.labels[0].textContent = mathesar ? 'Usuário do Mathesar' : 'E-mail';
    login.value = mathesar ? usuario.value : formulario.elements.email.value;
    vinculo.elements.senha.labels[0].textContent = 'Senha da conta existente';
    dialogo.showModal();
    login.focus();
  }

  const cancelarVinculo = document.getElementById('chatwoot-vinculo-cancelar');
  cancelarVinculo.addEventListener('click', fecharVinculo);
  dialogo.addEventListener('cancel', evento => {
    evento.preventDefault();
    if (!botaoVincular.disabled) fecharVinculo();
  });

  vinculo.addEventListener('submit', async evento => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(vinculo));
    if (dados.organizacao) dados.organizacao = Number(dados.organizacao);
    const campos = vinculo.querySelector('fieldset');
    const destino = grade.destinoVinculo(servicoVinculo);
    const chatwoot = !destino && servicoVinculo === 'chatwoot';
    const pedido = chatwoot ? dados : { login: dados.email, senha: dados.senha };
    if (!chatwoot && !destino) pedido.servico = servicoVinculo;
    if (destino) {
      pedido.destino = destino;
      grade.invalidar(servicoVinculo);
    }
    campos.disabled = cancelarVinculo.disabled = botaoVincular.disabled = true;
    estadoVinculo.textContent = 'Confirmando acesso a ' + nomes[servicoVinculo] + '…';
    try {
      const resposta = await progresso.enviar('Vincular conta', [servicoVinculo], chatwoot ? '/api/instalacao/chatwoot' : '/api/instalacao/vincular' + (destino ? '?destino' : ''), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(pedido)
      });
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || retorno.detail || retorno.message || 'Não foi possível vincular a conta.');
      if (!dialogo.open) return;
      if (destino) {
        if (!retorno.confirmado) throw new Error('Confirme a conta novamente.');
        await grade.confirmar(servicoVinculo);
        fecharVinculo();
        grade.destacar(servicoVinculo, 'Conta confirmada.');
        return;
      }
      if (!chatwoot || retorno.situacao) {
        fecharVinculo();
        apresentar(chatwoot ? retorno.situacao : retorno, false, true);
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
      if (dialogo.open) {
        estadoVinculo.textContent = erro.message;
        vinculo.elements.senha.value = '';
        vinculo.elements.organizacao.replaceChildren();
        escolherOrganizacao.hidden = vinculo.elements.organizacao.disabled = true;
      }
    } finally {
      campos.disabled = cancelarVinculo.disabled = botaoVincular.disabled = false;
    }
  });

  const janelaReinicioChatwoot = document.getElementById('chatwoot-reinicio');
  const formularioReinicioChatwoot = document.getElementById('chatwoot-reinicio-form');
  const confirmacaoChatwoot = formularioReinicioChatwoot.elements.texto;
  const estadoReinicioChatwoot = document.getElementById('chatwoot-reinicio-estado');
  const apagarChatwoot = formularioReinicioChatwoot.querySelector('button[type=submit]');
  const cancelarReinicioChatwoot = document.getElementById('chatwoot-reinicio-cancelar');

  const recuperar = document.getElementById('recuperar-mathesar');
  const troca = recuperar.querySelector('form');
  const avisoTroca = recuperar.querySelector('[role=status]');
  function abrirRecuperacao() {
    troca.reset();
    avisoTroca.textContent = '';
    recuperar.showModal();
  }
  recuperar.onclose = () => troca.reset();
  recuperar.oncancel = evento => { if (troca.elements.nova.disabled) evento.preventDefault(); };
  troca.querySelector('button[type=button]').onclick = () => recuperar.close();
  troca.onsubmit = async evento => {
    evento.preventDefault();
    const senha = troca.elements.nova.value;
    if (senha !== troca.elements.repetir.value) {
      avisoTroca.textContent = 'As senhas precisam ser iguais.';
      return;
    }
    for (const campo of troca.elements) campo.disabled = true;
    avisoTroca.textContent = 'Confirmando acesso ao Mathesar…';
    try {
      const resposta = await progresso.enviar('Redefinir senha', ['mathesar'], '/api/instalacao/local', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ servico: 'mathesar', texto: 'REDEFINIR MATHESAR', senha })
      });
      const dados = await resposta.json();
      if (!resposta.ok) throw new Error(dados.mensagem || 'Confira a autorização local.');
      recuperar.close();
      apresentar(dados, false, true);
    } catch (erro) {
      avisoTroca.textContent = erro.message;
    } finally {
      troca.reset();
      for (const campo of troca.elements) campo.disabled = false;
    }
  };

  let alvo;
  let limpezaConcluida = false;
  let frase;
  function abrirLimpeza(id) {
    alvo = id;
    limpezaConcluida = false;
    confirmacaoChatwoot.closest('.campo').hidden = apagarChatwoot.hidden = false;
    cancelarReinicioChatwoot.textContent = 'Cancelar';
    frase = 'APAGAR ' + id.toUpperCase();
    const impactos = {
      chatwoot: 'Contas, conversas, anexos e configurações do Chatwoot serão apagados.',
      docuseal: 'Contas, documentos, modelos e assinaturas do DocuSeal serão apagados.',
      mathesar: 'Contas, conexões e configurações do Mathesar serão apagadas. O PostgreSQL da FIRMA será preservado.',
      n8n: 'Contas, fluxos, credenciais e histórico de execuções do n8n serão apagados.',
      sms: 'Cadastros, mensagens e credenciais do gateway SMS local serão apagados.',
      whatsapp: 'As sessões locais serão apagadas. Você precisará parear o aparelho novamente.',
      mailpit: 'Todas as mensagens e anexos do Mailpit local serão apagados.'
    };
    janelaReinicioChatwoot.querySelector('h2').textContent = 'Excluir todos os dados locais de ' + nomes[id] + '?';
    janelaReinicioChatwoot.querySelector('p').textContent = impactos[id] + ' Esta ação é irreversível.';
    confirmacaoChatwoot.labels[0].textContent = 'Digite ' + frase + ' para confirmar';
    formularioReinicioChatwoot.reset();
    apagarChatwoot.disabled = true;
    estadoReinicioChatwoot.textContent = '';
    janelaReinicioChatwoot.showModal();
  }

  confirmacaoChatwoot.addEventListener('input', () => {
    apagarChatwoot.disabled = confirmacaoChatwoot.value !== frase;
  });

  cancelarReinicioChatwoot.addEventListener('click', () => janelaReinicioChatwoot.close());
  janelaReinicioChatwoot.addEventListener('close', () => {
    if (limpezaConcluida) grade.destacar(alvo);
  });
  janelaReinicioChatwoot.addEventListener('cancel', evento => {
    if (confirmacaoChatwoot.disabled) evento.preventDefault();
  });

  formularioReinicioChatwoot.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (limpezaConcluida || confirmacaoChatwoot.value !== frase || confirmacaoChatwoot.disabled) return;
    apagarChatwoot.disabled = cancelarReinicioChatwoot.disabled = confirmacaoChatwoot.disabled = true;
    estadoReinicioChatwoot.textContent = 'Apagando os dados locais de ' + nomes[alvo] + '…';
    try {
      const resposta = await progresso.enviar('Excluir dados locais', [alvo], alvo === 'chatwoot' ? '/api/instalacao/chatwoot/reiniciar' : '/api/instalacao/local', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(alvo === 'chatwoot' ? { texto: frase } : { servico: alvo, texto: frase })
      });
      const retorno = await resposta.json();
      if (!resposta.ok) throw new Error(retorno.mensagem || 'Não foi possível limpar o serviço.');
      limpezaConcluida = true;
      confirmacaoChatwoot.closest('.campo').hidden = apagarChatwoot.hidden = true;
      janelaReinicioChatwoot.querySelector('h2').textContent = 'Dados de ' + nomes[alvo] + ' excluídos';
      janelaReinicioChatwoot.querySelector('p').textContent = 'Os demais serviços foram preservados.';
      estadoReinicioChatwoot.textContent = 'Dados excluídos. A verificação continua em Serviços.';
      progresso.limpar(alvo);
      cancelarReinicioChatwoot.textContent = 'Continuar em Serviços';
      apresentar(retorno, false, false, true);
      progresso.noDialogo(alvo, janelaReinicioChatwoot);
    } catch (erro) {
      estadoReinicioChatwoot.textContent = erro instanceof TypeError || erro instanceof SyntaxError
        ? 'Não foi possível confirmar a exclusão. Recarregue o guia para conferir o estado antes de tentar novamente.'
        : erro.message;
    } finally {
      apagarChatwoot.disabled = cancelarReinicioChatwoot.disabled = confirmacaoChatwoot.disabled = false;
      if (limpezaConcluida) cancelarReinicioChatwoot.focus();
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
    const consulta = acao === 'ESTADO';
    const requisitar = consulta ? fetch : progresso.enviar.bind(null,
      acao === 'CONECTAR' ? 'Conectar WhatsApp' : 'Pular WhatsApp', ['whatsapp']);
    const resposta = await requisitar('/api/instalacao/whatsapp' + (consulta ? '?consulta' : ''), {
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

  let tentouConectar = false;
  whatsappConectar.addEventListener('click', () => {
    tentouConectar = true;
    whatsappEstado.textContent = 'Aguardando o QR code...';
    consultarWhatsapp('CONECTAR', ++geracaoWhatsapp);
  });

  whatsappPular.addEventListener('click', () => {
    pararConsultaWhatsapp();
    whatsappConectado = false;
    whatsappEstado.textContent = 'WhatsApp não configurado.';
    if (tentouConectar) solicitarWhatsapp('PULAR').catch(() => {});
    avancar.focus();
  });

  const paineis = [cadastro.closest('section'), servicos.closest('section'), senhas.closest('section'), android.closest('section'), whatsapp.closest('section'), painelPasskey];

  const personalizar = document.getElementById('personalizar-senhas');
  const individuais = personalizar.querySelector('.campos');
  const camposIndividuais = () => [...individuais.querySelectorAll('input')];

  function ajustarPadrao() {
    const padrao = formulario.elements.senha;
    const restantes = camposIndividuais().filter(campo => !campo.value).map(campo => nomes[campo.dataset.servico]);
    padrao.required = restantes.length > 0;
    document.getElementById('contas-locais').textContent = restantes.length
      ? 'A senha padrão será usada para configurar ' + new Intl.ListFormat('pt-BR').format(restantes) + '.'
      : 'Nenhum serviço selecionado precisa da senha padrão.';
  }

  function montarSenhas() {
    const contas = grade.contasLocais();
    const padrao = formulario.elements.senha;
    const modelo = padrao.closest('.campo');
    personalizar.hidden = modelo.hidden = padrao.disabled = !contas.length;
    if (!contas.length) padrao.value = '';
    for (const campo of camposIndividuais()) {
      if (!contas.includes(campo.dataset.servico)) campo.closest('.campo').remove();
    }
    for (const id of contas) {
      if (camposIndividuais().some(campo => campo.dataset.servico === id)) continue;
      const bloco = modelo.cloneNode(true);
      const campo = bloco.querySelector('input');
      campo.removeAttribute('name');
      campo.id = 'senha-' + id;
      campo.value = '';
      campo.type = 'password';
      campo.required = false;
      campo.dataset.servico = id;
      campo.setAttribute('aria-describedby', campo.id + '-ajuda');
      bloco.querySelector('small').id = campo.id + '-ajuda';
      bloco.querySelector('label').htmlFor = campo.id;
      bloco.querySelector('label').textContent = 'Senha de ' + nomes[id];
      bloco.querySelector('button').setAttribute('aria-controls', campo.id);
      campo.oninvalid = () => { personalizar.open = true; };
      individuais.append(bloco);
    }
    FirmaVisibilidadeSenha.inicializar(individuais);
    ajustarPadrao();
  }

  individuais.addEventListener('input', ajustarPadrao);

  function mostrarPasso(passo, navegar = true) {
    if (etapaAtual === passoSenhas && passo !== passoSenhas) {
      ocultarSenha();
      individuais.querySelectorAll('button').forEach(ocultarSenha);
    }
    if (passo <= passoServicos) {
      formulario.elements.senha.value = '';
      individuais.replaceChildren();
      personalizar.open = false;
    }
    if (etapaAtual === passoWhatsapp && passo !== passoWhatsapp) pararConsultaWhatsapp();
    if (etapaAtual === passoSms && passo !== passoSms) ocultarSenha(olhoSms);
    etapaAtual = passo;
    cadastro.disabled = passo !== passoCadastro;
    for (const [campo, id] of [[android, 'sms'], [whatsapp, 'whatsapp']]) {
      campo.hidden = !grade.docker(id);
      campo.nextElementSibling.hidden = !campo.hidden;
    }
    android.disabled = passo !== passoSms || android.hidden;
    whatsapp.disabled = passo !== passoWhatsapp || whatsapp.hidden;
    paineis[passoServicos].hidden = passo < passoServicos;
    servicos.disabled = false;
    grade.permitirEdicao(passo === passoServicos);
    reiniciar.disabled = !permiteLimpeza || passo !== passoServicos;
    senhas.disabled = passo !== passoSenhas;
    if (passo === passoSenhas) montarSenhas();
    const painel = paineis[passo];
    for (const seguinte of paineis.slice(passo + 1)) seguinte.hidden = true;
    painel.hidden = false;
    painel.querySelector('.etapa').append(status, entrar);
    progresso.mover();
    status.textContent = passo === passoServicos ? resumoPendencias : '';
    avancar.hidden = passo === passoPasskey;
    botaoPasskey.hidden = passo !== passoPasskey;
    voltar.disabled = passo === passoCadastro;
    avancar.textContent = concluida ? 'ABRIR TRATOR →' : passo < passoWhatsapp ? 'AVANÇAR →' : 'CONFIGURAR CONTAS →';
    if (retomarContas || apenasMaily) {
      if (passo === passoCadastro) avancar.textContent = 'RETOMAR →';
      if (passo === passoSenhas) avancar.textContent = 'TENTAR NOVAMENTE →';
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
    const anterior = etapaAtual === passoSenhas ? passoServicos : paineis.findLastIndex((painel, indice) => indice < etapaAtual && !painel.hidden);
    mostrarPasso(anterior);
  });
  const nomes = { firma: 'aFIRMA' };
  const progresso = montarProgresso(nomes, status, () => {
    if (etapaAtual === passoServicos) avancar.click();
  }, () => executar('/estado', {}));
  const grade = montarServicos(progresso, nomes, abrirVinculo, abrirLimpeza, abrirRecuperacao, salvarOrigem);

  async function salvarOrigem(destino) {
    servicos.disabled = avancar.disabled = voltar.disabled = true;
    try {
      const resposta = await progresso.enviar('Salvar origem', [destino.servico], '/api/instalacao/destino?salvar=' + encodeURIComponent(destino.servico), {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(destino)
      });
      const dados = await resposta.json();
      if (!resposta.ok) throw new Error(dados.mensagem || 'Não foi possível salvar a origem do serviço.');
      apresentar(dados, false, false, true);
      grade.destacar(destino.servico, 'Origem salva. A instância anterior foi preservada.');
    } finally {
      servicos.disabled = avancar.disabled = voltar.disabled = false;
    }
  }

  function apresentar(dados, abertura, recuperacao = false, permanecer = false) {
    if (dados.concluida && !abertura && !permanecer) {
      location.replace('/afirma/trator');
      return;
    }
    const cadastroGravado = !!dados.cadastro;
    servicosProntos = dados.servicosProntos;
    concluida = dados.concluida;
    limpeza.hidden = !cadastroGravado || concluida;
    navegacao.hidden = false;
    grade.apresentar(dados.etapas, dados.catalogo, cadastroGravado && !concluida, dados);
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

    const pendentes = dados.etapas.filter(e => e.servico !== 'firma'
      && (e.estado === 'BLOQUEADO' || e.estado === 'PENDENTE'));
    retomarContas = cadastroGravado && !servicosProntos
      && !pendentes.some(e => ['sms', 'whatsapp'].includes(e.servico));
    apenasMaily = cadastroGravado && pendentes.length === 1 && pendentes[0].servico === 'maily';
    const bloqueadas = pendentes.filter(e => e.estado === 'BLOQUEADO');
    resumoPendencias = bloqueadas.length ? 'Confira as pendências na tabela. Os serviços prontos serão mantidos.' : '';
    const destino = abertura && location.hash === '#operaton' && concluida ? passoServicos : abertura ? passoCadastro : permanecer || bloqueadas.length ? passoServicos
      : recuperacao ? passoSenhas : servicosProntos ? passoPasskey : passoServicos;
    if (dados.cadastro) {
      for (const [nome, valor] of Object.entries(dados.cadastro)) {
        const campo = formulario.elements[nome];
        campo.value = valor;
        if (campo === usuario && !/^[a-z]+$/.test(valor)) {
          campo.readOnly = true;
          document.getElementById('usuario-ajuda').textContent = 'Usuário preservado do cadastro anterior.';
          continue;
        }
        campo.readOnly = nome !== 'usuarioLogin' || dados.etapas.some(etapa => etapa.estado === 'PRONTO'
          && etapa.servico === 'mathesar');
      }
    }
    mostrarPasso(destino, !abertura);
    if (!permanecer && destino === passoServicos && bloqueadas.length)
      document.querySelector('#servicos-guia .motivo-servico')?.scrollIntoView({ block: 'center' });
  }

  async function executar(caminho, dados, abertura = false) {
    const voltarDesativado = voltar.disabled;
    avancar.disabled = voltar.disabled = reiniciar.disabled = true;
    status.textContent = caminho ? 'Consultando a instalação...' : 'Confirmando os serviços pendentes…';
    try {
      const requisitar = caminho ? fetch : progresso.enviar.bind(null, 'Configurar contas',
        dados.destinos?.map(item => item.servico) || ['maily']);
      const resposta = await requisitar('/api/instalacao' + caminho, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(dados)
      });
      entrar.hidden = resposta.status !== 401;
      if (!entrar.hidden) {
        mostrarPasso(passoCadastro, false);
        navegacao.hidden = true;
        status.textContent = 'Reabra o guia. Se já houver uma passkey, entre como administrador.';
        return;
      }
      const retorno = await resposta.json();
      if (!resposta.ok) {
        if (!caminho) grade.expirarVinculos();
        throw new Error(retorno.mensagem || retorno.detail || retorno.message || 'A FIRMA recusou a operação.');
      }
      voltar.disabled = voltarDesativado;
      apresentar(retorno, abertura);
    } catch (erro) {
      if (abertura) mostrarPasso(passoCadastro, false);
      else if (etapaAtual === passoWhatsapp || etapaAtual === passoSenhas) mostrarPasso(passoServicos);
      voltar.disabled = voltarDesativado;
      status.textContent = erro.message;
    } finally {
      avancar.disabled = false;
      reiniciar.disabled = !permiteLimpeza || etapaAtual !== passoServicos;
      ocultarSenha();
      formulario.elements.senha.value = '';
      individuais.replaceChildren();
    }
  }

  async function enviarPasskey(caminho, dados) {
    const resposta = await progresso.enviar('Cadastrar passkey', ['firma'], '/api/instalacao/passkey' + caminho, {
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
      return;
    }
    botaoPasskey.disabled = true;
    status.textContent = 'Confirme o cadastro no Bitwarden.';
    try {
      const resposta = await enviarPasskey('/opcoes', {});
      const publicKey = PublicKeyCredential.parseCreationOptionsFromJSON(await resposta.json());
      const credencial = await navigator.credentials.create({ publicKey });
      await enviarPasskey('', { credential: credencial.toJSON(), label: 'Passkey da FIRMA' });
      await executar('/estado', {});
    } catch (erro) {
      status.textContent = erro.name === 'NotAllowedError'
        ? 'Cadastro cancelado ou expirado. Tente novamente.' : erro.message;
    } finally {
      botaoPasskey.disabled = false;
    }
  });

  const janelaLimpeza = document.getElementById('limpeza-total');
  const confirmarLimpeza = document.getElementById('confirmar-limpeza');
  const campoLimpeza = confirmarLimpeza.elements.texto;
  const excluirTudo = confirmarLimpeza.querySelector('button[type=submit]');
  reiniciar.addEventListener('click', () => {
    if (!permiteLimpeza) return;
    confirmarLimpeza.reset();
    excluirTudo.disabled = true;
    janelaLimpeza.showModal();
  });
  confirmarLimpeza.querySelector('button[type=button]').onclick = () => janelaLimpeza.close();
  campoLimpeza.oninput = () => { excluirTudo.disabled = campoLimpeza.value !== 'APAGAR INSTALAÇÃO'; };
  confirmarLimpeza.addEventListener('submit', async evento => {
    evento.preventDefault();
    if (!permiteLimpeza || campoLimpeza.value !== 'APAGAR INSTALAÇÃO' || reiniciar.disabled) return;
    janelaLimpeza.close();
    servicos.disabled = reiniciar.disabled = avancar.disabled = voltar.disabled = true;
    status.textContent = 'Limpando o ambiente local. O guia será atualizado quando os serviços voltarem.';
    try {
      const resposta = await progresso.enviar('Recriar instalação', [], '/api/instalacao/reiniciar', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ texto: campoLimpeza.value }) });
      if (!resposta.ok) throw new Error('Não foi possível iniciar a limpeza do ambiente.');
    } catch (erro) {
      status.textContent = erro.message;
      servicos.disabled = reiniciar.disabled = avancar.disabled = false;
      voltar.disabled = etapaAtual === passoCadastro;
    }
  });

  executar('/estado', {}, true).then(progresso.retomar);
  formulario.addEventListener('submit', async evento => {
    evento.preventDefault();
    if ((etapaAtual === passoCadastro || etapaAtual === passoServicos) && concluida) {
      location.replace('/afirma/trator');
      return;
    }
    if (etapaAtual === passoCadastro && servicosProntos) {
      mostrarPasso(passoServicos);
      return;
    }
    if (etapaAtual === passoSenhas && apenasMaily && grade.docker('maily') && !grade.contasLocais().length) {
      executar('', { pularAndroid, whatsappConectado });
      return;
    }
    if (etapaAtual === passoSenhas && servicosProntos) {
      mostrarPasso(passoPasskey);
      return;
    }
    if (etapaAtual === passoServicos && !grade.validar()) return;
    if (etapaAtual === passoServicos && servicosProntos) {
      mostrarPasso(passoPasskey);
      return;
    }
    if (etapaAtual < passoWhatsapp && !(etapaAtual === passoSenhas && retomarContas)) {
      mostrarPasso(etapaAtual + 1);
      return;
    }
    if (formulario.elements.senha.required && !formulario.elements.senha.value) {
      mostrarPasso(passoSenhas);
      formulario.elements.senha.focus();
      return;
    }
    const dados = {
      usuarioLogin: formulario.elements.usuarioLogin.value,
      senhas: Object.fromEntries(camposIndividuais().filter(campo => campo.value)
        .map(campo => [campo.dataset.servico, campo.value])),
      senha: formulario.elements.senha.required ? formulario.elements.senha.value : null
    };
    for (const campo of cadastro.querySelectorAll('input')) dados[campo.name] = campo.value;
    dados.destinos = grade.escolhas();
    dados.pularAndroid = pularAndroid || !grade.docker('sms');
    if (!dados.pularAndroid && usuarioSms) {
      dados.usuarioSms = usuarioSms.value;
      dados.senhaSms = senhaSms.value;
    }
    dados.whatsappConectado = whatsappConectado;
    executar('', dados);
  });
})();
