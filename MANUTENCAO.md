# Manutenção da FIRMA

## Estado desta revisão

| Área | Situação | Referência |
| --- | --- | --- |
| Testes automatizados | Nenhum ativo. Suítes Java, navegador, scripts e skill removidas em 17/12/2026 a pedido do mantenedor. | [Critérios de liberação pendentes](PRD.md#critérios-para-liberar-uma-opção) |
| Migrações da aplicação | Nenhuma ativa. Sem Flyway ou conversão automática de bases antigas. | [Compatibilidade](DATABASE.md#inicialização-sem-migrações) |
| Instalação inicial | [GLOBAL](src/main/resources/db/estrutura-global.sql), [AssineAi](src/main/resources/db/estrutura-assineai.sql) e [Rdn](src/main/resources/db/estrutura-rdn.sql) definem a estrutura de instalações novas. | [Configuração](src/main/resources/application.yaml) |
| Verificações de engenharia | Compilação, sintaxe, build, configuração, segurança e conferência de registros de telas e tabelas. Não comprovam fluxos do produto. | [CI](.github/workflows/ci-cd.yml) |

O ambiente de uso e QA em [localhost:8081](http://localhost:8081) conserva os dados e volumes. A conferência de saúde dos serviços, a verificação de evidências e o botão de testar conexão são funções operacionais.

## Cobertura retirada na integração

A retirada das suítes em [#341](https://github.com/matheusbragaalmeida/aFIRMA/issues/341) inclui três arquivos que chegaram depois da limpeza inicial. Estes comportamentos ficam sem regressão automatizada.

| Arquivo retirado | Cobertura perdida |
| --- | --- |
| `src/test/java/com/afirma/assina/RdnBancoTest.java` | Vínculo à versão publicada da regra e preservação do histórico de assinaturas. |
| `src/test/js/chatwoot-instalacao.test.cjs` | Restauração da caixa do Chatwoot e encaminhamento único de respostas. |
| `.agents/skills/iniciar-tarefas/tests/test-telas.py` | Conferência das regras de aprovação de telas no índice e na CI. O verificador continua ativo. |

## Aviso prévio

Antes de criar arquivos, informe no chat o caminho exato de cada um, por que é necessário e o efeito esperado. Inclua os gerados indiretamente. Antes de criar ou executar testes, informe cenário, comando e ambiente. Para migrações, tabelas e colunas, indique arquivo, nomes físicos, tipos, restrições, impacto nos dados e recuperação. Siga os aceites de [AGENTS.md](AGENTS.md).

## Registro de testes e mudanças de banco

O hook e o CI conferem o caminho dos arquivos novos em pastas de testes e migrações e por nomes convencionais, como `*Test.java`, `*.test.cjs` e `V1__*.sql`. Escreva o caminho completo relativo à raiz entre crases. A revisão humana confere o aviso prévio, o conteúdo, colunas e casos adicionados dentro de arquivos existentes.

Inclua uma linha por teste ou mudança no mesmo trabalho. Para arquivos com vários casos, use o nome do método ou cenário junto ao caminho. Atualize a linha ao mover ou retirar o item. Vincule a decisão de banco ao [DATABASE.md](DATABASE.md). Não inclua segredos.

| Data e origem | Tipo e arquivo | Finalidade | Execução e ambiente | Resultado esperado, impacto e reversão | Estado |
| --- | --- | --- | --- | --- | --- |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/projeto.py` | Vínculo do Project | Leitura real e simulação local | Consultar issue e PR pela URL. Ignorar outro dono. Recusar vínculo duplo, arquivado ou resposta parcial. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/triagem.py` | Responsável | Simulação local | Sem responsável permite iniciar. Outra pessoa impede assumir. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/triagem.py` | PR e branch | Leitura real e simulação local | Separar menção de vínculo e contar branch local e remota uma vez. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/triagem.py` | QA após merge | Simulação local | Priorizar correção de QA na issue fechada com PR integrado. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/pr-create.py` | Prévia | Simulação local | Exibir quatro campos sem gravar. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/pr-create.py` | Edição | Simulação local | Bloquear PR fechado ou SHA diferente e detectar divergência do texto relido. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/metadados.py` | Publicação | Simulação local | Recusar branch e corpo que identificam outra issue. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/ship-main.sh` | Merge | Bash com gh simulado local | Recusar erro de consulta, verificação ausente na resposta ou SHA divergente na exceção. Sem gravação a reverter. | Conferido |
| 17/12/2026 · #329 | `.agents/skills/iniciar-tarefas/scripts/lote.py` | Cobertura | Simulação com entrada corrigida local | Distinguir contador ausente de zero em dicionário por issue. Sem gravação a reverter. | Conferido |
| 17/12/2026 · pedido do mantenedor | Esquema · `src/main/resources/db/estrutura-global.sql` | Reunir na definição inicial os campos existentes de SMS e certificado | Inicialização SQL | Sem conversão de credenciais. Se o esquema for incompatível, preservar a base e voltar à versão compatível. | Consolidado |
| 17/12/2026 · pedido do mantenedor | Esquema · `src/main/resources/db/estrutura-assineai.sql` | Retirar a renomeação de tabela e colunas legadas | Inicialização SQL | O nome legado bloqueia a inicialização antes de criar uma tabela paralela. Preservar a base e voltar à versão compatível. | Consolidado |
| 17/12/2026 · #338 | Formulário de `src/main/resources/static/guia-de-estilo.html` | Conferir reuso, foco e ícone criado por JavaScript | Chrome via DevTools em 8081, guia estático, 390 e 1280 px | Abrir com Enter, escolher Rubrica, revelar a senha e mostrar o recado. Restaurar repõe Assinatura e oculta a senha. Sem persistência. | Conferido nas duas larguras com o menu aberto antes da seleção. Alternativa sem `base-select` pendente. |
