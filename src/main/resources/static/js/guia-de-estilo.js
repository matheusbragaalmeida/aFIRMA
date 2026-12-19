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

document.getElementById('guia-simular-erro').addEventListener('click', () => {
  FirmaMensagens.mostrar(
    'Não foi possível abrir ContratoDeParceriaParaDistribuicaoDaFaixaAzulVersaoFinal.pdf. Confira o arquivo e tente novamente.',
    { id: 'guia-campo', tipo: 'erro' }
  );
});
exemplo.addEventListener('reset', () => FirmaMensagens.fechar('guia-campo'));

const janela = document.getElementById('guia-janela');
const documento = document.getElementById('guia-documento');
document.getElementById('guia-renomear').addEventListener('click', () => {
  documento.form.reset();
  janela.showModal();
});
documento.form.addEventListener('submit', evento => {
  if (evento.submitter?.value === 'cancelar') return;
  documento.defaultValue = documento.value.trim();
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

function montarTratorExemplo(configuracao) {
  const expansao = FirmaTrator.criarExpansao();
  let acaoAberta;
  FirmaTrator.montar({
    ...configuracao,
    antesDeRenderizarLinhas() {
      expansao.fechar();
      acaoAberta = null;
    },
    renderAcoes(registro, celula) {
      const criarBotao = (tipo, rotulo) => {
        const botao = FirmaTabela.botaoAcao(tipo, rotulo, () => {
          if (acaoAberta === botao) {
            expansao.fechar();
            acaoAberta = null;
            return;
          }
          const painel = document.createElement('div');
          painel.id = `${configuracao.elemento.slice(1)}-detalhes-acao`;
          painel.textContent = `${rotulo} · ${registro.nome}`;
          expansao.abrir(botao, painel);
          acaoAberta = botao;
        });
        return expansao.preparar(botao);
      };
      const botoes = registro.modulo === 'rdn'
        ? [criarBotao('editar', 'Abrir BPMN')]
        : [criarBotao('visualizar', 'Visualizar'), criarBotao('editar', 'Editar')];
      if (registro.modulo === 'assineai') {
        botoes.push(criarBotao('historico', 'Histórico'), criarBotao('remover', 'Excluir'));
      }
      FirmaTrator.preencherAcoes(celula, ...botoes);
    }
  });
}

montarTratorExemplo({
  elemento: '#exemplo-trator-assineai',
  rotulo: 'Trator de Assinatura Digital de exemplo',
  tamanhoPagina: 2,
  tamanhosPagina: [2, 5, 10],
  colunas: [
    { id: 'nome', nome: 'Título' },
    { id: 'documento', nome: 'Documento' },
    { id: 'situacao', nome: 'Situação' },
    { id: 'responsavel', nome: 'Responsável', visivel: false }
  ],
  dados: [
    { id: '1', modulo: 'assineai', nome: 'Contrato de parceria', documento: 'contrato.pdf', situacao: 'Aguardando assinatura', responsavel: 'Ana' },
    { id: '2', modulo: 'assineai', nome: 'Termo de entrega', documento: 'termo.pdf', situacao: 'Concluído', responsavel: 'João' },
    { id: '3', modulo: 'assineai', nome: 'Acordo de serviço', documento: 'acordo.pdf', situacao: 'Concluído', responsavel: 'Ana' }
  ],
  recursos: { buscaIA: false, persistencia: false },
  templates: { comandos: '#guia-assineai-comandos', rodape: '#guia-assineai-rodape' }
});
FirmaTrator.configurarLargura(document.getElementById('guia-assineai'),
  document.getElementById('guia-assineai-largura'), 'guia-assineai-largura', 'TRATOR DE ASSINATURA DIGITAL');

montarTratorExemplo({
  elemento: '#exemplo-trator-acoes',
  rotulo: 'Exemplo de ações por linha',
  colunas: [{ id: 'nome', nome: 'Registro' }],
  dados: [
    { id: 'global', modulo: 'global', nome: 'Cadastro GLOBAL' },
    { id: 'assineai', modulo: 'assineai', nome: 'Assinatura digital' },
    { id: 'rdn', modulo: 'rdn', nome: 'Regra de Negócio' }
  ],
  recursos: { paginacao: false, persistencia: false, selecao: false }
});
