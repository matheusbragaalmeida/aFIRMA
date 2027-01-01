# AGENTS.md ⟡ aFIRMA

Todo agente deve ler este arquivo e [FILOSOFIA.md](FILOSOFIA.md) antes de trabalhar. Releia se a revisão mudar. Escreva código, comentários e documentação em português. Seja breve. Não use travessão em nenhum arquivo. Use **a FIRMA** com artigo e **aFIRMA** sem artigo, como em **para aFIRMA**. A sigla significa **a firma máxima**.

## Primeiro uso

Se a pessoa pedir para preparar o ambiente, siga [Primeira contribuição](CONTRIBUTING.md) e as [versões de referência](TECHSPECS.md#ambiente-do-contribuidor). Antes de depender de Git ou Bash, identifique o sistema e o terminal efetivo do agente. No Windows, confira WSL, distribuição, espaço e integração do Docker. Reaproveite instalações e preserve clones, configurações e volumes. Após reinício, repita o inventário e retome na primeira lacuna.

Confira as duas skills locais, identidade Git, acesso ao Project, preflight, build e produto separadamente. Registre comando, versão, resultado, bloqueio e próximo passo sem segredos. Avise antes de gerar arquivos ou testar. Deixe login, passkey e aceites com a pessoa. Termine indicando a pasta para reabrir e o segundo prompt. Preparar o ambiente não ativa a fila.

## Comece pelo pedido

1. Confira `git status --short --branch`. Preserve o trabalho local e limite o diff ao pedido.
   Para cada nova funcionalidade, identifique como alguém poderá usá-la para criar sua própria regra de negócio. A filosofia orienta a decisão. O PRD define o escopo e [TECHSPECS.md](TECHSPECS.md) descreve a implementação.
2. Antes de criar ou atualizar algo, analise o [PRD](PRD.md). Localize as seções com `rg -n '^##|termo' PRD.md` e leia as regras relacionadas. Para comportamento fora do PRD ou divergente, aplique [grill-me](.agents/skills/grill-me/SKILL.md) antes do código e atualize o PRD conforme o acordo. Mudança interna sem efeito no produto preserva o PRD.
3. Use o [mapa de engenharia](.agents/skills/iniciar-tarefas/references/engenharia.md) para localizar código e evidências. Siga as rotas, permissões e efeitos no [mapa da arquitetura](ARCHITECTURE.md). Informe o resultado, a evidência, suposições e pendências. Nunca exponha segredos.

## Antes de criar ou executar

- O agente principal avisa no chat antes da primeira ação correspondente, mesmo quando o pedido já a menciona. Isso vale em retomadas e antes de delegar. Agrupe por etapa. Se surgir outro arquivo, teste ou mudança de banco, avise antes de prosseguir nessa parte. O aviso não substitui os aceites específicos.
- **Arquivos** · Informe caminho, finalidade e impacto de cada criação direta ou indireta, inclusive auxiliares, saídas de ferramentas, testes e migrações.
- **Testes** · Antes de criar ou executar, indique cenário, arquivo ou comando, motivo e ambiente. Não crie testes ou migrações por rotina. Registre cada teste ou migração no [painel de manutenção](MANUTENCAO.md).
- **Banco** · Mesmo em arquivo existente ou inicializador, informe arquivo, `tabela.coluna` com nomes físicos, tipo, restrições, efeito nos registros e como recuperar a base. Registre mudanças de esquema também em [DATABASE.md](DATABASE.md).
- Ao concluir, confronte o aviso com o diff, arquivos novos e saídas geradas. Indique o que foi criado e o que ficou sem validação. Para o backend, organize por funcionalidade e siga as [responsabilidades de cada camada](.agents/skills/iniciar-tarefas/references/engenharia.md#backend).

Ative [iniciar-tarefas](.agents/skills/iniciar-tarefas/SKILL.md) só pelo comando explícito `$iniciar-tarefas` ou `/iniciar-tarefas`. Menções e exemplos não ativam o fluxo. Na ativação, leia a skill inteira uma vez e prossiga nas continuações sem repetir o anúncio. Fora dela, trabalhe normalmente.

## Limites permanentes

- **Testes** · Use [localhost:8081](http://localhost:8081) para o produto. Preserve registros e volumes. Outro ambiente só quando indispensável. Registre o motivo e o que falta validar em 8081. Testes que limpam dados ou exigem banco vazio usam base descartável.
- **README.md da raiz** · Obtenha autorização explícita do mantenedor para a alteração específica, inclusive indireta ou automatizada.
- **Tabelas** · Antes de implementar cada nova tabela, inclusive técnica ou gerada por ferramenta ou migração, apresente o nome físico e um quadro com **Grupo** e **Colunas propostas**. Inclua todas as colunas, chaves, tipos e restrições relevantes. Exija aceite explícito do mantenedor e registre-o no [DATABASE.md](DATABASE.md) com o SHA-256 do DDL. Se a proposta mudar, renove o aceite.
- **PR** · Identifique a issue vinculada, quando houver. Confira e liste responsáveis, labels, Project e milestone na receita junto dos commits e do PR, destacando decisões pendentes do mantenedor. Após autorização, aplique os valores aprovados e confirme no GitHub.

## Serviços que exigem cadastro

Na tabela de Serviços, reutilize as ações do Trator. **Configurar → Origem** escolhe o servidor. **Vincular conta** autentica uma conta existente. Não crie um botão de conexão exclusivo por integração nem renomeie as opções de origem por serviço. Antes de entregar, compare a linha alterada com outra integração no mesmo estado e confira os ícones, os rótulos, a ordem das opções e o diálogo de vínculo em tela larga e estreita.

Ao integrar um serviço que exige cadastro prévio, inclua a configuração no guia de instalação na mesma entrega. Cadastre o serviço em `ServicoInstalacao.CATALOGO`, que alimenta a tabela de Serviços e o resumo de Senha. Implemente a criação ou confirmação da conta local. Se o serviço exigir outro método de acesso, indique a etapa própria e documente o motivo. Nunca envie a senha padrão a destinos externos ou locais informados pelo operador. Teste instalação nova, conta existente, credencial recusada, adiamento e retomada sem redefinir senhas. Atualize PRD, TECHSPECS e o registro de manutenção.

## Interface

- Leia [Atomic Design](ATOMIC_DESIGN.md), o [catálogo de componentes](DESIGN.md#catálogo-de-componentes) e o [guia HTML](src/main/resources/static/guia-de-estilo.html). Antes do código, informe cada controle, classe ou fragmento a reutilizar, dependências e referência real. Use o mesmo componente no HTML e no JavaScript. Se faltar um exemplo, componha as peças existentes. Explique lacunas antes de criar uma variante compartilhada. Não copie CSS nem improvise estilo local.
- Compare a tela com a referência no navegador, incluindo foco, estados e largura estreita. Informe diferenças e o que não conseguiu conferir.
- Para tela nova ou redesenho, aplique `grill-me` mesmo com PRD, apresente fluxo e layout e aguarde aceite explícito do mantenedor antes de implementar. Registre referência, acordo e evidência por rota ou template no DESIGN.md. Ajustes pontuais já especificados seguem o pedido.
- Cabeçalho só com a marca aFIRMA no canto superior direito. Botões, descrição ou navegação exigem pedido explícito.
- Novos seletores seguem `select.seletor-posicionamento` do passo Campos do [wizard](src/main/resources/templates/paginas/assinaturas/preparar-assinaturas.html). Preserve rótulo associado, teclado e seletor nativo onde faltar `base-select`.
- Ao adicionar projeto open source, atualize a página inicial. Até cinco módulos por linha, com **aFIRMA ERP + CRM** por último.
