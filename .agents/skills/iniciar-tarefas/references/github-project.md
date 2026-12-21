# Operações no GitHub

Confirme repositório e Project #6 no preflight. Resolva cada item pela URL e confira status antes da escrita. Releia depois. Se a saída faltar, verifique o estado antes de tentar completar a operação. Use `--dry-run` em `projeto.py` e omita `--execute` nos demais scripts para prévias de escrita.

Para uma issue ou PR, consulte os vínculos pela URL. A triagem e a atribuição leem apenas o item do Project do mantenedor e seus PRs vinculados. Se a resposta estiver truncada, o item estiver arquivado ou houver duplicidade, investigue antes de escrever. Reserve a listagem do quadro para `projeto.py scan`. O comando `get` mostra os campos usados pelo fluxo.

## Texto de issues e épicos

Use `projeto.py create` para criar e `projeto.py edit <n> --title <título> --body-file <arquivo> --dry-run` para revisar uma edição. Os dois validam título e descrição com `voz-guard.sh`, inclusive na prévia. Ao editar um único campo, confira também o outro. Retire `--dry-run` apenas para a escrita autorizada. Em lotes ou chamadas diretas, valide os dois textos finais antes de cada publicação. Use **a FIRMA**, **da FIRMA**, **na FIRMA** com artigo e **aFIRMA** sem artigo, como em **para aFIRMA**. Preserve nomes técnicos e URLs.

## Iniciar e retomar

- Antes de criar, busque assunto equivalente, issue pai e dependências. Um pedido de criar e executar autoriza a criação da issue refinada. `projeto.py create --title <título> --body-file <arquivo> --label <nome> --milestone <nome> --dry-run` procura título idêntico. Sem `--dry-run`, cria e verifica. Use issue real no Project para código. Em falha parcial, confira `projeto.py get <n>` e recupere vínculo com `projeto.py ensure-project <n>`.
- `triagem.py <n> <clone>` localiza candidatos. Confira também `mencoes` antes de concluir que não há PR. Menção no corpo é só uma pista. Branch local e cópia em origin com o mesmo nome contam uma vez. Compare seus SHAs antes de retomar. Confira vínculo, branch, base e histórico. PR fechado ou já integrado não deve ser editado como aberto. QA invalidado prevalece sobre encerramento anterior. Reabra a issue após inspeção. Se a branch já foi integrada, resolva a continuidade antes de escrever.
- `metadados.py claim <n> --label <nome> --milestone <nome> --execute` adiciona a conta autenticada, preserva responsáveis e labels, confere o milestone e move `A FAZER` para `EM ANDAMENTO`. Escolha label existente e pertinente. Se faltar milestone adequado, acerte nome e escopo com o usuário antes de criá-lo.
- `projeto.py move <n> --to <status> --dry-run` mostra a transição. Remova `--dry-run` só para fatos confirmados conforme a tabela da skill. Status renomeado ou ambíguo impede escrita.

## PR e merge

1. Integre a base antes do teste manual. Antes da prévia, confira se ela avançou e repita testes afetados após sincronizar. Se mudar o comportamento testado, repita a revisão e reentregue a receita para novo aceite manual. Siga o [modelo](template-pr.md). Valide `pr-create.py <wt> <n> --title <título> --body-file <pr.md>`. Confira manualmente os quatro campos e a última versão do texto.
2. Após os dois aceites, faça push e confira branch e SHA. Acrescente `--execute --teste-aprovado --texto-aprovado` ao comando. Confirme título, corpo e metadados no GitHub. Para retomar sincronização, `metadados.py pr <issue> <pr> --execute` replica os campos da issue, alinha status e vincula em Development. Esse vínculo pode fechar a issue no merge. Prefira `Refs #<n>` no texto.
3. Exija CI verde para a revisão aprovada. Só `Publicar imagem` é esperado como pulado em PR, pois roda no push de `main`. Falha de leitura não prova ausência de CI. Com teste aceito e autorização explícita de merge, use `ship-main.sh <pr> --aprovado-pelo-usuario`. Sem workflow, exija autorização específica adicional para `--sem-ci-autorizado`. `verify-merged.sh <pr>` confirma o SHA em `main`.

## Publicação

Separe a receita privada do comentário público de até 15 linhas. Rode `publicar.py publish <n> --pr <pr> --body-file <comentário>`. Mostre a prévia e, só com autorização, acrescente `--execute --aprovado-pelo-usuario`. Confira comentário, fechamento e `EM PRODUÇÂO`. Em recuperação, confira as etapas já feitas. Não atribua testes ao usuário sem relato.

As mesmas condições valem para `publicar.py comment`, `label` e `attach-link`. O último publica uma referência HTTPS já acessível. A classificação feita no claim segue a etapa de início.
