(() => {
  const porId = id => document.getElementById(id);
  const dados = JSON.parse(porId('inventario').textContent);
  const itens = [];
  const pronto = 'Pronto', atencao = 'Atenção', bloqueado = 'Bloqueado', opcional = 'Opcional';
  const numero = valor => Number.isFinite(valor) && valor >= 0 ? valor : null;
  const versao = valor => typeof valor === 'string' && /^\d+(\.\d+){0,3}$/.test(valor) ? valor : '';
  const formatar = n => n.toLocaleString('pt-BR', { maximumFractionDigits: 1 });
  function adicionar(pai, tag, texto) {
    const el = document.createElement(tag);
    el.textContent = texto;
    pai.append(el);
    return el;
  }
  function verificar(nome, estado, detalhe, proposta = '') {
    itens.push({ nome, estado, detalhe, proposta });
    const item = adicionar(porId('itens'), 'details', '');
    const titulo = adicionar(item, 'summary', nome + ' · ');
    adicionar(titulo, 'strong', estado);
    adicionar(item, 'p', detalhe);
    if (proposta && estado !== pronto) adicionar(porId('propostas'), 'li', nome + ' · ' + proposta);
  }

  // Orçamento de partida em GiB. Cada dependência compartilhada entra uma vez.
  const base = [['Aplicação', 1, 2], ['PostgreSQL', 0.5, 2], ['Redis', 0.25, 0.5], ['MinIO', 0.25, 1.5]];
  const extras = [['DocuSeal', 0.5, 1], ['Chatwoot e worker', 2, 3], ['Mathesar', 0.5, 1],
    ['Maily', 0.25, 1], ['n8n', 0.5, 1], ['SMS Gateway', 0.25, 1], ['WhatsApp', 0.5, 1],
    ['BPMN', 0.25, 0.5], ['Mailpit', 0.25, 0.5], ['Bancos auxiliares', 1, 3]];
  const completo = [...base, ...extras];
  const somar = (lista, i) => lista.reduce((n, linha) => n + linha[i], 0);
  for (const [nome, ram, disco] of completo)
    adicionar(porId('consumo'), 'li', nome + ' · ' + formatar(ram) + ' GiB de RAM e ' + formatar(disco) + ' GiB de disco');
  for (const [nome, lista] of [['Mínimo local', base], ['Completo local', completo]]) {
    const bloco = adicionar(porId('estimativas'), 'div', '');
    adicionar(bloco, 'h2', nome);
    adicionar(bloco, 'p', somar(lista, 1) + ' GiB de RAM · ' + somar(lista, 2) + ' GiB de disco');
  }

  const windows = dados.so === 'Windows';
  const sistema = ['Linux', 'Windows', 'Linux no WSL'].includes(dados.so) ? dados.so : '';
  verificar('Sistema', sistema ? pronto : atencao, sistema ? sistema + ' ' + versao(dados.versao) : 'Não identificado.');
  const cpu = numero(dados.cpu);
  verificar('Processador', cpu ? cpu >= 2 ? pronto : atencao : atencao,
    cpu ? cpu + ' processadores lógicos.' : 'Contagem indisponível.', 'Confira os núcleos disponíveis para o Docker.');
  function capacidade(nome, medida, indice) {
    const valor = numero(medida);
    const estado = valor === null ? atencao : valor < somar(base, indice) ? bloqueado
      : valor < somar(completo, indice) ? atencao : pronto;
    verificar(nome, estado, valor === null ? 'Medição indisponível.' : formatar(valor) + ' GiB disponíveis.',
      'Confira o orçamento do plano. Libere recursos ou use serviços externos.');
  }
  capacidade('Memória livre', dados.ram, 1);
  capacidade('Espaço livre', dados.disco, 2);
  verificar('Rede', dados.rede ? pronto : atencao, dados.rede ? 'Interface ativa. Internet não testada.' : 'Sem interface ativa confirmada.',
    'Confira a rede antes de baixar imagens.');
  verificar('Permissões', dados.escrita && dados.motor ? pronto : atencao,
    'Escrita temporária ' + (dados.escrita ? 'confirmada' : 'não confirmada') +
      '. Acesso ao motor Linux ' + (dados.motor ? 'confirmado.' : 'não confirmado.'),
    'Verifique a pasta temporária e o acesso do usuário ao Docker sem elevar privilégios.');
  verificar('WSL 2', !windows ? opcional : dados.wsl ? pronto : atencao,
    sistema === 'Linux no WSL' ? 'WSL detectado. Confira a versão no Windows.' : !windows ? 'Não é necessário no Linux nativo.' : dados.wsl ? 'Distribuição WSL 2 encontrada.' : 'WSL 2 não confirmado.',
    windows ? 'Confira o WSL 2 e a distribuição Ubuntu antes da integração com Docker Desktop.' : '');
  verificar('Virtualização', !windows ? opcional : dados.virtual ? pronto : atencao,
    dados.virtual ? 'Suporte ou hipervisor detectado.' : 'Não confirmada. Docker nativo no Linux dispensa máquina virtual.',
    windows ? 'Confira a virtualização no firmware antes de alterar a configuração do Windows.' : '');
  verificar('Docker', dados.motor ? pronto : bloqueado, dados.motor ? 'Motor Linux acessível. Versão ' + versao(dados.docker)
    : 'Motor Linux indisponível ou sem permissão de acesso.', 'Confira a instalação, o contexto e a permissão do Docker. Inicie o motor Linux.');
  const compose = versao(dados.compose);
  const [maior, menor, correcao] = compose.split('.').map(Number);
  const compativel = maior > 2 || maior === 2 && (menor > 24 || menor === 24 && correcao >= 4);
  verificar('Docker Compose', compativel ? pronto : bloqueado, compose || 'Versão indisponível.', 'Instale ou atualize o Compose para 2.24.4 ou superior.');
  verificar('JDK', Number(versao(dados.java).split('.')[0]) >= 25 ? pronto : opcional,
    'Compilação fora do Docker · ' + (versao(dados.java) || 'não encontrado.'), 'Para compilar no computador, use JDK 25 no ambiente de desenvolvimento.');

  const portas = [8081, 8025, 3000, 3100, 8000, 3201, 3202, 3001, 5678];
  const ocupadas = portas.filter(p => dados.ocupadas?.includes(p) && !(p === 8081 && dados.guia));
  const alternativa = [8082, 8083, 8084].find(p => !dados.ocupadas?.includes(p));
  verificar('Portas', !dados.portas || ocupadas.length ? atencao : pronto,
    !dados.portas ? 'Leitura indisponível.' : 'Portas locais verificadas · ' + portas.join(', ') +
      (ocupadas.length ? '. Em uso · ' + ocupadas.join(', ') : '. Nenhum conflito aparente.'),
    'Confira os serviços em uso antes de mudar portas.' + (dados.portas && ocupadas.includes(8081) && alternativa
      ? ' Alternativa para o guia · ' + alternativa + '.' : ''));
  if (!dados.guia) porId('guia').remove();
  const pendencias = itens.filter(i => i.estado === bloqueado).length;
  const modalidade = dados.guia ? 'Retomar o guia disponível'
    : pendencias ? 'Planejar serviços externos ou corrigir os bloqueios do plano local'
    : itens.some(i => i.estado === atencao) ? 'Começar pelo plano mínimo local' : 'Considerar o plano completo';
  porId('sugestao').textContent = modalidade + '. Confira os recursos antes de continuar.';
  porId('resumo').textContent = itens.length + ' verificações · ' + pendencias + ' bloqueios para uma nova instalação local. Abra cada item para ver os detalhes.';
  if (!porId('propostas').children.length) adicionar(porId('propostas'), 'li', 'Nenhuma correção sugerida.');
  porId('exportar').onclick = () => {
    const relatorio = { modalidade, estimativasGiB: completo.map(([servico, ram, disco]) =>
      ({ servico, ram, disco })), itens };
    const link = document.createElement('a');
    link.href = URL.createObjectURL(new Blob([JSON.stringify(relatorio, null, 2)], {type: 'application/json'}));
    link.download = 'diagnostico-afirma.json';
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 1000);
  };
})();
