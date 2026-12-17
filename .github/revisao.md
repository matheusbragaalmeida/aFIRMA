# Revisão das áreas sensíveis

Em 17/12/2026, a consulta de colaboradores com escrita retornou apenas o mantenedor `@matheusbragaalmeida`, administrador. Todas as áreas do [CODEOWNERS](CODEOWNERS) ficam sem segundo revisor com escrita. Antes de incluir terceiros, confirme a conta e a permissão com o mantenedor. Evite exigir aprovação do único responsável enquanto ele próprio abrir os PRs.

## Matriz de conferência

A coluna **Responsável** indica quem o GitHub deve solicitar em PR de outra pessoa, pronto para revisão. A [regra da branch de destino](https://docs.github.com/pt/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-code-owners) vale para o PR. A primeira inclusão do arquivo só produzirá efeito nos PRs seguintes à integração.

| Área | Arquivo | Responsável |
| --- | --- | --- |
| Própria regra | `.github/CODEOWNERS` | @matheusbragaalmeida |
| Instruções | `AGENTS.md` | @matheusbragaalmeida |
| Skill | `.agents/skills/iniciar-tarefas/SKILL.md` | @matheusbragaalmeida |
| Entrega | `.agents/skills/iniciar-tarefas/scripts/ship-main.sh` | @matheusbragaalmeida |
| CI | `.github/workflows/ci-cd.yml` | @matheusbragaalmeida |
| Banco | `src/main/resources/db/estrutura-global.sql` | @matheusbragaalmeida |
| Autenticação | `src/main/java/com/afirma/assina/SessaoPasskey.java` | @matheusbragaalmeida |
| Certificados | `src/main/java/com/afirma/assina/CofreCertificadoEmpresa.java` | @matheusbragaalmeida |
| Assinaturas | `src/main/java/com/afirma/assina/ServicoColetaAssineAi.java` | @matheusbragaalmeida |
| Integração | `chat-baileys/conexao.cjs` | @matheusbragaalmeida |
| Contexto de acesso | `src/main/resources/static/js/sistema.js` | @matheusbragaalmeida |
| Campo de senha | `src/main/resources/templates/fragmentos/moleculas/campo-credencial.html` | @matheusbragaalmeida |
| Publicação | `src/main/resources/static/js/inventor.js` | @matheusbragaalmeida |
| Credenciais de conexão | `src/main/resources/static/js/inventor-configuracao.js` | @matheusbragaalmeida |
| Formulário de conexão | `src/main/resources/templates/fragmentos/organismos/inventor-configuracao.html` | @matheusbragaalmeida |
| Relacionamento | `src/main/resources/templates/paginas/relacionamento/relacionamento.html` | @matheusbragaalmeida |
| Sobreposição | `src/main/resources/static/js/documentos-assinatura.js` | @matheusbragaalmeida |
| Caminho comum | `trator.png` | Nenhum |

No pacote Java compartilhado, a regra cobre também classes vizinhas. Ao separar módulos, confira os novos caminhos. Para `documentos-assinatura.js`, a regra `*documentos*.js` vem depois de `*assinatura*.js` e vence. Se dois responsáveis precisarem receber a solicitação, coloque ambos na mesma linha.

## Proteção da main

Em 17/12/2026, o [conjunto ativo protecao-main](https://github.com/matheusbragaalmeida/aFIRMA/rules/22006953) exigia PR na branch padrão, impedia exclusão e envio forçado e não listava exceções. A consulta à proteção clássica retornou 404. Confira as regras efetivas com `gh api repos/matheusbragaalmeida/aFIRMA/rules/branches/main`.

**Sem exigência pelo GitHub**. Havia zero aprovações mínimas, `require_code_owner_review=false` e nenhum check obrigatório. O pedido de revisão por si só não bloqueia o merge. Registre separadamente a análise do diff e sua autoria, a [CI](workflows/ci-cd.yml) do SHA entregue e os [aceites de teste, texto e merge](../.agents/skills/iniciar-tarefas/SKILL.md#entregar). A revisão do próprio autor continua sem independência.

**Conferência remota pendente**. Após o push autorizado, consulte `gh api 'repos/matheusbragaalmeida/aFIRMA/codeowners/errors?ref=334-revisao-areas'` e confira que `errors` está vazio. No próximo PR autorizado com a regra na base, compare os caminhos com a matriz e confira os pedidos na linha do tempo. Se o autor for o único responsável, registre essa limitação. A solicitação a outra pessoa fica por demonstrar.

**Reversão**. Para desfazer o roteamento, reverta a alteração de `CODEOWNERS` por PR. Nenhuma proteção remota mudou. Uma futura mudança exige decisão específica. Antes dela, registre a configuração do conjunto de regras. Para recuperar, restaure os valores anteriores em Settings → Rules → Rulesets e confira novamente as regras efetivas.
