# Dívida técnica da FIRMA

Consulte a issue pelo número no [Project 6](https://github.com/users/matheusbragaalmeida/projects/6). Na raiz do clone, use `gh issue view 296 --json title,state,assignees,projectItems,body` e repita com o número desejado. O responsável é quem consta em `assignees`. Sem nome, a atribuição está pendente. O quadro guarda o andamento.

## Como classificar

- Dívida técnica é um custo ou risco mantido por uma escolha anterior. Exemplos incluem uma exceção de arquitetura ou uma regressão sem cobertura. Um comportamento que já viola o PRD é defeito. Nova capacidade é evolução. Se falta definir o resultado desejado, registre a decisão de produto em aberto.
- Procure primeiro pelo módulo e pelo sintoma entre issues abertas e encerradas. Reutilize a issue do mesmo problema. Uma referência histórica serve de evidência e não atribui trabalho novo a seu antigo responsável.
- Na issue, registre módulo, impacto, prova com revisão, prioridade e motivo, responsável ou atribuição pendente, próxima ação e critério de saída. As prioridades sugeridas abaixo ordenam bloqueios de entrega ou risco aos dados, depois regressões recorrentes e por fim custos locais.
- Ao tocar o módulo, confira novamente a prova e o responsável. Na correção, vincule PR e regressão no [painel](MANUTENCAO.md#registro-de-testes-e-mudanças-de-banco). Para risco residual, registre a justificativa, o aceite do mantenedor e quando rever. Preserve os [critérios obrigatórios do produto](PRD.md#critérios-para-liberar-uma-opção).
- Com a resolução demonstrada na issue, retire sua entrada deste índice. Preserve a evidência na issue e no Git. Uma issue antiga encerrada não resolve por si só uma lacuna nova.

## Índice por módulo

Leitura de `6e7b43a`. As duas primeiras entradas têm issue própria. As demais indicam a origem e precisam de atribuição para o trabalho restante.

| Módulo e vínculo | Evidência e impacto | Próxima ação e prova de saída |
| --- | --- | --- |
| Trator · [#296](https://github.com/matheusbragaalmeida/aFIRMA/issues/296) | **Alta**. A [retirada das suítes](MANUTENCAO.md#cobertura-retirada-na-integração) eliminou o verificador e os casos BPMN citados. Alterações na grade podem perder ordem e filtros sem alerta. | Rever com o mantenedor o recorte de navegador com passkey. Demonstrar recarga na [grade atual](PRD.md#consulta-no-trator) e CI que detecte a regressão e passe com a correção. |
| Instalação · [#326](https://github.com/matheusbragaalmeida/aFIRMA/issues/326) | **Alta antes de atualizar bases antigas**. O [inicializador](DATABASE.md#inicialização-sem-migrações) bloqueia incompatibilidades específicas. As conversões descritas na issue já saíram. Os 13 bloqueios da #342 não cobrem todas as origens. | Confrontar os 73 scripts históricos e os ajustes antigos de GLOBAL, SMS e AssineAI com os aceites. Para cada caso, vincular a decisão do mantenedor e comprovar preservação e recuperação ou documentar o limite de suporte aceito. Sem conversão automática. |
| Imagem · [execução da main](https://github.com/matheusbragaalmeida/aFIRMA/actions/runs/50121913692/job/154556410756) | **Bloqueia publicação**. O Trivy apontou seis ocorrências altas no Ubuntu e seis em `usr/bin/pebble`. A [#255](https://github.com/matheusbragaalmeida/aFIRMA/issues/255) tratou de cache e testes. | Priorizar a imagem afetada, identificar a origem das dependências e comprovar a correção pela mesma etapa de varredura em nova imagem, preservando os limites da [CI](.github/workflows/ci-cd.yml). |
| Backend · [#331](https://github.com/matheusbragaalmeida/aFIRMA/issues/331) | **Média**. Os pares em [`EXCECOES`](scripts/verificar-fronteiras.py) permitem ampliar SQL em controladores sem alerta. O [mapa](ARCHITECTURE.md#fronteiras-em-transição) explica cada grupo. | Ao alterar o caso de uso, extrair a consulta e retirar o par. Para a preparação, acompanhar a [#345](https://github.com/matheusbragaalmeida/aFIRMA/issues/345). Conferir o contrato da rota e o verificador sobre as classes recompiladas. |
| Skill · [#332](https://github.com/matheusbragaalmeida/aFIRMA/issues/332) | **Média**. O [guia](.agents/skills/iniciar-tarefas/references/github-project.md) recomenda `Refs`, mas [pr-create.py](.agents/skills/iniciar-tarefas/scripts/pr-create.py) exige a linha. As duas [prévias B](.agents/skills/iniciar-tarefas/references/avaliacao-sol.md) sugeriram fechamento automático em simulação sem o guia. | Alinhar a orientação à validação e repetir o caso com as referências disponíveis. Conferir a prévia completa com `Refs` e sem fechamento indevido antes de qualquer publicação. |

## Limites da evidência

**Testes condicionais.** Nenhuma suíte ativa identificada no [POM](pom.xml), na CI ou na árvore de testes desta revisão. A CI compila e usa `-DskipTests` no empacotamento da imagem. Os verificadores de telas e tabelas rodam em PR. Essas condições não demonstram que uma regressão passou. Ao restaurar testes, registre cada caso pulado, condição e ambiente necessário no painel.

**AssineAi · hipótese prioritária antes de liberar a assinatura.** O [mapa da coleta](ARCHITECTURE.md#do-convite-ao-histórico-e-ao-pdf) mostra que o convite e o histórico consultam chaves distintas. Falta demonstrar se a entrega preserva o selo da [#316](https://github.com/matheusbragaalmeida/aFIRMA/issues/316). Atribuição pendente. Comparar os PDFs e o selo em homologação após o último aceite. Se houver divergência, tratar como defeito com a reprodução.
