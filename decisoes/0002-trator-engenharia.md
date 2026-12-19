# ADR 0002 · Consultar a manutenção pela aba Engenharia do Trator

- **Data** · 19/12/2026
- **Estado** · Aceita. O mantenedor aprovou em 19/12/2026 a aba única após AssineAi, a grade com filtro Categoria e a expansão na linha. O mantenedor escolheu uma aba funcional no único Trator na discussão da [#346](https://github.com/matheusbragaalmeida/aFIRMA/issues/346) com o agente. Implementação em [#366](https://github.com/matheusbragaalmeida/aFIRMA/issues/366).
- **Módulos** · Engenharia, acesso administrativo e Trator
- **Histórico** · [ADR 0001](0001-aceites.md) para os aceites de tela e banco.

## Problema

O [painel](../MANUTENCAO.md) registra evidências em texto e em tabelas de formatos diferentes. Para saber se uma execução continua válida ou por que uma instalação parou, o mantenedor precisa cruzar registros, regras do produto e revisão do código. A dificuldade é reunir o contexto sem confundir um resultado antigo com uma garantia atual.

## Alternativas e custo

| Opção | Falta cobertura do Trator? | Por que GLOBAL foi recusada? | Custo |
| --- | --- | --- | --- |
| Markdown | Estado desta revisão, Cobertura retirada e depois #296 | Registro #342, DATABASE.md e guarda SQL | Baixo. Busca manual entre arquivos. |
| Visão gerada de leitura | Filtrar por cobertura ausente e abrir a seção de origem | Pesquisar GlobalUsuarioSms no índice e seguir o vínculo do cenário | Médio. Gerador, controle de acesso e distribuição de novo artefato. |
| Aba Engenharia | Categoria Testes, filtrar por cobertura ausente, abrir a linha do Trator e seguir #296 | Categoria Banco, filtrar por #342, abrir a guarda e seguir a compatibilidade | Maior. Exige autorização no servidor, empacotamento, testes de leitura e revisão do catálogo. Reaproveita a navegação do produto. |

## Decisão e fluxo aprovado

O mantenedor quer consultar a engenharia dentro da FIRMA. Uma pessoa que altera uma regra de negócio pode descobrir se a mudança tem cobertura e qual evidência falta antes de liberar uma opção. Ver o painel não equivale a aprovar a regra.

1. O Trator é único. Na mesma barra de módulos, uma pessoa autorizada acessa **GLOBAL**, **Regra de Negócio**, **AssineAi** e **Engenharia**, nessa ordem. A nova aba usa `trator-aba` e `aria-current="page"` quando ativa. Ela fica disponível em todas as abas atuais. A marca continua no cabeçalho.
2. Uma grade única tem o filtro **Categoria** com Testes, Banco e Ambiente. São valores de filtro, sem abas internas. A grade mostra origem, finalidade, ambiente e estado. Filtros ficam nos cabeçalhos. O rodapé reúne contagem, paginação e largura.
3. A ação Visualizar abre detalhes com arquivo relativo, evidência, revisão de origem, impacto, recuperação e vínculo para a issue. Ao fechar, devolve o foco ao botão. Sem correspondências, indique como limpar os filtros. Fonte ausente ou inválida deve aparecer como indisponível, sem inventar resultados.
4. Use a estrutura da [GLOBAL](../src/main/resources/templates/paginas/global/trator.html), FirmaTrator.montar, filtros de FirmaTabela, botão visualizar e expansão compartilhada. Preserve navegação por teclado, foco visível e rolagem em 390 px.

## Semântica e limites

- **Cadastrado** indica um cenário descrito sem prova de execução. **Execução observada** exige evento com resultado e referência. A falha de um teste pode ser um resultado observado.
- **Cobertura ausente** exige lacuna explícita, como a retirada das suítes. Uma consulta sem linhas não prova ausência. **Desatualizado** sinaliza referência superada ou substituída. Não deduza validade apenas pela data.
- A [#296](https://github.com/matheusbragaalmeida/aFIRMA/issues/296) pressupõe verificações retiradas. O exemplo da [#342](https://github.com/matheusbragaalmeida/aFIRMA/issues/342) registra uma recusa anterior à escrita. Consultar [DATABASE.md](../DATABASE.md#inicialização-sem-migrações) e [#326](https://github.com/matheusbragaalmeida/aFIRMA/issues/326) antes de propor conversão.
- Fonte única em MANUTENCAO.md, com recorte público à equipe revisado na compilação. Sem acesso ao sistema de arquivos do host, logs, variáveis, credenciais, dados pessoais ou nomes privados de máquinas. Exibir ambiente declarado, nunca sugerir telemetria ao vivo. Usar texto simples e destinos de link permitidos.
- Acesso administrativo explicitamente habilitado na instalação. Validar permissão em cada pedido, inclusive URL direta. Sem edição, comandos, exclusão, restauração ou migração. Sem tabela nova.

## Consequências e revisão

Atualizar o painel exige recompilar a revisão. Um formato novo precisa de validação para não omitir linhas. Conferir uma ausência e uma incompatibilidade contra o Markdown a cada mudança de formato. Reavaliar se a busca continuar exigindo abrir várias fontes, se houver divergência entre projeção e registro ou se o custo de manutenção superar o benefício. A decisão não libera nenhuma opção de assinatura.
