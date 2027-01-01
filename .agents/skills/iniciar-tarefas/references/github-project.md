# Operações no GitHub

Confirme repositório e Project #6 no preflight. Resolva cada item pela URL e confira status antes da escrita. Releia depois. Se a saída faltar, verifique o estado antes de tentar completar a operação. Para prévias, use `--dry-run` nos comandos de escrita de `python3 "$S/projeto.py"`. Omita `--execute` ao preparar metadados, PR e publicação. Scripts Bash não oferecem prévia implícita.

Para uma issue ou PR, consulte os vínculos pela URL. A triagem cruza os vínculos do Project com a listagem de PRs do repositório. Se a resposta estiver truncada, o item estiver arquivado ou houver duplicidade, investigue antes de escrever. Reserve a listagem do quadro para `python3 "$S/projeto.py" scan`. O comando `get` mostra os campos usados pelo fluxo.

## Texto de issues e épicos

Use `python3 "$S/projeto.py" create --dry-run` para preparar e `python3 "$S/projeto.py" edit <n> --title <título> --body-file <arquivo> --dry-run` para revisar uma edição. Os dois validam título e descrição com `bash "$S/voz-guard.sh"`, inclusive na prévia. Ao editar um único campo, confira também o outro. Retire `--dry-run` apenas para a escrita autorizada. Em lotes ou chamadas diretas, valide os dois textos finais antes de cada publicação. Use **a FIRMA**, **da FIRMA**, **na FIRMA** com artigo e **aFIRMA** sem artigo, como em **para aFIRMA**. Preserve nomes técnicos e URLs.

## Iniciar e retomar

- Antes de criar, busque assunto equivalente, issue pai e dependências. Um pedido de criar e executar autoriza a criação da issue refinada. `python3 "$S/projeto.py" create --title <título> --body-file <arquivo> --label <nome> --milestone <nome> --dry-run` procura título idêntico. Sem `--dry-run`, cria e verifica. Use issue real no Project para código. Em falha parcial, confira `python3 "$S/projeto.py" get <n>` e recupere vínculo com `python3 "$S/projeto.py" ensure-project <n> --dry-run` e retire a opção após conferir.
- `python3 "$S/triagem.py" <n> <clone>` localiza candidatos. Confira também `mencoes` antes de concluir que não há PR. Menção no corpo é só uma pista. Branch local e cópia em origin com o mesmo nome contam uma vez. Compare seus SHAs antes de retomar. Confira vínculo, branch, base e histórico. PR fechado ou já integrado não deve ser editado como aberto. QA invalidado prevalece sobre encerramento anterior. Reabra a issue após inspeção. Se a branch já foi integrada, resolva a continuidade antes de escrever.
- `python3 "$S/metadados.py" claim <n> --label <nome> --milestone <nome> --execute` exige issue aberta e vinculada em `A FAZER`. Adiciona a conta autenticada, preserva responsáveis e labels, confere o milestone e move `A FAZER` para `EM ANDAMENTO`. Escolha label existente e pertinente. Se faltar milestone adequado, acerte nome e escopo com o usuário antes de criá-lo.
- `python3 "$S/projeto.py" move <n> --to <status> --dry-run` mostra a transição. Remova `--dry-run` só para fatos confirmados conforme a tabela da skill. Status renomeado ou ambíguo impede escrita. `EM PRODUÇÂO` reproduz a opção real do Project 6, inclusive o circunflexo. Não normalize a grafia localmente.

## PR e merge

1. No worktree, confira origem, branch, commits e vínculos. Integre a base e faça revisão antes do teste. Siga o [modelo](template-pr.md) e os [contratos](contratos.md). Inclua `Refs #<issue>` exatamente uma vez e uma linha `Depende de #<issue>` para cada dependência direta. Verifique as dependências reais no GitHub e no escopo.
2. Na raiz do clone rode `python3 "$S/pr-create.py" <wt> <n> --title <título> --body-file <pr.md> --receita <teste.md>` por issue. Sem push. Rode `python3 "$S/parecer.py" entregar <n> [<n> ...]` só para a entrega atual. Mostre toda a saída, inclusive SHA, títulos, descrições, quatro propriedades e efeitos. Guarde o identificador da entrega no lote. Não atribua testes ainda não executados ao gestor.
3. Passe a resposta literal do gestor como um único argumento a `python3 "$S/parecer.py" responder <entrega> '<resposta>'`, sem interpolar texto como comando. Exemplo `Ok #444, não #445, corrija o título`. Um Ok sem números vale só para as pendentes desse grupo. Nunca use aceite de inventário como parecer. Para texto rejeitado, corrija e renove a prévia sem repetir teste funcional já aprovado se a árvore for idêntica. Para falha funcional marque `INVALIDADO PELO QA` e repita a revisão, verificações e receita. Mudança de mensagem também muda SHA. Não sobrescreva trabalho remoto.
4. O script publica cada revisão aceita, sincroniza o Project e Development e registra no SHA o resumo do conteúdo aprovado pelo autor do PR. Confira os links. Em falha parcial confira a escrita antes de `python3 "$S/parecer.py" retomar <n>`. Reexecução idêntica dispensa novo aceite. Código, mensagens ou texto alterados exigem reapresentação. Nunca contorne a fila.
5. A [CI](../../../../.github/workflows/ci-cd.yml) roda em paralelo. A [fila](../../../../.github/workflows/merge-ci.yml) verifica autoria, aceite, revisão, propriedades, dependências e compatibilidade com main. Integra com Merge Commit e dispara publicação. Aguarde a próxima tarefa para consultar. Ausência de publicação ou falha no fechamento exige reconciliação, sem repetir o merge. Falha de CI não inicia correção espontânea.

## Publicação

Separe a receita privada do comentário público de até 15 linhas. Rode `python3 "$S/publicar.py" publish <n> --pr <pr> --body-file <comentário>`. Mostre a prévia e, só com autorização, acrescente `--execute --aprovado-pelo-usuario`. Confira comentário, fechamento e `EM PRODUÇÂO`. Em recuperação, confira as etapas já feitas. Não atribua testes ao usuário sem relato.

Prévia e autorização próprias também são necessárias para `python3 "$S/publicar.py" comment`, `label` e `attach-link`. O último publica uma referência HTTPS já acessível. A classificação feita no claim segue a etapa de início.
