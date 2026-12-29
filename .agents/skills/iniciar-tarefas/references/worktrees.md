# Worktrees e ambiente local

Parta do [clone confirmado](execucao.md). Use um caminho absoluto ao lado do clone, por exemplo `$(dirname "$clone")/worktrees/<numero>-<assunto>`. Mostre o caminho antes de criar e confirme com `git worktree list`. Reuse branch/PR existente após a triagem; não crie nova branch para correção de QA sem motivo. Para issue nova: `git worktree add -b <numero>-<assunto> <diretorio> origin/main`. Registre SHA inicial, instale hooks com `bash "$S/install-worktree-hooks.sh" <wt>` no worktree e confira `core.hooksPath`. Antes do PR, integre `origin/main`, preserve a intenção da issue e repita gates que o conflito afeta. Não altere checkout principal nem outro worktree.

## Autoria dos commits

Use o nome e o e-mail associados à conta GitHub do humano como autor. Confira com `git var GIT_AUTHOR_IDENT` e use `git commit --author="Nome <e-mail>"` quando a configuração do clone apontar para outra identidade. Use uma responsabilidade por commit e até 200 linhas revisáveis. Se for indispensável ajustar `TETO_COMMIT`, inclua `Motivo do limite:` no corpo. Use título Conventional Commits em português e explique motivo e efeito. Para Codex, use o trailer do [commit de referência](https://github.com/matheusbragaalmeida/aFIRMA/commit/24d7fbd6cb53544f07a45d6d42c04a2849bd9e8b). Para outro agente, use a identidade oficial dele.

Registre em `Modelo:` o identificador completo do executor daquele commit. Use a identificação da sessão ou a informada pelo mantenedor. Não deduza a versão pelo nome da ferramenta nem copie o exemplo. Registre o esforço em `Esforço:` separadamente.

- Para GPT, use família, versão com número menor e variante, como `gpt-6.3-Astra` ou `gpt-6.2-sol`. Identificadores como `gpt-6` e `gpt-6.3` são incompletos.
- Para outros modelos, mantenha a nomenclatura do provedor com nome e versão. O lote e o hook conferem o formato. Só o executor pode conferir se a identificação corresponde à sessão.
- Antes do push, confira todas as mensagens com `git log --format=%B origin/main..HEAD`. Se houver mais de um executor, preserve os dados de cada um também no squash.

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

O squash deve preservar as descrições e os metadados dos commits, com os coautores reunidos no bloco final de trailers. Confira a autoria no commit publicado.

## Ambiente local

O repositório atual tem Java/Maven wrapper e `compose.dev.yaml`. Use o preflight para confirmar ferramentas e comandos atuais. Para QA do produto, use `http://localhost:8081` e preserve o banco e os volumes existentes. Atualize somente os componentes necessários para servir a revisão testada. Quando um ambiente separado for indispensável, documente o motivo. Nesse caso, `bash "$S/up-worktree-env.sh" <wt> <slot>` usa projeto Compose e portas próprias para cada slot, recusa slot ocupado e exige resposta HTTP sem erro. `bash "$S/down-worktree-env.sh" <wt> <slot>` desliga o projeto sem apagar volumes. Confira saúde dos serviços, login e fluxo de teste da issue antes de prometer uma URL; resposta da raiz não prova o caminho completo. Segredos reais não entram na receita. Quando houver canal externo ainda sem configuração, informe a limitação.

O usuário valida manualmente o produto. O agente informa a cobertura disponível e as pendências. Antes de criar ou executar testes, siga [MANUTENCAO.md](../../../../MANUTENCAO.md). Somente o usuário declara o aceite manual. Para assinatura, respeite o PRD atual: cada opção liberada requer execução real em ambiente de teste, regressão automatizada e validação pessoal do responsável. Desligue ambiente só quando ele terminar; remova worktree apenas depois de conferir alterações e commits locais.
