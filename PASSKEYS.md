# Homologação do acesso por passkey

O acesso administrativo pelo navegador exige passkey. Configure `APP_PASSKEY_ORIGEM` com a origem externa exata, sem caminho ou barra no fim. Use HTTPS fora do perfil `local-test`. O Compose de desenvolvimento usa `localhost` com a porta publicada. A credencial fica vinculada ao domínio em que foi cadastrada.

| Fluxo | Autenticação | Verificação |
| --- | --- | --- |
| Entrada, Trator e telas administrativas | Passkey e cookie `afirma_passkey`. Sessão absoluta de 24 horas. | Abrir rotas sem sessão redireciona a Entrar. Depois do login as telas abrem sem chave, JWT ou senha. Sair invalida o acesso. |
| APIs administrativas chamadas pela tela | Cookie de sessão. Escritas exigem a origem configurada. | Confirmar que a sessão só permite as ações autorizadas e que escritas de outra origem são recusadas. |
| Integrações | JWT e chave de API conforme o contrato da rota. | Executar uma chamada com credenciais válidas. A resposta não cria sessão de navegador. |
| Convites e verificação pública | Código de acesso do destinatário e regras da rota pública. | Em uma janela sem sessão administrativa, abrir convite, assinar e baixar PDF final. |

## Primeiro administrador em uma instalação vazia

Use o [ambiente local de desenvolvimento](CONTRIBUTING.md) no próprio computador, com o perfil `local-test`, o proxy da instalação e os serviços em execução. Abra o Chrome com a extensão Bitwarden desbloqueada. Use sempre a mesma origem, inclusive a porta. Para ensaiar do zero, use uma instalação descartável com volumes próprios. Preserve a instalação existente.

1. Na [página inicial](http://localhost:8081/), escolha **Entrar**. Sem passkey, o guia local abre em **Configurar a FIRMA**. O primeiro cadastro dispensa convite por e-mail.
2. Informe nome, sobrenome e e-mail do administrador. Avance para **Senha**.
3. Informe o usuário e uma senha exclusiva para os serviços, com pelo menos 14 caracteres, maiúscula, minúscula, número e símbolo, até 72 bytes. Escolha como conectar o n8n ou mantenha **Configurar depois**. Avance. Para testar sem telefone, escolha **Pular SMS** e **Pular WhatsApp**. Escolha **Configurar contas**. Confira DocuSeal, Chatwoot, Mathesar e Maily em **Estado dos serviços**.
4. Escolha **Cadastrar passkey**. Salve a credencial no Bitwarden. O [Trator GLOBAL](http://localhost:8081/afirma/trator) deve abrir com o cadastro informado. A senha dos serviços não substitui a passkey.
5. Na barra do Trator GLOBAL, escolha **Sair**. Em tela estreita, deslize a barra até o final. Reabra o Trator e confira se volta à entrada. Entre com a mesma passkey e confirme que há apenas um cadastro com os mesmos dados.

Cada instalação atende uma única pessoa ou empresa. A primeira conta fica em `GLOBAL` e a sessão autoriza o acesso ao cadastro do próprio administrador. O guia não cria os registros das antigas tabelas de empresa e permissões. Não execute migrações históricas para provisionar a conta.

## Retomada e recuperação

- **Um serviço ficou bloqueado.** Volte a **Entrar** no mesmo computador, revise os dados salvos e corrija a etapa indicada. Preserve o usuário já associado ao Mathesar. Reenvie a configuração e confira se os serviços prontos continuam prontos.
- **Cadastro cancelado ou expirado.** Volte ao guia e escolha **Cadastrar passkey** novamente. A etapa local tem prazo de cinco minutos. Se a credencial já foi salva e aceita pelo servidor, use **Entrar**.
- **Conta existente sem credencial.** Na [entrada](http://localhost:8081/entrar?cadastro=1), abra **Cadastrar passkey** e informe o e-mail cadastrado. O envio exige SMTP e uma conta elegível sem outra credencial ou convite vigente. Em desenvolvimento, consulte o [Mailpit](http://localhost:8025/) se configurado. Abra o link de uso único na mesma origem em até 15 minutos.
- **Perda de uma passkey já cadastrada.** Primeiro procure a credencial no cofre sincronizado ou use outra credencial válida. Sem acesso, preserve a base e solicite recuperação assistida ao responsável pela instalação. O convite por e-mail não substitui uma passkey existente. O script legado `scripts/administrar-passkeys.sh` depende de tabelas ausentes na instalação GLOBAL. Não o execute nessa base nem reinicie a instalação para recuperar acesso.

## Homologação

Na [#293](https://github.com/matheusbragaalmeida/aFIRMA/issues/293), registre a revisão, navegador, resultado de cada etapa e eventuais falhas sem incluir dados pessoais, links de convite, senhas ou credenciais. Identifique se partiu de base vazia ou de conta existente. A validação com Bitwarden exige a confirmação do responsável.

Em ambiente isolado, confirme também a expiração da sessão em 24 horas, a recusa de sessão revogada e o fluxo de assinatura em outra sessão. Use somente contas de homologação e credenciais próprias das integrações.
