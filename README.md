# aFIRMA

A FIRMA pretende permitir que qualquer pessoa construa o sistema de gestão do seu próprio negócio, de maneira visual, intuitiva e lúdica.

Ela possui quatro pilares.

- **Integração** · Aproveitar os melhores projetos open source existentes.
- **Unificação** · Oferecer uma única identidade visual e experiência de uso.
- **Criação** · Permitir que as pessoas construam suas próprias regras de negócio.
- **Execução** · Coordenar os sistemas integrados para executar essas regras.

Imagine um músico criando o seguinte processo.

> Compor música → Registrar direitos → Assinar contrato → Distribuir → Receber royalties

Um nutricionista poderia criar outro.

> Cadastrar paciente → Agendar consulta → Avaliar paciente → Elaborar dieta → Acompanhar evolução

Ambos utilizariam a mesma plataforma, com ferramentas e regras diferentes.

**A FIRMA se adapta à maneira como cada pessoa trabalha.**

Essa, para mim, é a essência do produto.

## Por que aFIRMA?

aFIRMA é um acrônimo recursivo para **a firma máxima**. A proposta é reunir ferramentas de código aberto de gestão empresarial (ERP) e relacionamento com clientes (CRM) em uma experiência única. Quem conhece o trabalho define as regras.

Um músico, por exemplo, pode querer liberar a distribuição de uma faixa só depois que todos os coautores assinarem o contrato. É esse tipo de decisão que queremos tornar simples de desenhar e acompanhar. [Conheça a filosofia da FIRMA](FILOSOFIA.md).

## O que já dá para fazer

Você pode configurar a instalação, entrar com uma chave de acesso (passkey) e consultar seu cadastro no [Trator](TRATOR.md). É nessa tela que você encontra registros e inicia ações.

A **assinatura digital** é o primeiro processo em revisão. Os exemplos do músico e do nutricionista ilustram a visão do produto. A execução automática de fluxos personalizados está prevista para uma etapa posterior. [Veja as prioridades e os critérios de aceite](PRD.md).

![Trator da FIRMA](trator.png)

## Instalação local

Use Git, Docker e Docker Compose v2.24.4 ou mais recente. Para o primeiro acesso, instale a extensão do Bitwarden no navegador.

```bash
git clone https://github.com/matheusbragaalmeida/aFIRMA.git
cd aFIRMA
docker compose -f compose.local.yaml up -d --build
```

A primeira execução baixa as imagens, compila a aplicação e prepara os bancos dos serviços. Os dados ficam em volumes Docker.

### Primeira instalação

1. No mesmo computador, abra [a FIRMA](http://localhost:8081/), clique em **Entrar** e revise os dados do primeiro administrador.
2. Configure SMS e WhatsApp se quiser usar esses canais. Você pode pular cada um separadamente. [Como conectar o celular](TECHSPECS.md#sms-e-whatsapp).
3. Informe o usuário e a senha dos serviços. O guia cria ou confirma as contas no DocuSeal, Chatwoot e Mathesar.
4. Cadastre sua [passkey](PASSKEYS.md) no Bitwarden. O guia abre o Trator. Nos próximos acessos, use **Entrar**.

Para consultar endereços, ajustar o ambiente ou parar os serviços preservando os dados, veja [serviços locais](TECHSPECS.md#serviços-locais) e [operação local](TECHSPECS.md#operação-local).

## Documentação

| Quero entender | Onde começar |
| --- | --- |
| A ideia e as decisões de produto | [Filosofia](FILOSOFIA.md) e [requisitos e prioridades](PRD.md) |
| A aplicação e os dados | [Especificações técnicas](TECHSPECS.md), [banco de dados](DATABASE.md) e [manutenção](MANUTENCAO.md) |
| A interface | [Design](DESIGN.md), [Atomic Design](ATOMIC_DESIGN.md), [guia de estilo local](http://localhost:8081/guia-de-estilo.html) e [Trator](TRATOR.md) |
| O acesso e as integrações | [Passkeys](PASSKEYS.md) e [Nostr](NOSTR.md) |
| Como contribuir | [Regras do projeto](AGENTS.md), [iniciar-tarefas](.agents/skills/iniciar-tarefas/SKILL.md) e [grill-me](.agents/skills/grill-me/SKILL.md) |

Antes de criar uma tabela ou alterar este README, obtenha o aceite explícito do mantenedor conforme as [regras do projeto](AGENTS.md).
