const exemplo = document.getElementById('exemplo-controles');
const campo = document.getElementById('exemplo-campo');

exemplo.addEventListener('submit', evento => {
  evento.preventDefault();
  FirmaMensagens.mostrar(`Campo selecionado: ${campo.value}.`, {
    id: 'guia-campo',
    tipo: 'info',
    duracao: 0,
  });
});

const wizard = document.getElementById('exemplo-wizard');
const etapas = wizard.querySelectorAll('section');
const indicadores = wizard.querySelectorAll('.modulo-wizard');
const voltar = document.getElementById('exemplo-voltar');
const avancar = document.getElementById('exemplo-avancar');
let etapa = 0;

function mostrarEtapa(indice) {
  etapa = indice;
  etapas.forEach((painel, posicao) => {
    const atual = posicao === etapa;
    if (atual) painel.hidden = false;
    indicadores[posicao].classList.toggle('ativo', atual);
    indicadores[posicao].classList.toggle('inativo', !atual);
    if (atual) indicadores[posicao].setAttribute('aria-current', 'step');
    else indicadores[posicao].removeAttribute('aria-current');
  });
  voltar.disabled = etapa === 0;
  avancar.textContent = etapa === etapas.length - 1 ? 'RECOMEÇAR' : 'AVANÇAR →';
  const painel = etapas[etapa];
  painel.querySelector('h3').focus({ preventScroll: true });
  painel.scrollIntoView({ block: 'start' });
}

voltar.addEventListener('click', () => mostrarEtapa(etapa - 1));
avancar.addEventListener('click', () => {
  if (etapa === etapas.length - 1) {
    etapas.forEach((painel, indice) => { painel.hidden = indice !== 0; });
    mostrarEtapa(0);
  } else {
    mostrarEtapa(etapa + 1);
  }
});


FirmaTrator.montar({
  elemento: '#exemplo-trator-colunas',
  rotulo: 'Exemplo de colunas e filtros',
  colunas: [
    { id: 'documento', nome: 'Documento' },
    { id: 'situacao', nome: 'Situação' },
    { id: 'responsavel', nome: 'Responsável', visivel: false }
  ],
  dados: [
    { id: '1', documento: 'Contrato de parceria', situacao: 'Aguardando assinatura', responsavel: 'Ana' },
    { id: '2', documento: 'Termo de entrega', situacao: 'Concluído', responsavel: 'João' }
  ],
  recursos: {
    acoes: false, buscaIA: false, edicao: false, filtrosSalvos: false,
    paginacao: false, persistencia: false, selecao: false
  }
});

const simular = document.getElementById('guia-simular-carregamento');
simular.addEventListener('click', async () => {
  simular.disabled = true;
  const painel = document.getElementById('guia-tabela-carregamento');
  await FirmaTrator.mostrarCarregamento(painel, new Promise(resolve => setTimeout(resolve, 1400)), 0);
  simular.disabled = false;
});

const expansaoAcoes = FirmaTrator.criarExpansao();
let acaoAberta;
FirmaTrator.montar({
  elemento: '#exemplo-trator-acoes',
  rotulo: 'Exemplo de ações por linha',
  colunas: [{ id: 'nome', nome: 'Registro' }],
  dados: [{ id: 'global', nome: 'Cadastro GLOBAL' }, { id: 'assineai', nome: 'Assinatura digital' }],
  recursos: { edicao: false, paginacao: false, persistencia: false, selecao: false },
  antesDeRenderizarLinhas() {
    expansaoAcoes.fechar();
    acaoAberta = null;
  },
  renderAcoes(registro, celula) {
    const criarBotao = (tipo, rotulo) => {
      const botao = FirmaTabela.botaoAcao(tipo, rotulo, () => {
        if (acaoAberta === botao) {
          expansaoAcoes.fechar();
          acaoAberta = null;
          return;
        }
        const painel = document.createElement('div');
        painel.id = 'guia-detalhes-acao';
        painel.textContent = `${rotulo} · ${registro.nome}`;
        expansaoAcoes.abrir(botao, painel);
        acaoAberta = botao;
      });
      return expansaoAcoes.preparar(botao);
    };
    const botoes = [criarBotao('visualizar', 'Visualizar'), criarBotao('editar', 'Editar')];
    if (registro.id === 'assineai') {
      botoes.push(criarBotao('historico', 'Histórico'), criarBotao('remover', 'Excluir'));
    }
    FirmaTrator.preencherAcoes(celula, ...botoes);
  }
});
