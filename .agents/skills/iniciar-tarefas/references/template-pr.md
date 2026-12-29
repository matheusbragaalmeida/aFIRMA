# PR único para main

Um PR por issue, branch com número da issue no início, base `main`. Confira PR existente antes de criar. Valide título e corpo com `bash "$S/voz-guard.sh"` e passe o corpo por `--body-file`. O texto deve ser concreto e não atribuir ao usuário um teste que ele ainda não executou. Após o ok do teste manual, apresente o título e a descrição no chat. Abra o PR em rascunho somente após o ok do usuário para o texto apresentado. Siga [PR e merge](github-project.md#pr-e-merge) antes do push e antes de marcar como pronto.

Confira o [painel de manutenção](../../../../MANUTENCAO.md#registro-de-testes-e-mudanças-de-banco) antes de descrever cobertura e mudanças de banco. Na prévia do chat, inclua a issue e os valores conferidos de **Responsáveis**, **Labels**, **Project** e **Milestone**. Sinalize o que depende do mantenedor. Confira o tamanho com `bash "$S/pr-size-guard.sh" <wt> <base>`.

```markdown
Refs #<n>

## O que
<resultado observável>

## Por que
<necessidade da issue e do PRD>

## Como
<decisão técnica e custo relevante>

## Mudanças principais
- <módulo>: <mudança>

## Como testar
**Ambiente:** [abrir aplicação](<URL verificada>). Ativo até o usuário terminar o teste.
**Acesso e dados:** <como usar acesso de teste, papel, registros e arquivo fictício; nunca senha pública>.

1. Acesse [tela inicial](<URL verificada>) e siga <menu e ação exatos>.
   **Esperado:** <resultado visível e específico>.
2. Acesse [tela de resultado](<URL verificada>), execute <ação> e recarregue a página.
   **Esperado:** <resultado persistido e específico>.
3. Exercite <caso de borda e como voltar ao estado inicial>.
   **Esperado:** <comportamento esperado>.

**Serviços auxiliares:** <links Markdown diretos, quando necessários>.
**Limites:** <caminhos não verificados e pré-requisitos externos>.

## Arquivos auxiliares e banco
<arquivos criados e motivos, tabelas e colunas afetadas, impacto e reversão. Para testes ou mudanças de banco, cite o cenário e a linha de MANUTENCAO.md. Para esquema, vincule também a decisão em DATABASE.md.>

## Testes executados
<comandos e resultados reais, incluindo faltas>

## Riscos e recuperação
<Para baixo risco, explique o impacto e como desfazer. Para mudança crítica, vincule o plano de REVERSAO.md e informe responsável, SHA ou digest anterior, dependências, sinal e limite de parada, compatibilidade dos dados, autorizações, ensaio, verificação e limites.>
```

Título curto, em português, no padrão Conventional Commits: `tipo(escopo): ação`, por exemplo `fix(assinatura): preservar convites válidos`. Uma responsabilidade por PR. Acima de 400 linhas revisáveis, informe o número e o motivo antes da abertura. Não use palavra de fechamento automático da issue enquanto o portão manual estiver pendente. `python3 "$S/receita-guard.py"` exige links Markdown e `Esperado:` por passo; revise manualmente se os links funcionam, se a navegação e os dados bastam para alguém testar sem adivinhação, e se o resultado cobre o claim. Repita a receita completa na resposta final, mesmo quando já estiver neste PR. Após CI, confira as etapas efetivamente executadas. Informe quando houver somente compilação, sem testes. Máximo de três tentativas de correção de CI; depois reporte o PR e o bloqueio.
