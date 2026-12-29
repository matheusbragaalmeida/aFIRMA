# Onde trabalhar e como retomar

## Escolha do clone

A preferência identifica o clone principal de `matheusbragaalmeida/aFIRMA`. O diretório de uma conversa, a cópia da skill, uma pasta com PDFs e o nome de uma pasta não identificam esse clone.

1. Localize `scripts/repositorio.py` a partir do `SKILL.md` carregado. Use Python 3. Para caminho informado nesta conversa, passe a raiz absoluta como argumento. Sem indicação, rode o seletor sem argumento. Ele ignora `AFIRMA_CLONE` herdado. Essa variável serve somente para manter a escolha nos registros da sessão após a confirmação. Ele confere a preferência e o contexto Git atual. Um worktree aponta para seu clone principal. Em conflito, apresente os caminhos e peça a escolha, inclusive se uma variável herdada contrariar o pedido. Não resolva por data, nome ou ordem de descoberta.
2. Sem clone confirmado, pergunte logo no início **“Onde fica o repositório da FIRMA? Se ainda não existe, em qual pasta devo cloná-lo? Pode indicar Documentos ou o caminho completo.”** Mostre opções conhecidas. Aguarde antes de buscar tarefas, gravar ou clonar. Se a pessoa já indicou uma pasta, resolva só essa escolha. Caminho salvo inválido, remoto divergente, acesso negado ou mais de um candidato exigem esclarecimento. Não trate falha de acesso como ausência.
3. “Documentos” significa a pasta do sistema. No PowerShell use `[Environment]::GetFolderPath('MyDocuments')`, inclusive com OneDrive. No WSL converta o caminho do Windows com `wslpath -u`. No Linux consulte `xdg-user-dir DOCUMENTS` se disponível. Em outras plataformas confirme a pasta real. Verifique a própria pasta, `aFIRMA` e `aFIRMA/repositorio` sob ela, sem varrer o disco. Reaproveite o clone confirmado. Se a pessoa indicou onde criar, anuncie o destino e o impacto antes de clonar. Prefira `Documentos/aFIRMA`. Se contiver outros arquivos, preserve-os e proponha `Documentos/aFIRMA/repositorio`. Nunca clone dentro de outro repositório ou sobre conteúdo. Depois de escolhido o destino novo, use `git clone --branch main https://github.com/matheusbragaalmeida/aFIRMA.git "$destino"` e valide novamente.
4. Se a pessoa indicou um padrão, anuncie o arquivo de preferência e salve com `python3 "$localizador" "$clone" --definir`. Troca de preferência existente exige escolha expressa e `--substituir`. A preferência pessoal fica em `%LOCALAPPDATA%/afirma/repositorio.txt` ou `${XDG_CONFIG_HOME:-$HOME/.config}/afirma/repositorio.txt`. Windows e WSL têm preferências separadas. Escolha pontual vale só para a sessão. Não grave no Git, não altere a preferência ao retomar um worktree.

## Antes da fila

No Bash, `localizador` é o caminho absoluto do seletor carregado. Após resolver eventuais dúvidas, use a raiz escolhida. Para escolha pontual, acrescente `"$caminho"` à primeira chamada. Em cada novo terminal, restabeleça as variáveis a partir da seleção confirmada.

```bash
clone="$(python3 "$localizador")" || exit 1
cd "$clone" || exit 1
export AFIRMA_CLONE="$clone"
S="$clone/.agents/skills/iniciar-tarefas/scripts"
git status --short --branch
git worktree list
```

Releia a skill e as instruções do clone se a revisão ou a cópia mudou. No Windows prefira o Bash do WSL para toda a sessão. Mantenha Git, Python, caminhos, hooks e worktrees no mesmo ambiente. Confirme `python3`, `git`, `gh` e `jq`. Docker só é necessário para o ambiente que o usa. Atualize as referências com `git fetch origin` e confira `origin/main` antes de derivar a base. Se o clone só acompanha main, consulte também `git ls-remote --heads origin` antes de concluir que uma branch não existe. Sem atualização confirmada, indique que a referência pode estar antiga.

Mostre no chat **Repositório** com caminho absoluto, **Branch** e **Pasta de edição**. Antes da implementação, indique o worktree real, a issue e o arquivo do lote. Ao mudar de pasta e ao encerrar, repita onde reabrir o trabalho. No WSL informe também o caminho do Explorer com `wslpath -w` quando aplicável. Caminhos pessoais ficam fora de issues, comentários e PRs.

## Evidências e recuperação

| Pergunta | Onde conferir |
| --- | --- |
| De quem é a issue e qual é o estado de negócio? | Issue e item do Project 6 lidos agora. |
| Que código existe e foi integrado? | Worktree, branch, SHA, PR, checks e ancestralidade em main. |
| Onde a execução parou? | Lote aberto, pacote privado e parecer explícito na conversa. Registre próximo passo, revisão e evidência com `--note`. |

| Ocorrência | Ação |
| --- | --- |
| Leitura transitória | Até três leituras no total, contando as tentativas do script. Sem resposta, registre pendência. Autenticação ou permissão recusada interrompe de imediato a operação afetada. |
| Escrita sem resposta, inclusive push | Consulte por URL, vínculo, conteúdo, autor ou SHA. Complete somente a parte comprovadamente ausente e ainda autorizada. Se incerto, pare. |
| Branch sumiu, worktree inválido, conflito ou estados incompatíveis | Preserve arquivos e commits. Confira `git worktree list`, referências locais e remotas, PR e histórico. Sem reset, limpeza, recriação ou push forçado automático. |
| CI indisponível, teste inconclusivo ou SHA novo | Mantenha pendente. Revalide a revisão, o impacto e os aceites afetados. Nunca deduza aceite da ausência de falha. |
| Interrupção | Releia o estado real. Use o mesmo lote aberto e pacote, registre o motivo e o próximo passo. Não repita claim, comentário, criação ou merge confirmado. |

Ao mudar de máquina ou terminal, confira se os caminhos do registro ainda identificam os mesmos arquivos. Não compartilhe pacotes privados por padrão.
