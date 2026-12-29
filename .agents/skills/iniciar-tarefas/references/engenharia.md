# Mapa de engenharia

Vale também para trabalho local. Só a seção de lote depende do comando de ativação da skill. Leia a [filosofia](../../../../FILOSOFIA.md) antes de trabalhar. Consulte [TECHSPECS.md](../../../../TECHSPECS.md) para ambiente, tecnologias e integrações.

## Do pedido à evidência

1. Identifique o comportamento atual, o resultado esperado e o que preservar. Para defeitos, localize o caminho que explica a falha. Siga o [painel de manutenção](../../../../MANUTENCAO.md) antes de criar arquivos, alterar o esquema ou executar testes.
2. Consulte o [PRD](../../../../PRD.md). Busque a rota, símbolo ou mensagem com `rg -n -F 'trecho' src/main -g '!**/vendor/**'`. Siga a chamada até o efeito. Confira o proxy em `docker/` se a rota não aparecer no Java.
3. Confira `git diff --check`, arquivos novos e o diff dos caminhos tocados. Consulte a [CI](../../../../.github/workflows/ci-cd.yml). Para Java, `./mvnw -B -ntp compile` comprova compilação. Declare o que ficou sem cobertura.

| Área | Onde começar |
| --- | --- |
| Instalação | `ControleInstalacao`, `ServicoInstalacao`, `ContasServicosInstalacao` |
| Login | [PASSKEYS](../../../../PASSKEYS.md), `ControleLoginPasskey`, `FiltroSessaoPasskey` |
| Assinatura | `ControlePreparacaoAssineAi`, `ServicoColetaAssineAi`, `HistoricoAssineAi` |
| Interface | [Atomic Design](../../../../ATOMIC_DESIGN.md), [catálogo](../../../../DESIGN.md#catálogo-de-componentes), [TRATOR](../../../../TRATOR.md) |
| Esquema | [DATABASE](../../../../DATABASE.md), `src/main/resources/db` |

## Backend

Use o [mapa da arquitetura](../../../../ARCHITECTURE.md) para seguir o login ou a coleta até o efeito observável. Atualize-o ao mudar uma fronteira.

Evolua por funcionalidade no monólito Spring. Mantenha instalação, acesso e assinatura com responsabilidades identificáveis. Use SOLID para orientar decisões locais.

- O controlador traduz HTTP, valida a entrada e chama o caso de uso. O serviço coordena regras e transação. Concentre SQL em repositórios e integrações em adaptadores.
- Exemplo de evolução no AssineAi · siga o [GET de recursos](../../../../ARCHITECTURE.md#fronteiras-em-transição). Altere a consulta em `RepositorioPreparacaoAssineAi` e a regra dos canais em `ServicoPreparacaoAssineAi.recursos`. A criação de convites ainda contém SQL no serviço.
- Prefira contratos pequenos nas fronteiras que variam, como armazenamento ou entrega. Implementações devem respeitar os mesmos resultados e falhas. Evite uma interface por classe, camadas vazias e reorganizações fora do pedido.

## Decisões e revisão

- Resolva fatos no código. Para uma escolha técnica reversível, registre suposição, motivo e risco. Quando faltar decisão de produto, aplique [grill-me](../../grill-me/SKILL.md) à parte afetada. Explique efeitos, recomende uma alternativa e resolva uma questão por vez. Registre o acordo antes da implementação. Silêncio não é aceite.
- Em telas, compare antes e depois no navegador, incluindo cabeçalho, espaçamento, navegação e estados. Reaproveite a tela anterior ou o guia HTML. Preserve textos fora do pedido. Texto novo deve identificar um controle, orientar uma ação, explicar um erro ou atender a pedido explícito.
- Na rotina, o executor entrega a menor mudança verificável. Para revisão de arquitetura, acesso, persistência, integração externa ou falha sem causa demonstrada, passe ao revisor o critério, caminho e símbolo, evidência, hipótese em aberto e risco. Não copie a conversa inteira. Não presuma troca de modelo nem delegação.
- Se um teste falhar, registre evidência e hipótese antes de qualquer repetição. Uma segunda execução verde não explica a falha.

## Lote da skill ativa

Use `python3 "$S/lote.py" task <arquivo> <n>` com `--claim`, `--base-sha`, `--worktree` e `--status`. Atualize `--gate`, `--browser-proof`, `--review-rounds`, `--review-caught`, `--qa-rounds`, `--ci-attempts`, `--ci`, `--worker-respawns`, `--pr` e `--note` conforme ocorrerem. Contadores são totais, não incrementos. Registre interrupção com `python3 "$S/lote.py" relay <arquivo> --why <motivo>` e referência usada com `python3 "$S/lote.py" cite <arquivo> <nome>`.

Para retomar, confira `python3 "$S/lote.py" show <arquivo>`, SHA e estado atual. Use `--retomar-sessao` apenas após conferir a origem. Registre o próximo passo em `--note`. Cada `--note` mantém o histórico com horário e sessão. Registre a origem do aceite, a etapa e o SHA, sem dados pessoais ou segredos. Só um lote aberto por issue. Se a issue reabrir após o fechamento do lote, crie outro e referencie o anterior. Dados faltantes ficam desconhecidos. Nunca copie modelo ou esforço do exemplo de commit.
