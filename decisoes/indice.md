# Decisões de arquitetura por módulo

| Módulo | Registro |
| --- | --- |
| Interface e banco de dados | [ADR 0001 · Conferir os registros de aceite de telas e tabelas](0001-aceites.md) |
| Engenharia e acesso administrativo | [ADR 0002 · Aba Engenharia do Trator](0002-trator-engenharia.md) |

## Quando registrar

Use o [modelo](modelo.md) quando uma escolha duradoura de fronteira entre módulos, persistência, autenticação ou integração limitar as próximas mudanças. Inclua controles de engenharia que afetem vários módulos. Deixe correções rotineiras na issue.

1. Escolha o próximo número livre, crie `NNNN-assunto.md` nesta pasta e ligue o arquivo aos módulos afetados no índice.
2. Sem evidência do acordo, mantenha o estado **Proposta** e indique a questão em aberto. Ao confirmar a decisão, registre a evidência e marque **Aceita**.
3. Para mudar a decisão, crie uma sucessora com link para a anterior. Quando a sucessora for aceita, marque a anterior **Substituída**, acrescente o link de volta e preserve o texto e as duas entradas no índice.

O registro explica a escolha. Os [aceites específicos](../AGENTS.md) continuam obrigatórios.
