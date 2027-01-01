# Requisitos e prioridades da FIRMA

## Visão do produto

Cada instalação da FIRMA atende uma única pessoa ou empresa. Pessoas da mesma equipe podem trabalhar com permissões diferentes. Clientes, fornecedores e signatários participam dos processos dessa instalação. Hospedar negócios independentes na mesma instância como um SaaS multiempresa está fora do escopo.

O BPMN é o coração da FIRMA. O mesmo mapa liga a regra desenhada, a execução e o acompanhamento ao vivo. Cada etapa pode abrir uma tela, chamar um serviço, enviar uma mensagem, acionar um fluxo do n8n ou aguardar uma decisão.

Quem conhece o negócio deve poder desenhar como o trabalho acontece, decidir quando cada etapa avança e acompanhar o resultado em uma única interface. A FIRMA reúne ferramentas de gestão e relacionamento com clientes para executar as ações escolhidas.

A [filosofia](FILOSOFIA.md) explica os quatro pilares. Este documento define as entregas e seus critérios de aceite. As [especificações técnicas](TECHSPECS.md) detalham como os sistemas se integram.

## Prioridades

| Etapa | Resultado esperado |
| --- | --- |
| Base de acesso | O administrador [configura a instalação](#instalação-inicial), [entra com passkey](#acesso-pelo-navegador-com-passkey) e consulta o cadastro no Trator. |
| Primeira entrega funcional, em revisão | Concluir uma [assinatura digital](#primeira-entrega-funcional-assinatura-digital) e acompanhar a regra **+ Assinatura** do convite ao PDF final. Validar primeiro o e-mail, depois os demais canais e métodos. |
| Evolução | Fazer o [Trator de Regras de Negócio](#trator-regras-de-negócio) executar processos personalizados a partir de regras publicadas. |
| Em estudo | Aplicar as mesmas ações a outros negócios, como a [produção musical independente](#produção-musical-independente). |

## Trator Regras de Negócio

Uma regra reúne um objetivo, etapas, condições para avançar e um resultado que encerra o processo. No caso da assinatura, o PDF final só fica disponível depois que todos os signatários obrigatórios concluem o aceite.

No **Trator de Regras de Negócio**, a pessoa cria e publica a regra. No **Trator de Assinatura**, prepara e acompanha cada pedido de assinatura, chamado de **envelope**.

### BPMN ao vivo no Trator

Quem executa o trabalho usa o Trator, os formulários e os assistentes habituais. Quem supervisiona abre a regra e acompanha, no mesmo desenho, as pessoas, os dados, as decisões e as automações. O primeiro percurso é **+ Assinatura**, de **Nova Assinatura** até o PDF final ou outro desfecho. A homologação do [épico #465](https://github.com/matheusbragaalmeida/aFIRMA/issues/465) exige demonstrar uma segunda regra com os mesmos componentes.

#### O que o gestor vê ao abrir uma regra

Na primeira versão, só o administrador da instalação acessa o painel. O servidor verifica separadamente a autorização para acompanhar a regra, consultar conteúdo e executar comandos. Criadores e signatários mantêm seus acessos normais às telas de negócio. A consulta abrange a regra aberta e respeita as restrições de cada recurso.

Ao expandir a linha de uma regra publicada, apresentar três vistas simultâneas e coordenadas.

| Vista | Ao abrir | Ao interagir |
| --- | --- | --- |
| Indicadores | Mostrar os números de hoje com período visível. Distinguir instâncias únicas de passagens. | Permitir outros períodos e comparar versões sem duplicar instâncias. |
| BPMN ao vivo | Mostrar o fluxo inteiro com o número de instâncias em cada atividade, inclusive as iniciadas antes de hoje. | Selecionar um elemento filtra a lista. Permitir camadas pessoais de presença, tempos, esperas, intensidade de uso, retrabalho e abandono. |
| Trator de instâncias | Listar todas as instâncias ativas com filtros, ordenação e paginação. | Selecionar uma linha abre a versão daquela instância e destaca o percurso. Limpar a seleção recompõe a visão do conjunto. |

Quando um evento chega, atualizar os totais e o desenho sem deslocar a seleção, o zoom, a rolagem ou a ordem das linhas. Sinalizar novas linhas disponíveis. Se uma instância sair do filtro, descontá-la imediatamente dos totais e manter a linha sinalizada até o gestor atualizar a lista ou mudar o filtro. Permitir consultar atividades, gateways, linhas, eventos e objetos de dados. Em uma regra sem publicação, identificar o rascunho e não exibir execução fictícia.

**Exemplo de aceite.** Uma assinatura de ontem aguarda Ana e Beto. Hoje, outra pessoa começa uma assinatura na versão nova. O painel deve mostrar duas instâncias e distinguir as duas esperas da primeira. Ao selecionar a assinatura de ontem, o gestor vê o desenho original. Quando Ana assina, o painel indica que falta Beto, sem tirar o gestor da seleção. Observar não ocupa campos, soma tempo de trabalho ou impede o reconhecimento de abandono.

#### De onde vem cada informação

A [Central de Eventos da #470](docs/bpmn/ServicoEventos.bpmn) recebe fatos de componentes, telas, serviços, persistência, presença e Operaton. Cada fato identifica ator, origem, regra e versão, instância, elemento, ocorrência, comando e causa quando conhecida. O identificador da instância existe antes do envelope. Correlacionar o histórico do AssineAi com o mesmo fato para evitar contá-lo duas vezes. Uma retransmissão técnica conserva a ocorrência. Uma nova ação intencional gera outra ocorrência na mesma instância.

Mostrar por padrão a hora informada pela atividade. Preservar também a hora e a ordem de recebimento no servidor. O Trator de objetos de dados agrega os objetos das instâncias filtradas em leitura, com pessoa, versão e ocorrência de origem. Distinguir memória, rascunho sincronizado, registro definitivo e reconstrução histórica. Indicar a última sincronização e diferenciar atraso, falta de registro e acesso restrito. Comparar valores em dois instantes apenas quando houver captura e autorização. Ausência de evidência não comprova exclusão.

Aplicar a política por campo antes da transmissão. Permitir valor integral, máscara, resumo de integridade, somente ocorrência ou captura desativada. Senhas, códigos temporários, credenciais e tokens ficam sempre de fora. O histórico operacional usa PostgreSQL com controle de acesso. A central não monitora a si mesma. Seu desenho é documental, sem execução, reprodução ou painel próprio.

| Se a central estiver indisponível | Resultado exigido |
| --- | --- |
| A operação admite perda do registro | Prosseguir e sinalizar a lacuna ao gestor. |
| A operação admite registro posterior | Prosseguir somente após confirmação da fila durável. Ao recuperar, conferir e gravar uma única vez. |
| A evidência é obrigatória no ato | Bloquear antes do efeito de negócio e explicar a pendência. |

Se o motor estiver indisponível, prevalece o bloqueio das operações que dependem dele. A falta de confirmação nunca aparece como sucesso.

#### Presença, trabalho simultâneo e retomada

Antes da gravação, só o criador altera o rascunho. Depois, participantes autorizados podem trabalhar em campos independentes. O serviço de presença identifica quem executa, observa e mantém a reserva de cada campo ou objeto. Renovar a reserva enquanto houver atividade. Ao reconectar, confirmar posse, permissões e versão antes de aplicar mudanças. Agrupar divergências para decisão explícita e registrar `CONFLITO_DETECTADO`.

Distinguir inatividade, desconexão, espera prevista e abandono. O prazo da atividade prevalece sobre o da regra e, em seguida, o da instalação. O rascunho segue sua própria política de sincronização e recuperação. Retomar reutiliza a instância original e preserva os períodos anteriores. Se o participante estiver desconectado, mostrar o último dado confirmado e permitir localmente apenas o preenchimento autorizado.

#### Reprodução, medição e intervenção

Alternar explicitamente entre **Ao vivo** e **Reprodução**. A reprodução percorre os fatos armazenados sem disparar serviços ou alterar dados. Oferecer pausa, velocidade, busca por instante, avanço e retrocesso por evento ou atividade, filtros, marcadores e salto de inatividade com duração visível. Durante a pausa, os novos fatos entram na linha do tempo sem mover o cursor. A partir da segunda passagem, mostrar 2×, 3× e assim por diante nos elementos percorridos, até o instante consultado. A reprodução mostra percurso e dados disponíveis, sem gravação de tela ou exportação do monitoramento.

Contar separadamente entradas, retornos, tentativas, erros, correções, exclusões e sucessos. Distinguir trabalho humano estimado, automação, espera externa, inatividade, desconexão e intervalos desconhecidos. Para três participantes que começam juntos e levam 2, 4 e 6 minutos, mostrar 6 minutos decorridos, 12 de soma, mínimo 2, máximo 6 e média 4.

Configurar alertas por elemento com condição, limite, gravidade, responsáveis e canais. Agrupar o mesmo problema, marcar **ATIVO** até cessar a causa e então **RESOLVIDO**. Mostrar o alerta na linha recolhida, no mapa e nas instâncias afetadas sem mudar o percurso da regra.

A intervenção comum abre a tela funcional. Quando a atividade autorizar comandos reais, **Reexecutar ação** mantém a posição e **Retornar à etapa** percorre de novo as dependências necessárias. Antes de confirmar, verificar o resultado anterior, destacar no mapa o que será repetido, preservado ou invalidado e recalcular o impacto se os dados mudarem. Registrar autor, motivo, dados usados e resultado. Preservar conteúdo assinado, entregas bem-sucedidas e aceites ainda válidos. Reenviar um WhatsApp com falha não repete o e-mail entregue.

#### Retenção e liberação

Monitorar somente instâncias iniciadas após a ativação. Manter o histórico anterior sem inventar fatos. Definir os prazos por instalação, regra e categoria antes de ativar em produção. Ao vencer, marcar `PENDENTE_EXCLUSAO` e notificar o responsável. O detalhe continua consultável até uma pessoa autorizada confirmar a exclusão no Trator de Retenção, com filtros, estimativa de espaço e seleção individual ou em lote.

Excluir somente os dados de monitoramento selecionados. Preservar documentos, registros de negócio, evidências da assinatura e definições BPMN. Manter apenas agregados anônimos, suprimir recortes que permitam reidentificação e sinalizar os trechos indisponíveis para reprodução.

A [especificação das 80 decisões](https://github.com/matheusbragaalmeida/aFIRMA/blob/c75158a3ab4b22d736fde6eda9b37d81a75d4507/docs/bpmn/Especificacao.md) orienta a entrega incremental. A primeira demonstração reúne eventos (#470), presença (#471), execução (#472), retomada (#473), painel (#474), inspeção (#475) e reprodução (#476). O fechamento exige ainda autoria por intenção (#469), métricas, alertas e comandos (#477 a #479), atualização segura, retenção e homologação em outra regra (#480 a #482).

### Criar e publicar

1. A aba **Regra de Negócio**, após **GLOBAL**, abre a lista de processos. O primeiro acesso à lista registra o rascunho de **+ Assinatura**.
2. No editor visual, a pessoa combina telas e ações cadastradas na FIRMA. Ao selecionar uma etapa, vê a descrição abaixo do diagrama BPMN.
3. **Salvar rascunho** mantém a edição. Antes de publicar, o editor aponta etapas sem vínculo válido com uma tela, ação ou evento conhecido. Uma etapa válida sem evento no histórico pode ser publicada e aparece como **sem registro**.
4. **Publicar** registra versão, data e autor. Cada envelope conserva uma cópia do diagrama vigente na criação. A primeira publicação de + Assinatura libera a criação de assinaturas pelo Operaton. Versões posteriores só afetam novos envelopes.

**Visualizar** abre a última versão publicada em leitura. A expansão ao vivo inclui os indicadores e as instâncias somente para o administrador autorizado. Se ainda não houver publicação, identifica o rascunho em leitura. **Editar** abre o rascunho na própria linha. A consulta de uma atividade abre sua tela em outra aba com informações fictícias. A consulta de uma instância específica exige permissão para os dados da execução.

O duplo clique em um elemento ou **Ver vínculos** abre o painel à direita. Em telas estreitas ele fica abaixo do diagrama. Em **Telas**, a pessoa localiza Signatários, Documentos e Campos. O administrador com Engenharia ativa pode navegar daí até **Dados** e **Código**, conferir sugestões em **Vínculos** e confirmar ou remover associações no rascunho. A consulta mostra referências, sem carregar documentos ou dados pessoais.

Uma sugestão pendente é opcional. Ao confirmar, a pessoa torna o recurso necessário naquela etapa. Renomear a tela preserva a referência. Um recurso confirmado ausente ou incompatível impede publicar e identifica a etapa. Corrija o recurso ou remova a associação no rascunho. A publicação preserva as versões anteriores.

Inicialmente, qualquer pessoa autenticada no espaço de trabalho pode consultar, editar e publicar o modelo. Isso não concede acesso ao painel, aos dados de execução ou aos comandos reais. A gestão futura de cargos e funcionários definirá as permissões por conta.

### Decisões de produto do épico #465

A pessoa descreve a intenção em português. A IA propõe código e testes para revisão. A execução usa apenas a implementação aprovada. A instalação pode duplicar, estender ou restaurar regras preservando a base original. Antes de atualizar, comparar a base anterior, a nova e as personalizações locais. O responsável resolve conflitos e testa antes da publicação.

O modelo aprovado de + Assinatura evolui na mesma regra. A instalação incorpora a atualização sem perder escolhas locais. A publicação só afeta novas instâncias. Cada instância anterior termina na sua versão. A linha abre diretamente o BPMN da regra. Publicar + Assinatura valida os caminhos e as associações de dados e implanta a definição no Operaton. A edição pode salvar tratamentos novos em rascunho enquanto aguardam implementação.

A regra escolhe métodos de autenticação, combinações e momentos de verificação. O padrão exige código por e-mail antes da leitura e assinatura na tela. Se todos os canais falharem para uma pessoa, a regra padrão sinaliza o impedimento, preserva entregas bem-sucedidas e permite que as demais prossigam. A conclusão aguarda todos os obrigatórios. Reenviar mantém o destinatário original. Conferir o resultado da tentativa anterior antes de repetir.

Depois de gravar, aplicar o tratamento autorizado na atividade. Se a correção exigir alterar o envelope e não houver caminho de correção publicado, cancelar e criar outro envelope. Ao cancelar, oferecer duplicação em nova instância relacionada. Copiar signatários, PDFs originais, posições e configuração de autenticação. Descartar convites, códigos e assinaturas na cópia. Conferir antes de enviar.

A seção Dados deve distinguir entrada, processamento, saída e persistência. Cada variável ou atributo leva à definição, aos pontos de escrita e leitura e aos nós dependentes. O código abre no Monaco em outra aba, com explorador da atividade, trecho destacado, contexto e menu de navegação. Referências a versões históricas precisam de fonte verificada daquela versão. Não atribuir o código instalado a uma versão histórica sem essa evidência.

A simulação completa exige Operaton isolado, serviços fictícios e dados sem vínculo com produção. Oferecer abertura da tela, execução a partir de um nó com pré-condições e execução desde o início. O BPMN acompanha em tempo real o percurso, as esperas, os retornos e as falhas com texto e cor. Permitir pausa e avanço por atividade, decisão e linha Java ou JavaScript. Alterar variáveis e guardar cenários com resultado esperado e observado apenas na simulação. Não permitir depuração de processos reais.

A consulta comum respeita os recursos autorizados. Código, rastreabilidade técnica e depuração exigem Engenharia ativa e administrador da instalação. Uma sessão de simulação não concede acesso à produção. A ordem de implantação é Trator e catálogo, motor e instrumentação do AssineAi, simulação isolada e depuração. A liberação de cada etapa exige evidência própria.

### Acompanhar e executar

O plano mínimo inclui o Operaton. Sem vínculo verificado e definição executável da versão publicada, Nova Assinatura fica bloqueada. Não há execução alternativa. No AssineAi, Nova Assinatura inicia a instância e fixa a versão publicada da regra. O envelope nasce na gravação. A FIRMA conserva os dados de negócio, o histórico e os vínculos entre regra, versão, instância, comando e resultado. O Operaton coordena as transições pelas APIs oficiais.

No Trator de Serviços, a pessoa escolhe Docker local, instalação existente ou conexão externa. Antes de liberar a execução, a FIRMA verifica a comunicação e a definição publicada. Se a credencial for recusada, a pessoa pode corrigir a configuração e retomar sem redefinir a senha.

A FIRMA verifica a saúde do motor periodicamente e quando uma chamada falha. Um alerta por indisponibilidade reúne os itens afetados e abre os registros técnicos filtrados conforme as permissões. O bloqueio alcança somente a atividade, instância, versão ou motor afetado. Consultas independentes e rascunhos permitidos continuam disponíveis, inclusive durante falhas de conexão.

Se a resposta se perder, a FIRMA mantém o comando pendente de conferência. A verificação de saúde nunca repete uma operação de negócio. A retomada automática exige correção confirmada e resultado reconciliado. Se houver dúvida sobre o efeito, a operação permanece bloqueada para conferência humana.

No Docker local, a FIRMA e o Operaton usam bancos e contas separados no mesmo PostgreSQL. Por padrão, a restauração coordena os dois bancos, os objetos do MinIO, as configurações e o estado necessário do Redis. A manutenção individual mantém bloqueadas as operações dependentes até a validação das referências e da retomada.

- **Visualizar** e **Histórico** alternam o conteúdo abaixo da linha do envelope. Apenas uma linha fica aberta. O diagrama pode ocupar a área do navegador e voltar à linha sem perder seleção ou zoom.
- Ao passar o mouse ou focar uma etapa pelo teclado, a pessoa vê estado, responsável, horários e dados úteis. Ao selecionar, abre os detalhes permitidos. Senhas, tokens e códigos de verificação ficam fora das duas visualizações.
- Destacar apenas etapas confirmadas pelo histórico. Exibir **sem registro** onde faltar evidência. Distinguir um envio aceito pelo provedor de uma entrega confirmada.
- Agrupar repetições em uma etapa, por exemplo **2 enviados, 1 pendente**. Nos detalhes, ordenar os eventos por data e hora e identificar signatário e tentativa.

O acompanhamento por versão vale para assinaturas criadas a partir desta entrega. Os envelopes anteriores permanecem consultáveis. Para aprovar o Trator, o responsável pelo produto deve criar e publicar a regra **+ Assinatura** e comparar o diagrama de uma assinatura real em homologação com o histórico, incluindo as lacunas.

## Primeira entrega funcional: assinatura digital

**Nova Assinatura** abre o assistente no Trator de Assinatura. O primeiro marco é validar o caminho completo por e-mail. Até aqui, a revisão manual cobriu apenas o envio do e-mail.

### Inventário do wizard atual

| Etapa | Escopo da revisão |
| --- | --- |
| Preparação | Empresa, signatários, documentos e campos. A criação de envelopes e a assinatura direta dispensam tipo de documento e declaração de formalidades. Preservar evidências anteriores. |
| Convite | E-mail, WhatsApp, SMS e compartilhamento manual do link. |
| Signatário | Assinatura na tela, rubrica, códigos por e-mail, WhatsApp ou SMS e selfie. |
| Empresa | Participação opcional, etapa manual quando configurada, aplicação automática de certificado cadastrado e validação do selo ICP-Brasil. |
| Acompanhamento | Histórico do envelope e de cada signatário, substituição de convite, cancelamento, verificação, PDF final e evidências. |

Na preparação do AssineAi, cada signatário pode receber o convite por e-mail se houver origem pública, SMTP, remetente e proteção da fila configurados. A opção começa desmarcada. Gerar uma prévia não solicita envio. Ao confirmar a criação, mantenha a cópia do link disponível para todos. O pedido de envio, o aceite do servidor e o recebimento comprovado são eventos distintos. O código de acesso continua obrigatório antes do PDF.

No compartilhamento manual, reutilizar o convite existente. O signatário confirma o e-mail por código antes de abrir o PDF, percorre as páginas, desenha a assinatura ou rubrica e aceita o documento. O histórico registra o aceite e os resumos dos documentos. Se o criador tiver certificado cadastrado, o AssineAi o aplica a cada PDF final após os aceites.

Quem já assinou pode baixar uma cópia parcial identificada enquanto aguarda os demais aceites. Após a conclusão, o convite entrega o mesmo PDF final disponível no Trator. Para vários documentos, entrega um ZIP com os PDFs finais individuais na ordem do envelope, sem alterar seus bytes. Se faltar um arquivo final, informar indisponibilidade e preservar o histórico.

### Consulta no Trator

**Colunas** permite escolher os campos consultáveis e preservar a seleção. Arquivos são acessíveis por link conforme as permissões. A grade exclui senhas, tokens e códigos de verificação. Nos Tratores GLOBAL e de Assinatura, a pessoa pode arrastar colunas dentro da faixa livre ou fixada. A ordem e os filtros ativos são restaurados ao recarregar no mesmo navegador.

Clicar em um valor no cabeçalho aplica o filtro. Texto e período exigem confirmação. O AssineAi exibe datas e horas no formato brasileiro. O filtro aceita atalhos e inclui o último dia inteiro do período.

### Critérios para liberar uma opção

Mapear todas as etapas, canais e métodos no diagrama, inclusive os que dependem de serviços externos. Enquanto estiverem em revisão, manter as opções visíveis e desabilitadas. Retirar do fluxo publicado qualquer opção adiada por decisão explícita.

Cada opção exige execução real em homologação, teste automatizado de regressão e validação pessoal do responsável pelo produto no caminho de sucesso. Para cada canal, confirmar recebimento e abertura do convite. Para cada método, confirmar conclusão, histórico e disponibilidade do PDF após todos os aceites. Falhas podem ser validadas apenas por automação.

**A entrega permanece em revisão.** A suíte anterior foi retirada. Cada regressão obrigatória continua pendente até haver evidência. Antes de criar ou executar testes, seguir os avisos e registros de [manutenção](MANUTENCAO.md).

### Roteiro de aceite manual

1. Abrir **+ Assinatura** no Trator de Regras de Negócio, salvar, publicar e conferir a versão.
2. Em **Nova Assinatura**, preparar um PDF e percorrer todos os passos. Usar destinatários fictícios e confirmar a entrega de cada canal no [ambiente configurado](TECHSPECS.md#sms-e-whatsapp).
3. Abrir o convite como signatário. Percorrer cada método previsto, inclusive os caminhos da empresa.
4. Conferir estado do envelope, PDF, evidências, versão da regra e correspondência entre diagrama e histórico.
5. Registrar caminhos aprovados e pendências. A entrega só fecha após o aceite pessoal de todas as etapas e as regressões obrigatórias.

### Cobertura de falhas

Inventariar falhas de preparação, armazenamento, envio, reenvio, abertura, verificação, assinatura, finalização e entrega. Incluir entradas inválidas, falta de permissão, expiração, indisponibilidade, repetições e concorrência quando aplicáveis. Para cada falha, inclusive as descobertas depois, registrar reprodução, estado do documento, mensagem, evento no histórico e recuperação ou encerramento. Cobrir cada cenário com regressão antes de liberar a etapa.

| Situação | Resultado esperado |
| --- | --- |
| Envio falhou ou o link expirou | Registrar a falha. Com envelope aberto e conteúdo intacto, reenviar ou renovar apenas o convite pendente. Registrar o reenvio e preservar as assinaturas. |
| Conteúdo mudou | Iniciar nova coleta para a nova versão e manter o histórico anterior. |
| Signatário obrigatório recusou | Encerrar como **Recusado**, invalidar convites pendentes e mostrar quem recusou e quem já assinou. Para retomar, criar outro envelope a partir do anterior e manter o recusado no histórico. |

## Instalação e infraestrutura planejadas

O [épico #411](https://github.com/matheusbragaalmeida/aFIRMA/issues/411) organiza o trabalho abaixo. As fases indicam o escopo pretendido. A disponibilidade atual está em [Instalação inicial](#instalação-inicial).

| Fase | Resultado esperado |
| --- | --- |
| P0 · #412 a #415 | Guia com seis passos. Escolher destinos e vincular contas em Serviços. Personalizar senhas de criação em Senha. Permitir Docker, serviço local existente, ou servidor remoto. Informar o que falta, testar antes de salvar e retomar sem duplicar contas. Aplicar controle de acesso desde a primeira entrega. |
| P1 · #416 a #418 | Antes do guia, apresentar diagnóstico, recomendação e planos mínimo, completo e personalizado. Reconhecer instalações anteriores e oferecer recuperação. |
| P2 · #419 e #420 | Um mecanismo para instalador gráfico, navegador, terminal e agentes de IA. Assistir iniciantes no Windows, Linux e macOS e permitir instalação sem tela em servidor. |
| P3 · #421 e #422 | Aba Serviços do Trator com assistente individual, filtros, seletor de colunas e operações por registro. Consultar dependências, versões, disponibilidade, CPU, memória, armazenamento, logs e histórico. Testar acessos, atualizar, instalar, remover, iniciar, parar, reiniciar, trocar destino, fazer backup e restaurar. |
| P4 · #423 e #424 | Cadastrar servidores, conectar por APIs ou vincular agentes, distribuir e transferir serviços. Uma única instalação continua atendendo uma pessoa ou empresa. |
| P5 · #425 e #426 | No mesmo Trator, oferecer as abas API e Segurança. Manter operações administrativas fora da API pública. |

**Escolha dos serviços.** O plano mínimo exige a aplicação e acesso a PostgreSQL, Redis e MinIO. Os três recursos podem ser locais ou externos em todos os planos. O completo oferece também DocuSeal, Chatwoot, Mathesar, Maily, n8n, SMS Gateway, ponte WhatsApp, modelador BPMN e Mailpit. O personalizado inicia apenas o necessário para as escolhas feitas. Mostrar as dependências compartilhadas antes de confirmar. Um servidor já instalado exige confirmação antes da reutilização.

**Novos serviços.** Todo serviço que exige cadastro antes do primeiro acesso deve entrar no guia na mesma entrega. A tabela de Serviços e a etapa Senha devem refletir a escolha, o estado da conta e o método de acesso. Exibir a senha padrão somente quando houver uma conta Docker pendente que a aceite.

**Credenciais.** Oferecer senha padrão para contas locais novas compatíveis e permitir substituição por serviço. Confirmar contas existentes sem sobrescrever a senha. Servidores externos e locais autorizados usam credenciais próprias. Para serviços com conta, mostrar Aguardando vínculo até confirmar o acesso no destino escolhido. Trocar de destino exige nova confirmação. Em Personalizar por serviço, deixar um campo vazio usa a senha padrão. Preencher todas as senhas individuais torna a padrão opcional. O administrador entra na FIRMA por passkey. A verificação humana das issues #409 e #410 continua fora desta entrega.

**Autorização da instalação (#415).** Antes da primeira passkey, abrir o guia no próprio computador concede 30 minutos de acesso à instalação. Reabrir o guia renova o prazo inicial. Depois da primeira passkey, somente a sessão do administrador da instalação permite acessar o guia. Credenciais de integrações não autorizam a instalação. Recusar operações desconhecidas e repetidas. Limitar por instalação a dez tentativas de vínculo ou configuração e três operações críticas por minuto. Manter o monitoramento separado. Registrar horário, operação, perfil e resultado sem dados pessoais nem segredos.

**Boas-vindas e recuperação.** Indicar Pronto, Atenção, Bloqueado ou Opcional conforme o plano. Apresentar estimativas de espaço e consumo, portas alternativas e correções propostas. Permitir exportar relatório sem segredos. Oferecer retomada, reparo, importação, atualização ou nova instalação. Preservar dados e solicitar autorização explícita antes de operações destrutivas.

## Instalação inicial

O guia segue **Pessoal → Senha → Serviços → SMS → WhatsApp → Passkey**. No segundo passo, o administrador define usuário, senha padrão e exceções por serviço. O terceiro passo mostra os dez serviços obrigatórios com Docker como origem inicial. É possível escolher um servidor local autorizado ou externo confirmado. **Configurar serviços** inicia as verificações e a criação das contas nesse passo. Cada falha identifica o serviço e o motivo. O guia mantém as contas confirmadas e só avança quando todos os servidores estiverem disponíveis. Pular o vínculo de um celular não dispensa o servidor. Ao confirmar ou pular WhatsApp, o guia avança para Passkey sem repetir o cadastro.

Pelo botão **Entrar**, o guia sempre abre com a revisão dos dados do primeiro administrador, inclusive ao retomar. O operador informa um único usuário, define a senha comum dos serviços e cadastra a primeira passkey no Bitwarden. Ao concluir os serviços obrigatórios, a FIRMA abre a sessão administrativa e encaminha ao Trator GLOBAL. Uma falha identifica o serviço e preserva o progresso dos demais. Depois de confirmar as opções de comunicação e automação, **Retomar** leva às pendências. Se faltar apenas a verificação do editor Maily, retomar sem pedir senha.

| Serviço | Comportamento esperado |
| --- | --- |
| DocuSeal, Chatwoot e Mathesar | Criar ou confirmar as contas. Mathesar usa o usuário informado. DocuSeal e Chatwoot usam e-mail onde exigido. O Maily local oferece o editor de demonstração. |
| SMS e vínculo opcional do Android | Mostrar endereço HTTPS e token do gateway privado. Receber usuário e senha gerados no Android. **Testar conexão** verifica credenciais e reconhecimento do aparelho sem enviar SMS nem gravar dados. Cifrar a senha ao salvar. |
| Automação | Escolher a origem do n8n em Serviços. Usar Configurar → Origem mesmo quando o n8n estiver pronto. Para autenticar o proprietário da instância Docker, usar Vincular conta. Trocar o destino preserva a instância anterior. Em Docker, criar o proprietário com nome, sobrenome, e-mail e senha padrão ao confirmar as contas. Se já houver proprietário, validar o acesso sem trocar a senha. Permitir corrigir falhas ou adiar a integração. |
| WhatsApp e pareamento opcional | Parear por QR code e confirmar a conexão. É possível pular WhatsApp e SMS independentemente. |
| Mathesar | Conectar automaticamente o Mathesar Docker à base PostgreSQL da instalação. Marcar como pronto após confirmar login e abrir a GLOBAL pela conexão **FIRMA**. Exibir um único atalho para a base após confirmar o acesso. |

**Chatwoot.** Em instância vazia, habilitar o formulário nativo de cadastro e conferir os requisitos da senha antes do envio. Se o formulário estiver indisponível e o login falhar, informar ambas as condições sem concluir que existe uma conta. Para conta existente, verificar credenciais próprias e administração de organização ativa. Se houver várias, permitir escolher. Guardar identificadores da organização e do usuário. Usar a senha apenas na verificação.

Com WhatsApp conectado, criar ou reutilizar a caixa **WhatsApp da FIRMA**, adicionar o administrador e associar a sessão antes de marcar o Chatwoot como pronto. A caixa recebe mensagens de texto e envia as respostas. Sem WhatsApp, a instalação pode prosseguir sem a caixa.

**Recuperar acesso.** A coluna Estado de Serviços apresenta o motivo da falha na própria linha. Vincular conta confirma uma conta existente de DocuSeal, Chatwoot, Mathesar ou n8n sem criar uma conta ou redefinir a senha. A última pendência resolvida devolve o operador a Senha. Contas já confirmadas ficam fora da senha padrão. Se nenhuma precisar dela, basta avançar.

**Recuperar o Mathesar.** Durante a instalação, a conta administrativa autorizada no computador pode redefinir a senha de um Mathesar Docker bloqueado. A senha é digitada duas vezes e o guia tenta vincular a conta. O atalho Abrir PostgreSQL no Mathesar leva à base configurada da instalação com as permissões da conexão FIRMA. A limpeza do Mathesar apaga seus metadados, contas e conexões, preservando os dados do PostgreSQL da FIRMA.

**Excluir dados locais** exige selecionar o serviço e digitar a frase exclusiva exibida no diálogo. A ação é restrita aos serviços Docker da instalação em andamento. O diálogo indica o progresso e aguarda confirmação do resultado. O guia permanece em Serviços e mantém o aviso de exclusão na linha até a próxima configuração. O controle local atende DocuSeal, Mathesar, n8n, Mailpit, gateway SMS e ponte WhatsApp ativos. Maily e BPMN são editores sem armazenamento próprio neste Compose. Serviços adiados ou externos ficam fora da limpeza.

A limpeza na linha do Chatwoot exige digitar **APAGAR CHATWOOT**. Apaga contas, conversas, anexos, configurações e sessões dessa instância. Mesmo após recarregar, o guia mostra que aguarda cadastro. Preserva o cadastro da FIRMA e os demais serviços.

**Excluir todos os dados da instalação local** fica no rodapé da tabela e só se aplica ao ambiente local dedicado. Exige digitar **APAGAR INSTALAÇÃO** e volta a Pessoal. A limpeza apaga os volumes do projeto Docker e recria os serviços. Cadastros, contas, passkeys, mensagens, anexos e sessões são perdidos. Os aplicativos no celular permanecem instalados e exigem novo vínculo. [Configuração técnica](TECHSPECS.md#operação-local).

**Acompanhar a instalação** · Em Senha, o guia informa quais contas estão previstas. A tabela de Serviços fica no terceiro passo. Para editar as senhas, volte ao segundo. A confirmação inicia a fila. Acompanhe o serviço em execução, o tempo e a última atualização. A janela **Logs da instalação** abre com a operação. Mova, redimensione ou minimize sem interromper a consulta. Fechar preserva o histórico. Use **Ver logs** para reabrir. Falhas e ações pendentes aparecem no resumo. Uma perda de conexão deixa o resultado em aberto. **Verificar novamente** consulta o estado sem repetir a exclusão. Após a limpeza, o guia verifica se o servidor voltou. Se o n8n ainda precisar de proprietário, use **Voltar para Senha**. A confirmação da conta ocorre durante a configuração.

### Reinício do esquema

Instalações novas recebem a estrutura atual. Bases legadas não são convertidas automaticamente. Os módulos dependentes do esquema antigo permanecem indisponíveis até sua adaptação. Consulte a [compatibilidade do banco](DATABASE.md#inicialização-sem-migrações).

## Acesso pelo navegador com passkey

Após a primeira passkey administrativa, **Entrar** abre o login ou leva quem já tem sessão ao Trator. O piloto e a homologação exigem Bitwarden. O servidor verifica a credencial e a identidade do usuário. A sessão expira após 24 horas, mesmo com atividade. Sair encerra a sessão e preserva a credencial até revogação.

A entrada administrativa aceita somente passkey. Integrações usam credenciais próprias. Convites públicos e verificação de documentos seguem as regras de assinatura. A tela de entrada permite iniciar o cadastro por convite de uso único, enviado ao e-mail de uma conta ativa e válido por 15 minutos. O link retorna à entrada para cadastrar a credencial. A recuperação é [assistida](PASSKEYS.md#recuperação).

Para liberar o [acesso por passkey](https://github.com/matheusbragaalmeida/aFIRMA/issues/259), verificar cadastro e login com Bitwarden, expiração, saída, revogação, regressão das integrações e assinatura com convite público em ambiente de teste.

## Relacionamento com o cliente

A ponte Baileys usa a sessão pareada por QR code para enviar convites de assinatura pelo WhatsApp.

## Catálogo de dados

No ambiente local, a conexão **FIRMA** da conta administrativa do Mathesar lê apenas campos cadastrais da GLOBAL e permite editar nome, sobrenome e e-mail diretamente no banco. Excluir desse acesso passkeys, sessões, configurações dos serviços e estrutura do banco.

## Tabela GLOBAL

A GLOBAL guarda identidade e instalação. A senha comum de cadastro fica fora da tabela. Credenciais técnicas retidas ficam cifradas. O certificado da empresa é opcional. No Trator GLOBAL, o operador pode cadastrá-lo e autorizar o uso de certificado vencido. Cifrar arquivo e senha em colunas próprias.

O AssineAi guarda assinaturas em tabelas próprias, com nomenclatura do módulo legado. Cada nova tabela depende de aprovação individual em [DATABASE.md](DATABASE.md). Um cliente pode ter vários atendimentos vinculados a documentos. A GLOBAL deverá comportar registros de pacientes e faixas musicais. Os campos comuns e os específicos de cada tipo seguem em aberto.

## Produção musical independente

Após a assinatura digital, o primeiro objetivo nessa frente é preparar e acompanhar o lançamento de uma faixa. A visão inclui distribuição, assinatura vinculada à música, direitos, royalties e NFTs. Ainda é preciso definir o significado da assinatura musical, os documentos necessários e o canal de distribuição. Veja as [tecnologias em avaliação](TECHSPECS.md#tecnologias-em-avaliação).

## Aba Engenharia do Trator

O Trator é único. Ao conferir uma regra de negócio, o administrador da instalação pode consultar a cobertura e o impacto técnico sem editar o inventário. Com ativação explícita e sessão administrativa, a aba Engenharia aparece depois de AssineAi na mesma navegação de GLOBAL, Regra de Negócio e AssineAi. A rota direta exige a mesma autorização.

A grade mantém o catálogo de manutenção em modo de leitura e permite filtrar Categoria (Testes, Banco, Ambiente e Migrações), origem, finalidade e estado. Visualizar expande na linha o arquivo relativo, ambiente, evidência, impacto, recuperação e vínculo da issue. Diferencie ausência de cobertura, cadastro, execução observada e informação desatualizada. Não confunda filtro vazio com fonte indisponível. Não exponha dados privados ou execução de comandos. Veja a [decisão](decisoes/0002-trator-engenharia.md).

### P0 da aba Engenharia (#369, épico #368)

Na mesma grade, preservar Visualizar para as evidências do catálogo. O primeiro incremento lista testes e migrações existentes e permite excluir um arquivo por vez. A fonte deve distinguir ausência de arquivos de falha de leitura. Inicializadores, configurações e evidências de manutenção não são testes nem migrações. Manter a autorização administrativa e a ativação explícita da aba.

Antes da exclusão, mostrar o caminho e as dependências, propor correções quando necessárias e exigir justificativa, validação isolada e confirmação. Bloquear migrações aplicadas ou de estado desconhecido, falhas de validação e alterações concorrentes. Preservar o trabalho local e limitar a aplicação à branch da issue, sem commit ou envio ao GitHub.

A edição e a restauração ficam para #370. A execução manual e o acompanhamento ficam para #371. Não incluir edição simultânea dedicada.

### Agentes do Trator (#385)

Na instalação, o administrador cadastra por formulário, filtra e escolhe colunas. Pode guardar só o nome em rascunho. Ativar exige instruções, provedor, modelo, temperatura, algum canal e n8n configurado e acessível. Pode editar e pausar mesmo se a integração cair. O estado habilita apenas o cadastro. Atendimento e envio de conversas ficam para outra entrega. Preservar bots existentes.
