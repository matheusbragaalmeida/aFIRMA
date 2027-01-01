# Planejamento e relato semanal

A sexta é histórico narrativo, escrito no momento da entrega e atualizado durante a semana. Use `python3 "$S/semana.py" init sexta` para criar o arquivo de `<clone>/work/afirma-semana` (ou `AFIRMA_WEEKLY_DIR`). Cada frente tem título e resumo de uma ou duas frases. Cada issue do lote tem seção `(#<n>) <claim>` com: o que fiz, como fiz, o que o agente verificou, o que o usuário testou, comandos copiáveis, PR e pendências. Não atribua ao usuário teste que ele não relatou. Questões bloqueadas ficam numa seção própria com responsável e próxima ação. Termine com a próxima semana.

`python3 "$S/semana.py" check --lote <arquivo> --file <relato>` recusa relato que omite uma issue. `python3 "$S/lote.py" close <arquivo> --semana <relato>` executa a mesma checagem. Bloqueadas e invalidadas constam do relato e mantêm o lote aberto até o encerramento auditado. A checagem confirma cobertura de IDs, não qualidade da narrativa: releia o texto antes de apresentar.

Segunda, sob demanda: leia a sexta anterior com `python3 "$S/semana.py" show sexta --date <AAAA-MM-DD da sexta anterior>`, consulte Project e PRs atuais com `bash "$S/semana.sh"`, crie `python3 "$S/semana.py" init segunda`, proponha prioridades, carry-over, bloqueios e decisões. O usuário decide a prioridade final. A leitura de estado atual vence texto semanal antigo. Não programe reunião automaticamente.

No encerramento do lote, mostre por issue: claim, estado, PR, teste manual, gates, revisões, bloqueios e próximo passo. Use `python3 "$S/lote.py" baseline` sob demanda para comparar QA, CI e paradas para decisão; compare lotes com mesmo modelo e esforço.
