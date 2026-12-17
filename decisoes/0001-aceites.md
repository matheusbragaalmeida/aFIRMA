# ADR 0001 · Conferir os registros de aceite de telas e tabelas

- **Data de integração** · 2026-12-15
- **Estado** · Aceita
- **Módulos** · Interface e banco de dados

**Problema** · Um lembrete por tarefa pode ser esquecido. Como identificar uma tela ou tabela nova sem o registro exigido antes de integrar a mudança?

**Restrições** · O mantenedor decide antes da implementação. A revisão precisa localizar o acordo para o alvo exato.

**Alternativas** · A conferência apenas manual depende da memória do revisor. Um hook isolado deixa de cobrir commits feitos sem ele.

**Decisão** · Usar os mesmos verificadores no [pré-commit](../.agents/skills/iniciar-tarefas/scripts/hooks/pre-commit) e na [CI do PR](../.github/workflows/ci-cd.yml). Assim o autor recebe o aviso localmente e a revisão confere a mudança completa contra a base.

**Consequências** · Os verificadores bloqueiam alvos detectados sem registro correspondente. A revisão humana ainda confere o aceite prévio, os redesenhos no mesmo caminho e a fidelidade visual. Este ADR não autoriza criar telas ou tabelas.

**Evidência do acordo** · A [#309](https://github.com/matheusbragaalmeida/aFIRMA/issues/309) registra o pedido e os critérios. A [integração em d1dd3c0](https://github.com/matheusbragaalmeida/aFIRMA/commit/d1dd3c04697f7405f9127403cef9ce63873ba7e9) ligou os dois verificadores ao hook e à CI.

**Referências** · [Telas](../.agents/skills/iniciar-tarefas/scripts/telas-guard.py) conferem os alvos do [DESIGN](../DESIGN.md#aprovação-de-telas). [Tabelas](../.agents/skills/iniciar-tarefas/scripts/tabelas-guard.py) conferem nome físico e SHA-256 do DDL no [DATABASE](../DATABASE.md#autorização-para-novas-tabelas).

**Condição de revisão** · Reavaliar se uma nova forma de declarar rotas ou tabelas escapar da detecção ou se o local de registro dos aceites mudar.
