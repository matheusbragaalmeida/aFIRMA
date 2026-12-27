# Como modelar uma regra de negócio na FIRMA

Este guia orienta o agente que recebe uma tela, uma intenção ou um processo existente. Entregue um modelo que o responsável reconheça, o desenvolvedor consiga vincular ao código e o gestor possa investigar. Comece pelo resultado esperado. Pergunte o que precisa acontecer para que uma etapa possa avançar e qual evidência permite afirmar que avançou.

Consulte a [filosofia](../../FILOSOFIA.md), o [PRD](../../PRD.md), o [escopo do painel](Especificacao.md) e o [molde do AssineAi](AssineAi.bpmn). Na [referência da Camunda](https://camunda.com/bpmn/reference/), confira a semântica de cada símbolo. Use [bpmn-js](https://bpmn.io/toolkit/bpmn-js/) para desenhar e inspecionar. Confira separadamente o que o [Operaton](https://docs.operaton.org/docs/documentation/introduction/architecture/) consegue executar na versão instalada.

## 1. Delimite uma instância antes de desenhar

1. Escreva uma frase com ator, ação, condição e resultado. Exemplo do AssineAi. O solicitante prepara documentos e recebe os arquivos finais quando todos os signatários obrigatórios aceitam a versão aplicável.
2. Identifique o primeiro fato que merece histórico. Abrir uma lista para consultar é navegação. **Nova Assinatura** cria uma intenção de trabalho que pode ser abandonada. Esse clique inicia a instância. A criação do envelope acontece mais tarde.
3. Defina o que se repete dentro dela. Um pedido com três signatários reúne três coletas identificáveis. Corrigir o segundo signatário, voltar ou reenviar um convite mantém a instância. Distinga nova ocorrência, nova tentativa e retransmissão do mesmo comando.
4. Liste todos os fins, quem pode provocá-los, qual efeito fica pendente e se há retomada. Abandono por inatividade pode permitir retomada. Descarte confirmado é um ato explícito. Esperar um terceiro tem outra regra de prazo.
5. Leia tela, código do navegador, serviço, validações, persistência, integrações e histórico. Para cada afirmação anote **observado**, **aprovado** ou **a decidir**, com a origem. Se houver divergência que mude o percurso, pergunte uma coisa por vez, explique consequências, recomende uma opção e registre a resposta. Mantenha hipóteses visíveis.

## 2. Escolha o símbolo pelo comportamento

| Pergunta | Objeto e regra de uso |
| --- | --- |
| Quem controla a execução? | Pool para participante autônomo. Raia para responsabilidade dentro de um processo. Sequência contínua dentro do pool, mensagem entre pools. |
| Alguém precisa decidir ou fornecer dados em uma tela? | Tarefa de usuário com responsável, rota e critério de conclusão. Ações de teclado e edições de campo vão ao histórico. Desenhe nova atividade quando mudar o trabalho, o responsável, a espera ou a regra. |
| O trabalho é automático? | Tarefa de serviço para operação da aplicação. Tarefa de script para lógica executada pelo motor com suporte validado. Tarefa de regra de negócio para uma decisão invocada separadamente. |
| O processo envia ou espera algo? | Tarefa de envio para disparar. Tarefa de recebimento ou evento de mensagem para aguardar fato destinado a uma instância. Correlacione pedido, pessoa e tentativa. Um sinal alcança ouvintes interessados e é inadequado para um convite individual. |
| Há uma escolha por dados conhecidos? | Gateway exclusivo para uma saída. Inclusivo para uma ou mais opções válidas, como e-mail e WhatsApp. Paralelo para todos os ramos obrigatórios. A junção precisa aguardar somente ramos que podem chegar. |
| O próximo fato é imprevisível? | Gateway baseado em eventos para a primeira ocorrência entre alternativas, por exemplo resposta ou prazo. Defina o destino das esperas perdedoras. |
| Há prazo, falha ou exceção? | Evento de borda interruptivo quando o trabalho deve parar. Não interruptivo para um lembrete que preserve a espera. Use erro BPMN para uma exceção lançada e capturada no escopo previsto. Trate validação comum com resultado e correção. |
| Repete por pessoa ou documento? | Subprocesso de múltiplas instâncias. Declare coleção, chave individual, execução paralela ou sequencial e condição de saída. Um laço serve para repetir a mesma unidade até satisfazer uma condição. |
| Onde estão os dados? | Data Object para o estado de trabalho. Marque coleção quando houver vários itens. Data Store para conteúdo que persiste além da execução. Associação de dados do produtor ao objeto e do objeto ao consumidor. |
| O processo termina? | Nomeie cada fim pelo resultado. Um fim simples encerra aquele caminho. Ao cancelar coletas paralelas, explicite o escopo interrompido e verifique que nenhum participante pendente possa concluir uma coleta encerrada. |

## 3. Modele cada etapa em duas passagens

Na primeira passagem, desenhe o caminho de sucesso, da esquerda para a direita quando possível. Nomeie tarefas com verbo e objeto, decisões com perguntas e saídas com respostas. Na segunda, percorra cada atividade ao contrário. Pergunte o que ela leu, o que alterou e o que uma volta deve preservar ou invalidar.

Use esta ficha por atividade. Preencha o que se aplica e justifique ausências relevantes.

| Campo | Exemplo do passo Campos |
| --- | --- |
| Identidade e responsável | ID estável `Campos`, tarefa de usuário, solicitante. O nome exibido pode mudar sem quebrar o histórico. |
| Vínculo | Rota `/preparar-assinaturas`, etapa 3. Localize o componente em `preparar-assinaturas.js` e confirme a função, versão e serviço no catálogo. |
| Entrada e estado | Ler signatários e documentos válidos. Recuperar posições anteriores ainda compatíveis. |
| Saída | Campos em elaboração, cada um ligado a pessoa, documento, página e posição. A tarefa `ChecarCampos` consome a coleção. |
| Avanço e retorno | Avançar valida vínculos e cobertura. Em caso de pendência, indicar a pessoa ou o PDF afetado e devolver a tarefa com as posições preservadas. Voltar leva a Documentos. |
| Invalidação | Trocar um PDF exige revisar seus campos e páginas. Conservar vínculos dos demais documentos. Se já houver aceite, preservar a versão anterior e avaliar novo aceite. |
| Observação | Registrar entrada, movimentação concluída, exclusão, erro e retorno. Indicar última sincronização. Evitar registrar cada pixel do arraste. |
| Permissão e falha | Só o criador edita antes da gravação. Na desconexão, permitir apenas alterações locais autorizadas. Conferir versão e permissão ao reconectar. |

### Mapa de dados do assistente

| Atividade | Lê | Produz | Próxima verificação |
| --- | --- | --- | --- |
| Configurar signatários | Rascunho, quando houver | Signatários em elaboração | Nomes, contatos e opções permitidas |
| Adicionar e nomear PDFs | Arquivos e lista anterior disponível | Documentos em elaboração | Tipo, quantidade, tamanho e páginas |
| Posicionar campos | Signatários e documentos | Campos dos documentos | Referências válidas e cobertura por pessoa e PDF |
| Nomear, revisar e confirmar | As três coleções | Solicitação em revisão | Revalidar dados e canais no servidor |
| Gravar solicitação e criar convites | Solicitação revisada | Registro definitivo e convites | Conferir a operação antes de qualquer repetição |

Repita referências visuais à mesma coleção quando isso reduzir cruzamentos. Mantenha a identidade lógica. O molde possui 16 associações explícitas. Não imponha esse número a outros processos. Se uma leitura implícita do rascunho passar a afetar uma decisão, modele a entrada e documente a mudança.

[Preparação](01-preparacao.png) · [Dados e campos](02-campos.png) · [Gravação](03-gravacao.png) · [Convites](04-convites.png) · [Assinatura](05-assinatura.png) · [Desfechos](06-desfechos.png)

## 4. Torne as linhas verificáveis

Registre por saída o ID, origem, destino, intenção em português, dados consultados, condição aprovada, resultado esperado, exemplos positivos e negativos e localização do código. Num gateway exclusivo, evite condições sobrepostas. Use o caminho padrão com o traço oblíquo quando nenhuma condição for verdadeira. Ele dispensa condição própria. Uma falha ao consultar os dados precisa de tratamento explícito.

| Situação de teste | Caminho esperado |
| --- | --- |
| Lista válida | Avançar para Documentos. |
| E-mail obrigatório ausente | Exibir pendência, preservar os demais campos e retornar a Signatários. |
| Serviço de validação indisponível | Aplicar a política de falha. Evitar atribuir erro de cadastro ao solicitante. |
| Ambos os canais habilitados e selecionados | Disparar os dois ramos, registrar resultados separados e reunir os ramos iniciados. |
| Nenhum canal disponível | Solicitar a regra aplicável. Não presumir entrega, autorização de acesso ou sucesso. |

A IA auxilia a autoria. Registrar, testar e aprovar o código antes da publicação. Só usar IA na execução em atividade que explicitamente a exija. Condições de saída consultam dados. Envios e gravações pertencem a tarefas identificáveis.

## 5. Planeje falhas e observação antes da publicação

- **Criação sem resposta.** Correlacionar comando, versão, instância e envelope. Consultar o resultado antes de repetir. Efeito incerto mantém a ação bloqueada. Uma nova tentativa intencional fica distinguível da retransmissão.
- **Entrega parcial.** Separar solicitação, aceite do provedor, entrega e abertura. Permitir reenvio autorizado apenas do canal afetado. Na primeira aplicação, WhatsApp é canal de notificação. O código de acesso segue por e-mail no molde.
- **Coleta concorrente.** Testar último aceite junto com cancelamento, expiração ou recusa. Exigir um resultado final coerente, impedir ações tardias e preservar a evidência anterior. Indicar início e unidade de cada prazo.
- **Dados ausentes.** Mostrar origem, versão, horário informado e recebimento no servidor. Valores não sincronizados são desconhecidos para o painel. Aplicar a política de captura antes do envio. Nunca guardar senhas, códigos, tokens, links de acesso ou conteúdo real em prints públicos.
- **Contagem.** Na primeira visita a Campos ocorrem duas correções. Na segunda, mais uma. O esperado é uma instância, duas entradas, um retorno e três correções. Uma nova entrega do mesmo evento mantém esses números.
- **Supervisão.** O observador não assume a tarefa. A reprodução lê o percurso da época sem disparar integrações. Reexecutar uma ação mantém a posição. Retornar move a execução. Antes de invalidar dependências, apresentar impacto e exigir confirmação.
- **Vínculos.** Para cada elemento, registrar tela, armazenamento, tabela, função ou evento aplicável. Usar IDs estáveis em português. Vincular a revisão do código à versão do fluxo. Preservar a base da FIRMA e as personalizações locais.

## 6. Faça a revisão de saída

- [ ] O responsável consegue narrar o fluxo inteiro e apontar quem está aguardando quem? É possível reutilizar a ação em outra regra?
- [ ] Cada caminho tem condição ou evento, destino alcançável e saída possível? Há volta sem perda indevida de dados, junção impossível ou laço sem saída?
- [ ] Estão cobertos abandono, retomada, resposta perdida, validação rejeitada, edição concorrente, falha parcial, prazo, cancelamento e repetição?
- [ ] O que conta como tentativa, tempo humano, processamento e espera está definido? Os limites de leitura e de intervenção foram conferidos?
- [ ] Salvar XML BPMN 2.0 com coordenadas, reabrir no bpmn-js, verificar avisos, IDs, bordas, condições, associações e legibilidade. Conferir o desenho geral e ampliações. Usar texto e símbolos além da cor.
- [ ] Para execução, validar o mapeamento no Operaton e percorrer cenários em ambiente de teste. O anexo AssineAi é um desenho funcional com `isExecutable="false"`. Alterar apenas a flag seria insuficiente.
- [ ] Entregar arquivo editável, capturas, tabela de decisões, vínculos de dados e evidências de teste. Informar o que foi observado, o que foi proposto e o que ainda não foi validado.