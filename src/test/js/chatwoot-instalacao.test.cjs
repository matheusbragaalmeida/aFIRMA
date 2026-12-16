const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const { ChatwootInstalacao } = require('../../../chat-baileys/chatwoot-instalacao.cjs');

test('restaura caixa e encaminha uma resposta válida uma vez', async () => {
  const diretorio = await fs.mkdtemp(path.join(os.tmpdir(), 'afirma-chatwoot-'));
  const config = { diretorio, chave: 'chave-ficticia-da-integracao-chatwoot', base: 'http://chatwoot', callback: 'http://baileys:8091' };
  const sessao = 'cfd484d8-04ca-4cfe-90af-93f7feada47c';
  const original = new ChatwootInstalacao(config);
  await original.configurar(sessao, { caixa: 2, identificador: 'caixa-ficticia-teste', segredo: 'segredo-ficticio-teste' });
  const integracao = new ChatwootInstalacao(config);
  await integracao.ler(sessao);
  assert.equal(integracao.autenticar(sessao, original.endereco(sessao).split('/').at(-1)), true);
  assert.equal(integracao.autenticar(sessao, '0'.repeat(64)), false);
  const evento = { event: 'message_created', message_type: 'outgoing', inbox: { id: 2 }, id: 9, content: 'Resposta de teste',
    conversation: { contact_inbox: { source_id: sessao + '-5511999000000' } } };
  const envios = [];
  const enviar = (...dados) => envios.push(dados);
  await integracao.receber(sessao, { ...evento, private: true }, enviar);
  await integracao.receber(sessao, { ...evento, inbox: { id: 3 } }, enviar);
  await assert.rejects(integracao.receber(sessao, evento, null), /Reconecte/);
  await integracao.receber(sessao, evento, enviar);
  await integracao.receber(sessao, evento, enviar);
  assert.deepEqual(envios, [['5511999000000', 'Resposta de teste']]);
});
