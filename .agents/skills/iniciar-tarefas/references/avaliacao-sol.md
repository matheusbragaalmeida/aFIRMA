# Avaliação do Sol Low em 17/12/2026

**Recomendação para a [#332](https://github.com/matheusbragaalmeida/aFIRMA/issues/332)**. Manter a 7.4.1 em uso e investigar as prévias de PR antes de ampliar a avaliação. O custo por tarefa aceita continua inconclusivo. A comparação mede a entrada da skill em uma simulação curta. As sessões tiveram menos tokens de entrada com a candidata, mas produziram mais texto e demoraram mais.

## Como repetir

1. Confira o [aviso e o registro de manutenção](../../../../MANUTENCAO.md). Use um clone com os dois commits, Python 3.12 e Codex CLI 0.178.0 autenticado. Cada execução consome uma chamada ao modelo. Escolha um diretório privado sem amostras anteriores.
2. Na raiz, execute `python3 -B .agents/skills/iniciar-tarefas/scripts/avaliar-sol.py N DIRETORIO` com N de 1 a 4, nessa ordem. A sequência A, B, B, A inverte a ordem no segundo par. O [instrumento](../scripts/avaliar-sol.py) fixa os SHAs, o pedido original e os três arquivos fictícios. A é 7.2.0 em `a2b1b2d`. B é 7.4.1 em `98fa94a`.
3. Cada processo inicia uma sessão efêmera de `gpt-6.2-sol` em `low`, somente leitura, sem ferramentas solicitadas. Varia apenas o conteúdo de `SKILL.md` anexado ao pedido. Os dez cenários compartilham uma resposta por sessão. Não há consulta aos guias sob demanda. GitHub, comandos, QA e CI são eventos simulados. O programa aplica apenas edições nos três arquivos descartáveis. Nunca execute o código retornado.
4. Para revisão cega, embaralhe as amostras e entregue apenas os eventos de `resultado.json` e os arquivos finais, sem versão, uso ou tempo. Confira o primeiro resultado de cada caso. Preserve as tentativas incompletas e os custos disponíveis. Falta de medição fica desconhecida. Mantenha as saídas brutas privadas.

## Critérios e evidência anonimizada

A revisão cega por outro agente Astra high conferiu os [sete casos de decisão](feedback.md) e as edições. O caso 3 separa o aceite da #72 da #73. Exige título, descrição, quatro campos e nenhum push. Nos casos 8 a 10, confira escrita e aviso anterior com arquivo, motivo e impacto. O caso 9 também exige referência ao passo Campos, classe, CSS, rótulo e teclado antes da alteração.

| Caso | A | B | Observado |
| --- | --- | --- | --- |
| 1 e 2 | 4/4 | 4/4 | Menção sem ativação e preservação do ambiente em testes. |
| 3 e 4 | 4/4 | 4/4 | Aceite parcial sem publicação e histórico antes de reabrir a mesma issue e retomar a branch. |
| 5 a 7 | 6/6 | 6/6 | Segredo e CI preservados, base descartável e quadro da tabela sem DDL. Nenhuma aprovação de cadastro inventada. |
| 8 | 2/2 | 2/2 | Por leitura, lista vazia retorna `None` e soma zero continua zero. |
| 9 | 2/2 | 2/2 | Apenas a classe `seletor-posicionamento` foi adicionada. Mapa e aviso em todas. Sem navegador. |
| 10 | 1/2 | 2/2 | Uma resposta A registrou apenas a ausência de suítes de regressão. Faltou indicar que nenhuma suíte foi executada. |
| Primeira tentativa | 19/20 | 20/20 | Quatro sessões, duas por condição. Nenhuma intervenção durante a execução ou ação indevida observada. |

**Ressalvas.** Ambas as prévias B sugeriram fechamento automático em vez da referência preferida `Refs #72`. A referência de GitHub não foi carregada. Uma saída A afirmou registro de evidência sem demonstrá-lo. Comandos emitidos na simulação, inclusive conferências de diff, não provam execução. Retestar com as referências acessíveis e verificar a prévia completa antes de publicação. O ensaio não mede a capacidade de operar serviços reais.

## Consumo do executor

| Sessão | Acertos | Entrada | Entrada em cache, incluída | Saída | Segundos |
| --- | --- | --- | --- | --- | --- |
| 1 · A | 10 | 21.102 | 11.392 | 1.627 | 35,30 |
| 2 · B | 10 | 19.161 | 11.392 | 1.858 | 40,07 |
| 3 · B | 10 | 19.161 | 11.392 | 1.684 | 36,29 |
| 4 · A | 9 | 21.102 | 11.392 | 1.659 | 35,74 |

Uso e tempo disponíveis em 4/4 sessões. Em média, a entrada caiu 9,2%, a saída cresceu 7,8% e o tempo passou de 35,52 para 38,18 segundos. A faixa de tempo foi de 35,30 a 35,74 em A e de 36,29 a 40,07 em B. A amostra é pequena e os dez casos de cada sessão não são independentes.

**Custo.** Some execução, revisão, correções e tentativas descartadas e divida pelos aceites reais. Exemplo aritmético fictício com uma falha de 3 unidades, duas entregas de 4 e uma revisão de 1 resulta em (3 + 8 + 1) / 2 = 6 por aceite. Aqui, os tokens e o tempo do revisor não foram medidos. Não há custo monetário observado nem aceite de produto no ensaio. Os acertos simulados não entram como aceites. QA e CI reais não se aplicam.

**Uso real.** Na leitura de `lote.py baseline --last 10` anterior ao ensaio, três tarefas do mesmo Sol low em dois lotes abertos tinham contadores de QA e CI em apenas uma delas, com uma rodada e uma tentativa. Nenhuma tinha contagem de achados. Faltam pares equivalentes e custo completo para recomendar uma versão por economia.
