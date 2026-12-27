# BPMN ao vivo na FIRMA

Especificação funcional e técnica aprovada para o planejamento do [épico #465](https://github.com/matheusbragaalmeida/aFIRMA/issues/465). O primeiro processo será a assinatura digital do AssineAi, acessível pelo Trator Regra de Negócio.

### O que o gestor precisa enxergar

Ao expandir a linha de Assinatura digital, o gestor vê o fluxo inteiro, quem está em cada etapa, as esperas e as falhas. Ao selecionar uma instância, pode reconstruir as ações desde o clique em Nova Assinatura, inclusive se o usuário saiu antes de enviar os documentos.

Uma tentativa de envio que falhou, uma volta para corrigir dados e uma segunda passagem pela mesma tarefa precisam aparecer como fatos distintos. Reproduzir o histórico é seguro. Reexecutar uma ação produz efeitos reais e exige autorização.

### Como revisar o documento

|Parte|O que conferir|
| --- | --- |
|01 a 03|Diferenças em relação ao produto atual, dados temporários, gravação e coleta das assinaturas.|
|04 a 07|Edição das regras, intenções, catálogo, eventos, presença e trabalho sem conexão.|
|08 a 11|Visão do gestor, tempos, dados, reprodução e intervenções.|
|12 e 13|Operaton, falhas, retenção e limites do histórico.|
|14 e 15|Proposta de implementação, testes de ponta a ponta e pontos que ainda precisam de validação.|

Os códigos D01 a D80 identificam as decisões da conversa. As seções marcadas como proposta detalham uma forma de implementá-las. Parâmetros ainda em aberto não são valores padrão.

### Limite desta entrega

**D80** Aprovar primeiro o escopo funcional e técnico. A criação do épico e das novas issues no GitHub fica para depois do aceite. Esta versão não altera a aplicação nem publica um processo no Operaton.

## 01. O que muda no AssineAi

A referência para esta comparação é a revisão d1a354f do projeto aFIRMA, na linha de desenvolvimento 444-coleta-multipla. As condições observadas podem mudar em outras revisões.

|Ponto|Situação observada|Comportamento pretendido|
| --- | --- | --- |
|Início|Preparação registra ASSINATURA_CRIADA com a versão da regra ao criar o envelope.|Identificar a instância no clique inicial. Ao gravar, vincular o envelope e preservar a versão escolhida no início.|
|Rascunho|O assistente mantém listas de signatários e documentos em memória. Os campos pertencem aos signatários.|Registrar mudanças autorizadas e oferecer recuperação conforme a política da atividade.|
|Autenticação|O acesso exige código por e-mail antes da leitura. A assinatura é desenhada na tela.|Restringir o piloto a esses dois recursos. A relação entre eles precisa ficar explícita na interface.|
|Notificação|O envio por e-mail depende do serviço de entrega. O WhatsApp está desabilitado.|Acrescentar a integração de WhatsApp. Cada canal tem resultado e histórico próprios.|
|Monitoramento|O visualizador já marca elementos. O histórico de domínio parte do envelope.|Acompanhar também a preparação, os retornos, os abandonos e as intervenções.|
|Publicação|O validador aceita um subconjunto de BPMN. O desenho funcional entregue está marcado como não executável.|Validar a correspondência com a definição executável antes de ativar a versão.|

### Consequência para a equipe

O arquivo [AssineAi.bpmn](AssineAi.bpmn) continua sendo a referência visual. Um teste deve detectar qualquer caminho, evento ou vínculo perdido na preparação para execução. Abrir o desenho no bpmn.io é apenas a primeira verificação.

## 02. Do clique à gravação

**D01** O clique em Nova Assinatura abre uma instância única e registra autor, instante, regra e versão. O identificador do envelope fica vazio até a criação efetiva. Uma repetição técnica da mesma solicitação precisa recuperar o resultado existente.

**D02** O prazo de abandono é configurável. Prevalece o da atividade, depois o da regra e por fim o da instalação. Diferenciar falta de interação, desconexão e abandono. Uma espera prevista por um signatário não caracteriza abandono do preparador.

**D04** A política do rascunho define quando sincronizar, por quanto tempo guardar e o que recuperar. O histórico de ações tem política própria. Sem sincronização, a recuperação só alcança o último estado disponível.

**D05** Retomar um rascunho permitido reutiliza a mesma instância. O painel registra a retomada e mantém os períodos anteriores sem criar uma hierarquia de sessões.

### Associações de dados no assistente

|Tarefa de usuário|Entradas|Saídas e validação|
| --- | --- | --- |
|Configurar signatários|Lista vazia ou em elaboração, canais e opções permitidos.|Signatários em elaboração. Validar identificação, contato e opções de cada pessoa.|
|Adicionar e nomear documentos|Signatários e documentos já informados.|Documentos em elaboração, com referência ao PDF, nome e páginas. Validar limites.|
|Posicionar campos|Signatários, documentos e campos existentes.|Campos vinculados a pessoa, documento, página e posição. Conferir cobertura.|
|Revisar e finalizar|As três coleções validadas e a versão da regra.|Pedido confirmado. O serviço de criação revalida e grava o envelope uma única vez.|

Usar Data Objects de coleção e associações de entrada e saída. A seta contínua indica a sequência. As associações tracejadas indicam leitura e escrita. A gravação definitiva aponta para o Data Store. Voltar preserva o que continua válido.

## 03. Assinatura, entrega e encerramento

### Regras atuais a preservar no piloto

A preparação aceita de 1 a 100 signatários, de 1 a 10 PDFs, até 20 MB e 100 páginas no total. Aceita até 100 campos, com ao menos um por documento e um por signatário. Isso permite que pessoas diferentes assinem documentos diferentes.

Verificar nome e e-mail. Para WhatsApp, validar o celular com DDD. Se um documento for substituído, conferir as referências de página e os campos afetados antes de permitir a confirmação.

### Caminho após a gravação

|Momento|Regra de negócio e sinal no painel|
| --- | --- |
|Convites|Abrir o acompanhamento por signatário e canal selecionado. Separar pedido de envio, aceite do provedor, entrega confirmada e falha, conforme a evidência recebida.|
|Autenticação|Manter visíveis o pedido e o resultado da verificação. Nunca expor o código. WhatsApp serve para notificação. SMS, selfie e código por WhatsApp ficam fora do piloto.|
|Leitura e aceite|Acompanhar por pessoa a leitura obrigatória, a assinatura na tela e a confirmação da versão. Uma alteração relevante exige nova validação dos aceites afetados.|
|Encerramento|A coleta termina com todos os aceites necessários, recusa, cancelamento ou expiração. Só a conclusão bem-sucedida libera o resultado final em PDF ou ZIP.|

### Parâmetros observados no código

Hoje o convite expira em sete dias a partir da criação do envelope. O código de oito dígitos vale por dez minutos e é invalidado após cinco erros. O reenvio exige intervalo de 60 segundos, com limite de seis por hora. A sessão dura 30 minutos. Esses tempos pertencem à autenticação e à coleta, separados do prazo de abandono.

### Ponto para validação

A proposta inicial preserva o código por e-mail para acesso e a assinatura na tela para o aceite. Se forem alternativas, será preciso definir o que autoriza a leitura e o que comprova o aceite em cada caminho.

## 04. Do desenho à regra executável

**D19** O duplo clique abre os vínculos do elemento conforme o modo e as permissões. Na edição, a linha mostra a intenção, a condição aprovada, os testes e a localização exata da implementação.

|Elemento|O que abrir ou explicar|
| --- | --- |
|Fluxo de sequência|Condição de saída, indicação de caminho padrão, função e revisão do código. No histórico, mostrar o resultado avaliado na ocasião.|
|Tarefa de usuário|Tela e etapa no sistema, componente e fonte. Abrir uma consulta durante o monitoramento sem assumir a tarefa do usuário.|
|Data Object|Coleção, propriedade em memória ou chave de armazenamento, componente responsável e último valor permitido que chegou à central.|
|Data Store|Tabela e colunas autorizadas, consultas, migração e serviço que grava os dados. O vínculo respeita a permissão de leitura.|
|Tarefa automática|Serviço, função ou script e sua versão. Se houver integração, mostrar a operação e o resultado da tentativa.|
|Gateway ou evento|Saídas possíveis, motivo da escolha, condição de espera ou ocorrência que liberou o avanço.|

### Exemplo de decisão exclusiva

Após validar os signatários, a linha Sim leva a Documentos se a lista estiver válida. A saída padrão, marcada com um traço oblíquo, retorna à correção quando nenhuma condição for satisfeita. A interface preserva os dados e indica as pendências.

Proposta de publicação. Validar sobreposição de condições, saídas sem cobertura e ambiguidade entre caminhos. Uma falha técnica ao avaliar a condição deve aparecer como falha, sem tomar silenciosamente o caminho padrão. Condições somente consultam dados.

### Edição por intenção

**D24** A pessoa descreve a intenção em português. A IA propõe a implementação e os testes. O responsável confere as alterações e aprova a versão publicada. A execução usa o código aprovado. Apenas tarefas que exijam IA explicitamente podem chamá-la durante o processo.

## 05. Versões, personalização e catálogo

**D22** A instalação pode criar, duplicar, estender, substituir ou restaurar regras. A base original da FIRMA permanece preservada. O código e as intenções particulares pertencem à instalação. Uma personalização local não cria issue no repositório da FIRMA.

**D23** Na atualização, comparar a base anterior, a nova base e as mudanças locais. A IA explica impactos e sugere combinações. O responsável seleciona o que incorporar, resolve conflitos e testa antes de publicar. A versão anterior continua disponível.

**D25** O catálogo central atribui identificadores estáveis a telas, campos, objetos, tabelas, serviços e código. A IA localiza candidatos no código existente. Uma pessoa valida o vínculo e o sistema sinaliza vínculos quebrados ou ainda pendentes.

**D14** Uma publicação afeta somente novas instâncias. O painel apresenta totais sem duplicação e permite escolher uma versão. Selecionar uma instância abre o desenho correspondente. Comparações destacam diferenças de regra e desempenho entre versões.

### Exemplo de atualização durante o preenchimento

Uma pessoa começou a configurar signatários na versão 4. Enquanto preenche os documentos, a versão 5 entra em vigor. A gravação, a coleta e a reprodução dessa instância continuam ligadas à versão 4. O próximo clique de criação usa a versão 5.

### Evolução separada

**D20** A linguagem própria da FIRMA, em português e inspirada no GeneXus, terá uma issue futura separada, planejada para depois da conclusão do painel ao vivo.

**D21** Essa evolução distinguirá atributos persistentes de variáveis tipadas com o prefixo & e disponibilizará automaticamente as variáveis dos objetos BPMN. Na primeira versão, o usuário escreve somente a intenção e pode inspecionar o código gerado.

Os nomes internos da FIRMA, inclusive eventos, estados, funções, variáveis e comentários, usam português. Contratos externos preservam seus identificadores obrigatórios.

## 06. Central de Eventos e rastreabilidade

**D26** Componentes reutilizáveis, telas, serviços, persistência, presença e integração com o Operaton enviam fatos ao ServicoEventos. A central correlaciona e elimina repetições técnicas. Seu próprio BPMN será documental, sem painel, reprodução ou geração recursiva de eventos.

**D03** Configurar por campo quais ações registrar e como tratar o conteúdo. As opções incluem valor completo, máscara, resumo de integridade, somente ocorrência ou captura desativada. Senhas, códigos temporários, credenciais e tokens ficam sempre fora dos registros.

**D27** Em uma indisponibilidade da central, a criticidade define se a operação pode seguir com indicação de lacuna, se precisa de uma fila durável ou se deve parar por falta de registro obrigatório. A indisponibilidade do motor segue a regra mais restritiva da D60.

### Proposta de registro mínimo

|Grupo|Informações para reconstruir o ocorrido|
| --- | --- |
|Identificação|Identificador único do evento, instalação, regra, versão, instância e envelope quando existir.|
|Local e autoria|Elemento BPMN, ocorrência, pessoa ou serviço, tipo de ação, origem e identificador da operação associada.|
|Tempo e ordem|Horário informado, recebimento no servidor, sequência confirmada da instância e relação com o evento anterior quando conhecida.|
|Mudança|Identificador do objeto e do campo, valores permitidos antes e depois, resultado, motivo e política de captura aplicada.|
|Confiabilidade|Indicação de sincronização, informação ausente ou restrição de acesso. O painel deve distinguir cada situação.|

### Exemplo de uma correção

Ao alterar o e-mail informado, registrar CAMPO_CORRIGIDO. Apagar o conteúdo gera CAMPO_APAGADO. Salvar novamente após uma falha de rede com o mesmo identificador de operação não adiciona uma segunda correção. O mascaramento ocorre antes do envio à central.

## 07. Presença, edição e desconexão

**D06** A colaboração depende da gravação do registro. Depois dela, pessoas autorizadas podem atuar simultaneamente somente nos campos que a regra permitir editar. O sistema verifica essas permissões em cada gravação.

**D09** Antes de gravar o envelope, somente o criador altera o rascunho. O gestor autorizado acompanha as mudanças que chegaram ao painel. A observação não concede acesso de escrita ao assistente.

**D10** O ServicoPresenca atende a todos os Tratores. Informa quem está no mesmo registro, em qual atividade e com qual papel, respeitando as permissões de visualização.

**D07** Aplicar bloqueio exclusivo por campo editável. Quem encontra o campo ocupado vê o responsável. Campos independentes continuam disponíveis.

**D08** Ajustar o bloqueio ao componente. Em um arraste, proteger o objeto até a conclusão ou o vencimento da reserva. Renovar enquanto houver atividade. Depois de uma desconexão, o servidor confirma novamente o direito de editar.

### Trabalho com conexão interrompida

**D17** O padrão permite preencher localmente o que a política autorizar e conservar alterações pendentes. Operações críticas aguardam confirmação. Nenhuma etapa que dependa do Operaton avança enquanto ele estiver indisponível.

**D18** Ao reconectar, aplicar somente mudanças compatíveis com a versão atual. Reunir divergências relacionadas para decisão explícita e registrar CONFLITO_DETECTADO. Impedir que dados excluídos, permissões revogadas ou processos encerrados sejam reativados por uma cópia antiga.

### Exemplo de conflito

Uma pessoa perde conexão enquanto move um campo. A reserva expira e outra pessoa autorizada move o mesmo campo. Na reconexão, mostrar as duas posições e manter a posição já confirmada até a resolução. Uma mudança compatível em outro campo pode seguir.

## 08. A visão do gestor

**D11** A unidade de acompanhamento é a regra de negócio. O gestor abre a regra desejada no Trator. O escopo inicial dispensa um painel global de funcionários.

**D12** Ao expandir uma linha, mostrar simultaneamente indicadores, BPMN ao vivo e Trator de instâncias com filtros, ordenação e paginação. A visão inicial cobre todo o fluxo. Selecionar uma atividade filtra a lista. Limpar a seleção recompõe a visão. Escolher uma instância destaca seu percurso.

**D13** A camada inicial mostra quantas instâncias estão em cada atividade. Permitir salvar preferências pessoais para presença, tempos, esperas, intensidade de uso, retrabalho e abandono. Incluir detalhes de linhas, gateways, dados e eventos relacionados.

**D35** Abrir com todas as instâncias ativas, mesmo iniciadas antes de hoje. Exibir indicadores de hoje com o período visível e oferecer períodos predefinidos. Separar o total de instâncias da quantidade de passagens.

**D36** Atualizar valores sem deslocar linhas, seleção, rolagem ou zoom. Avisar sobre novas linhas disponíveis. O gestor escolhe quando reorganizar a lista.

**D37** Se uma instância sair do filtro, atualizar os totais imediatamente e sinalizar essa linha até a atualização da lista ou mudança de filtro.

**D39** Distinguir observador e executor. Consultar o painel não ocupa campos, não altera o tempo ativo do executor e não impede o reconhecimento de abandono.

### Interação proposta por modo

**D41** Manter gestos previsíveis e adaptar o destino à finalidade do modo. Ações adicionais ficam no menu de contexto, com as permissões correspondentes.

|Modo|Clique|Duplo clique|
| --- | --- | --- |
|Edição|Selecionar elemento.|Abrir configuração, intenção e vínculos.|
|Ao vivo|Filtrar ou destacar percurso.|Inspecionar ocorrências, dados e recursos.|
|Reprodução|Localizar no histórico.|Abrir o detalhe no instante selecionado.|

## 09. Histórico e reprodução

**D15** Permitir alternar entre ao vivo e reprodução. Oferecer pausa, velocidade, busca por instante, avanço e retrocesso por evento ou atividade, filtros, marcadores e salto de inatividade com duração original visível. Exibir o diagrama da época. A reprodução nunca envia convites nem executa ações.

**D38** Se chegarem eventos durante uma pausa, acrescentá-los à linha do tempo sem mover o cursor. O retorno ao vivo deve ser explícito.

**D42** Oferecer um Trator de Data Objects em modo de leitura. Consolidar os objetos das instâncias filtradas na regra, mantendo o vínculo com a pessoa, a versão e a ocorrência de origem.

**D43** Identificar se o dado veio da memória, de rascunho sincronizado, de registro definitivo ou de reconstrução histórica. Mostrar a última sincronização. Durante uma desconexão, marcar o último valor conhecido e a lacuna.

**D44** Apresentar por padrão o horário informado para a atividade. Permitir consultar o horário e a ordem de recebimento no servidor. Preservar os dois quando houver atraso ou diferença entre relógios.

**D45** Comparar versões ou dois instantes. Mostrar valor anterior e posterior por campo segundo as permissões e a captura realizada na época. Ausência de registro não significa exclusão.

### Limites da primeira versão

**D46** Reproduzir o percurso BPMN e os dados disponíveis. A reconstrução visual de telas fica fora do escopo.

**D47** A consulta fica dentro do painel, sem exportação dos dados de monitoramento.

**D48** Monitorar somente instâncias iniciadas após a ativação. Manter acessível o histórico anterior que já existe, sem preencher retroativamente eventos ausentes.

### Exemplo de reprodução

O gestor pausa na segunda visita a Documentos e compara os campos com a primeira. Se a edição ocorreu sem conexão, a reprodução indica quando ela chegou ao servidor. O gestor pode investigar o intervalo sem atribuir ao usuário uma ação que não foi observada.

## 10. Contagens, tempos e alertas

**D31** Manter contadores independentes para entradas, retornos, tentativas, erros, correções, exclusões de conteúdo e sucessos. Uma passagem pode conter várias correções e nenhuma nova entrada.

**D76** A partir da segunda passagem, mostrar 2×, 3×, 4× e assim por diante em atividades, gateways, eventos e linhas percorridas. Na reprodução, o contador reflete somente o que ocorreu até o instante escolhido.

**D32** Separar duração total, tempo em atividade estimado, inatividade e tempo desconectado. Identificar períodos sem informação suficiente. O tempo desconectado não permite inferir se houve trabalho local.

**D33** Distinguir trabalho humano, processamento automático e espera por terceiros. Evitar somar intervalos sobrepostos para calcular o tempo decorrido.

**D34** No paralelismo, informar o tempo decorrido e também soma, mínimo, máximo, média e número de participantes. Se três pessoas começam juntas e levam 2, 4 e 6 minutos, decorrem 6 minutos. A soma é 12, o mínimo é 2, o máximo é 6 e a média é 4.

### Alertas independentes do andamento

**D28** Configurar no elemento BPMN a condição, o limite, a gravidade, os destinatários e os canais por e-mail ou WhatsApp. Aceitar intenção em português. A avaliação do alerta não muda o caminho do processo.

**D29** Usar apenas os estados ATIVO e RESOLVIDO. Agrupar repetições do mesmo problema, encerrar automaticamente quando a condição cessar e evitar escalonamentos na primeira versão.

**D30** Exibir o alerta na linha recolhida da regra, no elemento BPMN e no Trator de instâncias. A navegação deve levar aos afetados sem exigir abertura manual de cada atividade.

### Exemplo de leitura

Se uma pessoa entrar duas vezes em Signatários e corrigir três campos na segunda visita, o elemento mostra 2×. O detalhe mostra duas entradas, um retorno e três correções. O total da regra continua sendo uma instância.

## 11. Intervenção e reexecução

**D40** A intervenção normal ocorre na tela funcional vinculada. O painel permite comandos reais específicos quando habilitados pela política da atividade, mantendo a consulta e a reprodução em modo de leitura.

**D71** Se o envio de uma notificação falhar, exibir a falha e permitir os demais passos independentes. O gestor pode contornar ou reenviar. Preservar confirmações de canal e exigências de autenticação. Falha de entrega não equivale a recusa do signatário.

**D72** Cada atividade define como tratar falhas e se o gestor pode reexecutá-la. Verificar permissão, estado atual e resultado anterior antes de liberar o comando.

**D73** Usar por padrão os dados atuais válidos. Permitir os dados originais somente quando autorizados e ainda aplicáveis. Mostrar a escolha na confirmação e registrar autor, motivo, dados utilizados e resultado.

**D74** Reexecutar apenas a ação mantém a posição do processo. Retornar à etapa move a execução e percorre novamente as etapas necessárias. A interface precisa nomear esses comandos separadamente.

**D75** Uma repetição intencional cria outra ocorrência na mesma instância. Uma repetição técnica do mesmo comando não cria ocorrência adicional nem duplica o efeito.

**D77** Uma nova passagem usa os dados atuais e preserva os anteriores. Restaurar um valor também gera um fato novo. Conteúdo assinado permanece preservado. Uma versão alterada exige os aceites aplicáveis.

**D78** Revalidar apenas as dependências afetadas. Trocar um PDF exige conferir seus campos, leitura e aceites. Uma correção de canal não invalida automaticamente um documento assinado.

**D79** Antes de confirmar uma mudança com efeitos relevantes, destacar no BPMN as etapas afetadas e explicar o que será repetido, preservado ou invalidado. Recalcular o impacto se os dados mudarem durante a decisão.

### Exemplo de reenvio

Um convite por e-mail foi entregue e o WhatsApp falhou. O gestor reenvia só o WhatsApp. O painel mostra outra tentativa nesse canal, preserva a entrega por e-mail e mantém o signatário na etapa em que estava.

## 12. Operaton e continuidade

**D58** Integrar o Operaton desde o início pelo AssineAi. Estender a execução às demais regras de forma progressiva. Usar o bpmn-js para desenhar e apresentar os dados de execução e reprodução que a FIRMA fornece.

**D59** Gerenciar pelo Trator de Serviços. Permitir uma instalação em Docker local, um serviço já existente ou uma conexão externa configurada e verificada.

**D61** Incluir o Operaton na instalação mínima da FIRMA. Verificar a comunicação e a definição publicada antes de habilitar a execução de uma regra.

**D62** No Docker local, usar o mesmo servidor PostgreSQL com bancos e contas separados para a FIRMA e o Operaton.

**D63** Coordenar cópias e restauração por padrão. Permitir manutenção individual controlada. Incluir bancos, objetos do MinIO, configurações e estado necessário do Redis. Validar as referências e a retomada em um teste de restauração.

**D64** O Operaton controla a execução, as transições e as definições implantadas. A FIRMA mantém a regra de negócio, intenções, dados de domínio, vínculos, monitoramento e histórico. Integrar pelas APIs oficiais.

### Tratamento de indisponibilidade

**D60** Bloquear todas as ações que dependam do motor quando indisponível. Preservar consultas independentes e rascunhos permitidos. Um clique sem confirmação não pode aparecer como execução iniciada com sucesso.

**D65** Não repetir automaticamente operações de integração que falharam. Rastrear o comando, corrigir a causa e conferir o efeito realizado antes de decidir o próximo passo.

**D66** Limitar o bloqueio ao alcance do problema, que pode afetar uma instância, atividade, versão ou o motor inteiro.

**D67** Centralizar registros técnicos e permitir abrir a consulta já filtrada pela falha observada, mantendo as restrições de acesso e os dados protegidos.

**D68** Retomar automaticamente apenas quando a correção e a consistência forem verificadas. Se o efeito anterior continuar incerto, manter o bloqueio para análise humana.

## 13. Supervisão, acesso e retenção

**D69** Verificar a saúde dos serviços periodicamente e também ao detectar falhas. A verificação de saúde não repete o comando de negócio.

**D70** Consolidar o alerta de uma mesma indisponibilidade e oferecer acesso direto às regras, elementos e instâncias afetados.

**D56** Preparar a autorização por perfil, regra e função, separando consulta, acesso ao conteúdo e ações reais.

**D57** Na primeira versão, restringir o painel ao administrador da instalação. As referências ao gestor descrevem a função de supervisão. Criadores e signatários continuam usando as telas normais conforme seus direitos.

### Ciclo dos dados de monitoramento

**D49** Configurar retenção por instalação, regra e categoria de evento. Os prazos precisam ser definidos antes da ativação em produção.

**D50** Ao vencer o prazo, marcar como PENDENTE_EXCLUSAO e notificar o responsável. A exclusão exige que uma pessoa autorizada clique em Excluir. O vencimento sozinho nunca elimina dados.

**D51** Disponibilizar um Trator de Retenção central com filtros, estimativa de espaço e seleção individual ou em lote.

**D52** Enquanto aguarda exclusão, o histórico continua consultável normalmente pelos perfis autorizados.

**D53** Limitar a exclusão aos registros de monitoramento selecionados. Preservar os registros de negócio, os documentos originais, as evidências do módulo de assinatura e as definições BPMN.

**D54** Manter apenas agregados anônimos que não permitam reidentificação. Suprimir recortes que revelem uma pessoa por combinação de filtros.

**D55** No mesmo painel, indicar quando o detalhe de um agregado deixou de estar disponível. Bloquear a reprodução do trecho excluído.

**D16** Usar inicialmente o PostgreSQL com controle de acesso. O histórico serve à análise operacional. A verificação de integridade está prevista na [issue 464](https://github.com/matheusbragaalmeida/aFIRMA/issues/464) após a conclusão do painel. Esta versão não garante prova digital ou inviolabilidade.

## 14. Proposta de implementação

Os blocos abaixo sugerem uma divisão de trabalho. A aprovação desta especificação antecede a abertura do épico. Identificação, versionamento, proteção de dados e autorização começam na primeira entrega que registra informações.

|Etapas propostas|Entrega verificável|
| --- | --- |
|01. Infraestrutura|Operaton ativo, conexão, bancos isolados, cópia coordenada, restauração e diagnóstico.|
|02. Catálogo e 03. Editor|Identificadores estáveis e navegação do BPMN até telas, objetos, serviços e código.|
|04. Intenções|Geração assistida, testes, aprovação e publicação de uma versão executável com seus vínculos.|
|05. Eventos e 06. Presença|Central, diagrama documental, deduplicação, identificação de observadores e controle de edição.|
|07. Instrumentação e 08. Rascunhos|Primeira instância desde o clique, assistente completo, sincronização, abandono, coleta e canais.|
|09. Painel e 10. Instâncias|Visão geral por regra, filtros cruzados, dados em memória sincronizados e detalhamento por pessoa.|
|11. Reprodução e 12. Métricas|Histórico por versão, percurso, contadores, comparação e tempos com paralelismo.|
|13. Alertas e 14. Intervenção|Tratamento de falhas, simulação do impacto, reenvio e retorno controlados.|
|15. Versões e 16. Retenção|Comparação de atualizações, incorporação seletiva, fila de exclusão e agregados anônimos.|
|17. Homologação|Validar os cenários da seção 15 com dados de teste, incluindo indisponibilidade e reconciliação.|

### Contrato proposto entre a FIRMA e o motor

Criar uma referência durável para o clique e correlacioná-la à instância do Operaton. Vincular a versão funcional, a definição executável e a revisão de código. Adicionar o envelope à mesma referência ao gravar. Cada comando tem identidade própria e um resultado consultável.

Se a resposta se perder, consultar o estado da operação antes de liberar outra execução. Confirmar a retomada pelo estado verificado. O histórico deve indicar os períodos de incerteza e as intervenções.

## 15. Critérios de aceite e revisão

Cenários propostos para a homologação do piloto. Estes testes descrevem resultados esperados do futuro sistema.

|Cenário|Resultado observável|
| --- | --- |
|01. Abandono e volta|Sair antes da criação, exceder o prazo e retomar. Ver uma instância, nenhuma criação antecipada de envelope e o último rascunho sincronizado.|
|02. Mudança de versão|Publicar outra versão durante o preenchimento. A instância preserva o desenho original até a reprodução. O próximo início usa a nova versão.|
|03. Correções|Voltar, apagar um campo e corrigir outro. Conferir as passagens, os contadores distintos e a ausência de códigos secretos no histórico.|
|04. Presença e conflito|Observar sem ocupar campo. Simular uma reserva vencida e uma edição concorrente autorizada. A reconexão não sobrescreve o valor confirmado.|
|05. Entrega parcial|Falhar só o WhatsApp e reenviar esse canal. Preservar e-mail, posição da instância e histórico das duas tentativas.|
|06. Falha do motor|Perder uma resposta após a execução. Bloquear a operação ambígua, reconciliar o efeito e retomar sem duplicar o envelope.|
|07. Reprodução|Pausar, receber eventos e rever uma passagem anterior. Manter o cursor e comprovar que não houve envio nem alteração de dados.|
|08. Retenção|Vencer o prazo e conferir a consulta normal. Após exclusão explícita, verificar documentos e aceites intactos e agregados seguros.|
|09. Atualização local|Personalizar uma regra e atualizar a base. Ver as diferenças, incorporar uma mudança e conferir que a base original e as escolhas locais foram preservadas.|

### Pontos em aberto

Confirmar a relação entre código por e-mail e assinatura na tela. Definir o tratamento quando todos os canais falharem, os campos editáveis após a gravação e os prazos de presença, abandono, sincronização e retenção. Validar o mapeamento executável do desenho e os limites de acesso ao conteúdo.

Os parâmetros em aberto devem continuar identificados até a definição de cada um.