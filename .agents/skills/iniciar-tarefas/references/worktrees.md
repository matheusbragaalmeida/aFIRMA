# Worktrees e ambiente local

Parta do [clone confirmado](execucao.md). Use um caminho absoluto ao lado do clone, por exemplo `$(dirname "$clone")/worktrees/<numero>-<assunto>`. Mostre o caminho antes de criar e confirme com `git worktree list`. Reuse branch/PR existente após a triagem; não crie nova branch para correção de QA sem motivo. Para issue nova: `git worktree add -b <numero>-<assunto> <diretorio> origin/main`. Registre SHA inicial, instale hooks com `bash "$S/install-worktree-hooks.sh" <wt>` no worktree e confira `core.hooksPath`. Antes do PR, integre `origin/main`, preserve a intenção da issue e repita gates que o conflito afeta. Não altere checkout principal nem outro worktree.

## Autoria dos commits

Use o nome e o e-mail associados à conta GitHub do humano como autor. Confira com `git var GIT_AUTHOR_IDENT` e use `git commit --author="Nome <e-mail>"` quando a configuração do clone apontar para outra identidade. Use uma responsabilidade por commit e até 200 linhas revisáveis. Se for indispensável ajustar `TETO_COMMIT`, inclua `Motivo do limite:` no corpo. Use título Conventional Commits em português e explique motivo e efeito. Para Codex, use o trailer do [commit de referência](https://github.com/matheusbragaalmeida/aFIRMA/commit/24d7fbd6cb53544f07a45d6d42c04a2849bd9e8b). Para outro agente, use a identidade oficial dele.

Registre em `Modelo:` o identificador completo do executor daquele commit. Use a identificação da sessão ou a informada pelo mantenedor. Não deduza a versão pelo nome da ferramenta nem copie o exemplo. Registre o esforço em `Esforço:` separadamente.

- Para GPT, use família, versão com número menor e variante, como `gpt-6.3-Astra` ou `gpt-6.2-sol`. Identificadores como `gpt-6` e `gpt-6.3` são incompletos.
- Para outros modelos, mantenha a nomenclatura do provedor com nome e versão. O lote e o hook conferem o formato. Só o executor pode conferir se a identificação corresponde à sessão.
- Antes do push, confira todas as mensagens com `git log --format=%B origin/main..HEAD`. Se houver mais de um executor, preserve os dados de cada um em cada commit original.

Deixe uma linha em branco antes do bloco final de coautoria para que o Git reconheça o trailer. Exemplo de mensagem:

```text
fix(ci): preparar o cache do Maven

Resolve as dependências antes da varredura para evitar consultas
repetidas ao Maven Central durante a análise.

Modelo: gpt-6.2-sol
Esforço: low
Refs: #123

Co-authored-by: Codex <codex@openai.com>
```

O Merge Commit preserva cada commit e sua autoria. Confira os SHAs originais na main.

## Ambiente local

O ambiente principal é `http://localhost:8081`. Confira saúde, login e cada caminho do teste. Nunca inclua segredos na receita.

## Entrada e encerramento

Use o Git que registrou os worktrees, de preferência WSL no Windows. Um caminho `/mnt/c` ausente no Git do Windows não comprova abandono. Nunca faça limpeza global. Execute todos os comandos abaixo na raiz confirmada, com `C="$S/ciclo.py"`. Avise antes dos arquivos de controle em `~/.local/state/afirma/<id-do-clone>/` (registro privado e bloqueio entre sessões). Não salve segredos.

1. Rode `python3 "$C" entrada` no início de cada tarefa. Com a issue conhecida, acrescente `--issue <n>` para consultar bloqueios no GitHub e `--depende <n>` para cada pré-requisito adicional. Na primeira vez, apresente o inventário do Git e Docker, os vínculos e o plano por classe. Recursos antigos sem prova de origem, compartilhados, permanentes ou de terceiros ficam preservados. Aguarde o aceite específico do plano. Use `python3 "$C" aprovar <hash>` acrescentando `--remover <branch>` somente para cada proposta Git explicitamente aceita. Só inclua `--remover-projeto <nome>` se a proposta relacionar os recursos exatos do projeto parado, a issue integrada e a pessoa autorizar expressamente a remoção desses dados antigos. Projetos com várias origens, uso externo ou porta 8081 ficam preservados. Execute a entrada de novo. Se mudar o inventário, reapresente. Não interprete a aprovação como autorização geral.
2. A entrada guarda alterações comprovadamente integradas e sincroniza main por avanço simples. Diante de incerteza, preserve e informe. Sem reset, clean ou descarte de inéditos. Inspecione falhas de CI pelo link e comunique o motivo. Mantenha o ambiente e prossiga com as independentes. Se a escolhida depender de falha, avise e aguarde decisão. Para cada integrada, anuncie a limpeza antes de `python3 "$C" encerrar <n>`. Confira o relatório e rode `python3 "$C" auditar`. Falha deixa encerramento pendente. Retome sem repetir exclusões concluídas.
3. Crie ou retome o worktree e rode `python3 "$C" registrar <n> <wt>` antes de editar. Sem ambiente para documentação e mudanças internas. Para QA reutilize 8081 com `python3 "$C" principal <n> java` ou só os serviços necessários. Não substitua uma receita em teste. O encerramento recompõe os serviços reservados a partir da main.
4. Somente por necessidade técnica, por exemplo instalação limpa, migração destrutiva ou conflito de QA, explique o motivo antes de `python3 "$C" isolado <n> <slot> --motivo '<razão>' --avisado`. Slots 2 a 9. Para combinar arquivos repita `--compose compose.dev.yaml --compose compose.gateway.yaml`. Não crie recursos por comandos avulsos. Use dados fictícios ou cópias descartáveis. Dados reais exigem autorização específica e não podem entrar no descarte automático.
5. Após merge, descarte sem backup somente recursos temporários exclusivos registrados. Preserve imagens compartilhadas, volumes permanentes, arquivos ignorados, trabalho inédito e projetos externos. Confira a ausência dos resíduos, o SHA de main e o Git limpo. Informe contagens reais, recursos mantidos e pendências. Sem tarefas ativas, o objetivo é zero recursos temporários e só as imagens principais e integrações necessárias. Registros desconhecidos exigem investigação e autorização específica.
