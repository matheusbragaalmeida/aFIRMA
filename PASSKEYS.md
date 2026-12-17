# Homologação do acesso por passkey

O acesso administrativo pelo navegador exige passkey. Configure `APP_PASSKEY_ORIGEM` com a origem externa exata, sem caminho ou barra no fim. Use HTTPS fora do perfil `local-test`. O Compose de desenvolvimento usa `localhost` com a porta publicada. A credencial fica vinculada ao domínio em que foi cadastrada.

| Fluxo | Autenticação | Verificação |
| --- | --- | --- |
| Entrada, Trator e telas administrativas | Passkey e cookie `afirma_passkey`. Sessão absoluta de 24 horas. | Abrir rotas sem sessão redireciona a Entrar. Depois do login as telas abrem sem chave, JWT ou senha. Sair invalida o acesso. |
| APIs administrativas chamadas pela tela | Cookie de sessão. Escritas exigem a origem configurada. | Listar dados da própria empresa. Confirmar que outro cliente e origens diferentes não recebem acesso. |
| Integrações | JWT e chave de API conforme o contrato da rota. | Executar uma chamada com credenciais válidas. A resposta não cria sessão de navegador. |
| Convites e verificação pública | Código de acesso do destinatário e regras da rota pública. | Em uma janela sem sessão administrativa, abrir convite, assinar e baixar PDF final. |

## Ambiente de teste

Use o [ambiente existente](http://localhost:8081/) e o [Mailpit](http://localhost:8025/). Preserve os registros e volumes. Em ambiente isolado, ajuste `APP_PASSKEY_ORIGEM` e `ASSINEAI_URL_PUBLICA` para o endereço usado no navegador. Use uma conta ativa, com e-mail único, vínculo com a empresa e permissões administrativas. O cadastro envia um link de uso único válido por 15 minutos.

1. No Chrome com a extensão Bitwarden desbloqueada, abra **Entrar** e solicite o convite. Abra o link nessa mesma origem e salve a passkey no cofre. Entre, saia, entre novamente e verifique as telas do Trator.
2. Em uma conta descartável, simule a expiração no banco de teste alterando somente `expira_em` da sessão selecionada. Confirme que uma rota administrativa volta a exigir login. Faça uma nova sessão, revogue a credencial e confirme que a sessão existente perde acesso.
3. Com uma conta de teste autorizada, crie um envelope e gere um convite. Conclua a assinatura em outra sessão de navegador e baixe o PDF final. Valide as integrações com contas e credenciais próprias de homologação.

## Recuperação

- O operador de identidade usa `scripts/administrar-passkeys.sh listar|emitir|recuperar|revogar` com o ID confirmado da conta. O comando `recuperar` invalida as credenciais daquele usuário e emite um novo convite. Faça a entrega do link pelo canal autorizado.
- Antes de ativar o novo acesso no ambiente de uso, confirme que os operadores necessários conseguiram cadastrar uma passkey, que o SMTP entrega os convites e que a equipe consegue recuperar uma conta. Registre o aceite com Bitwarden na issue #264.
