const fs = require('node:fs/promises');
const path = require('node:path');
const { createHash, createHmac, timingSafeEqual } = require('node:crypto');
const { MotorChatFirma } = require('./motor-chat-firma.cjs');

class ChatwootInstalacao {
  constructor({ diretorio, chave, base, callback }) {
    this.diretorio = diretorio;
    this.chave = chave;
    this.base = base;
    this.callback = callback;
    this.caixas = new Map();
    this.entregas = new Set();
  }

  token(sessao) {
    return createHmac('sha256', this.chave).update(`chatwoot:${sessao}`).digest('hex');
  }

  endereco(sessao) {
    if (!this.callback || !this.base) throw new Error('Integração com Chatwoot indisponível');
    return `${this.callback}/chatwoot/${sessao}/${this.token(sessao)}`;
  }

  async ler(sessao) {
    const diretorio = path.join(this.diretorio, sessao, 'chatwoot');
    const disco = new MotorChatFirma({ base: this.base, caixa: '', diretorio });
    const dados = await disco.ler('caixa.json');
    if (dados) this.registrar(sessao, dados, diretorio);
  }

  registrar(sessao, dados, diretorio) {
    const { caixa, identificador, segredo } = dados;
    const anterior = this.caixas.get(sessao);
    if (anterior?.identificador === identificador && anterior.caixa === caixa && anterior.segredo === segredo) return anterior;
    const motor = new MotorChatFirma({ base: this.base, caixa: identificador, segredoIdentidade: segredo,
      diretorio: path.join(diretorio, identificador) });
    const vinculo = { caixa, identificador, segredo, motor };
    this.caixas.set(sessao, vinculo);
    return vinculo;
  }

  async configurar(sessao, dados) {
    if (!Number.isSafeInteger(dados.caixa) || dados.caixa < 1
        || !/^[\w-]{16,128}$/.test(dados.identificador) || !/^[\w-]{16,128}$/.test(dados.segredo)) {
      throw new Error('Caixa do Chatwoot inválida');
    }
    const diretorio = path.join(this.diretorio, sessao, 'chatwoot');
    const disco = new MotorChatFirma({ base: this.base, caixa: dados.identificador, diretorio });
    await disco.gravar('caixa.json', dados);
    this.registrar(sessao, dados, diretorio);
  }

  async enfileirar(vinculo, evento) {
    const chave = createHash('sha256').update(evento.identificador).digest('hex');
    const arquivo = `entrada-${chave}.json`;
    await vinculo.motor.gravar(arquivo, evento);
    await this.entregar(vinculo, arquivo);
  }

  async entregar(vinculo, arquivo) {
    const caminho = path.join(vinculo.motor.diretorio, arquivo);
    if (this.entregas.has(caminho)) return;
    this.entregas.add(caminho);
    try {
      const evento = await vinculo.motor.ler(arquivo);
      if (!evento) return;
      await vinculo.motor.encaminhar(evento);
      await fs.unlink(caminho);
    } finally {
      this.entregas.delete(caminho);
    }
  }

  async reenviar() {
    for (const vinculo of this.caixas.values()) {
      const arquivos = await fs.readdir(vinculo.motor.diretorio).catch(erro => {
        if (erro.code !== 'ENOENT') throw erro;
        return [];
      });
      for (const arquivo of arquivos) {
        if (!/^entrada-[a-f0-9]{64}\.json$/.test(arquivo)) continue;
        try {
          await this.entregar(vinculo, arquivo);
        } catch (erro) {
          console.error('Mensagem pendente no Chatwoot:', erro.message);
        }
      }
    }
  }

  autenticar(sessao, token) {
    return /^[a-f0-9]{64}$/.test(token || '')
      && timingSafeEqual(Buffer.from(token), Buffer.from(this.token(sessao)));
  }

  async receber(sessao, evento, enviar) {
    const vinculo = this.caixas.get(sessao);
    if (!vinculo || evento.event !== 'message_created' || evento.message_type !== 'outgoing'
        || evento.private || evento.inbox?.id !== vinculo.caixa) return;
    const origem = evento.conversation?.contact_inbox?.source_id;
    const prefixo = `${sessao}-`;
    const telefone = origem?.startsWith(prefixo) ? origem.slice(prefixo.length) : '';
    if (!/^\d{8,15}$/.test(telefone) || !Number.isSafeInteger(evento.id) || evento.id < 1
        || typeof evento.content !== 'string' || !evento.content.trim() || evento.content.length > 4096) {
      throw new Error('Resposta do Chatwoot sem destino ou texto válido');
    }
    if (!enviar) throw new Error('Reconecte o WhatsApp');
    const arquivo = path.join(vinculo.motor.diretorio, `resposta-${evento.id}.json`);
    await fs.mkdir(vinculo.motor.diretorio, { recursive: true, mode: 0o700 });
    try {
      await fs.writeFile(arquivo, JSON.stringify({ estado: 'ENVIANDO' }), { flag: 'wx', mode: 0o600 });
    } catch (erro) {
      if (erro.code !== 'EEXIST') throw erro;
      if ((await vinculo.motor.ler(path.basename(arquivo)))?.estado === 'ENVIADO') return;
      throw new Error('Envio sem confirmação. Confira o WhatsApp antes de repetir.');
    }
    await enviar(telefone, evento.content);
    await vinculo.motor.gravar(path.basename(arquivo), { estado: 'ENVIADO' });
  }
}

module.exports = { ChatwootInstalacao };
