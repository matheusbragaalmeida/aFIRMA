package com.afirma.assina;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
class ServicoInstalacao {
    record Servico(String id, String nome, boolean senhaPadrao) {}
    private static final List<Servico> CATALOGO = List.of(
            new Servico("docuseal", "DocuSeal", true),
            new Servico("chatwoot", "Chatwoot", true),
            new Servico("mathesar", "Mathesar", true),
            new Servico("maily", "Maily", false),
            new Servico("sms", "SMS Gateway", false),
            new Servico("whatsapp", "WhatsApp", false),
            new Servico("n8n", "n8n", true),
            new Servico("bpmn", "BPMN", false),
            new Servico("mailpit", "Mailpit", false));
    private static final List<String> SERVICOS = CATALOGO.stream().map(Servico::id).toList();
    private final DestinosInstalacao destinos;
    private final JdbcTemplate banco;
    private final AcessoGlobal acesso;
    private final WhatsappInstalacao whatsapp;
    private final N8nInstalacao n8n;
    private final TransactionTemplate transacao;
    private final ContasServicosInstalacao contas;
    private final CofreCertificadoEmpresa cofre;
    private final ReinicioChatwootInstalacao reinicioChatwoot;

    ServicoInstalacao(JdbcTemplate banco, TransactionTemplate transacao,
            ContasServicosInstalacao contas, CofreCertificadoEmpresa cofre, ReinicioChatwootInstalacao reinicioChatwoot, AcessoGlobal acesso, WhatsappInstalacao whatsapp, N8nInstalacao n8n, DestinosInstalacao destinos) {
        this.destinos = destinos;
        this.n8n = n8n;
        this.banco = banco;
        this.acesso = acesso;
        this.whatsapp = whatsapp;
        this.transacao = transacao;
        this.contas = contas;
        this.cofre = cofre;
        this.reinicioChatwoot = reinicioChatwoot;
    }

    boolean abrirNoPrimeiroAcesso() {
        return !exigeAcessoAdministrativo();
    }

    boolean exigeAcessoAdministrativo() {
        return Boolean.TRUE.equals(banco.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM "GLOBAL" WHERE "GlobalPasskeysUsuario" <> '{}'::jsonb)
            """, Boolean.class));
    }

    Situacao situacao() {
        var dados = carregar();
        var etapas = new ArrayList<Etapa>();
        etapas.add(daFirma(dados));
        for (String servico : SERVICOS) {
            var gravadas = banco.query("""
                SELECT dados->>'origem' AS origem, dados->>'estado' AS estado, dados->>'identificador' AS identificador, dados->>'motivo' AS motivo
                FROM (SELECT "GlobalServicosInstalacao" -> CAST(? AS text) AS dados
                    FROM "GLOBAL" WHERE "GlobalId"=?) conta
                WHERE dados IS NOT NULL
                """, (linha, indice) -> new Etapa(servico, linha.getString("estado"),
                    linha.getString("identificador"), linha.getString("motivo"), linha.getString("origem")), servico,
                    dados == null ? null : dados.administrador());
            if (gravadas.isEmpty() && List.of("n8n", "bpmn", "mailpit").contains(servico)) continue;
            var etapa = gravadas.isEmpty() ? new Etapa(servico, "PENDENTE", null, null) : gravadas.getFirst();
            if ("BLOQUEADO".equals(etapa.estado()) && contas.configurado(servico)
                    && ("O endereço de provisionamento deste serviço não está configurado.".equals(etapa.motivo())
                        || ContasServicosInstalacao.semEndereco().motivo().equals(etapa.motivo()))) {
                etapa = new Etapa(servico, "PENDENTE", null, "Endereço configurado. Tente novamente para confirmar o acesso.");
            }
            etapas.add(etapa);
        }
        return new Situacao(dados == null ? null : dados.cadastro(), etapas, CATALOGO,
                etapas.stream().allMatch(Etapa::resolvida),
                dados != null && etapas.stream().skip(1).allMatch(Etapa::resolvida));
    }

    ContasServicosInstalacao.Resultado testarSms(String usuarioSms, String senha) {
        String usuario = usuarioSms == null ? "" : usuarioSms.strip();
        if (!usuario.matches("[A-Za-z0-9@.+_-]{1,63}") || senha == null || senha.isBlank() || senha.length() > 256) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cole o Username e o Password exibidos no SMS Gateway.");
        }
        return contas.verificarSms(usuario, senha);
    }

    void testarN8n(N8nInstalacao.Escolha escolha) {
        if (escolha == null || "DEPOIS".equals(escolha.modo()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione uma conexão.");
        n8n.verificar(escolha);
    }

    void testarDestino(DestinosInstalacao.Escolha escolha) {
        destinos.testar(escolha);
    }

    Situacao executar(Pedido pedido) {
        if (pedido.destinos() != null && pedido.n8n() != null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha apenas uma origem para o n8n.");
        var escolhas = pedido.destinos() == null ? java.util.Map.<String, DestinosInstalacao.Destino>of()
                : destinos.validar(pedido.destinos());
        var automacao = pedido.n8n() == null ? null : n8n.verificar(pedido.n8n());
        return transacao.execute(estado -> {
            bloquear();
            var atual = situacao();
            if (atual.concluida() || atual.servicosProntos()) return atual;
            if (atual.cadastro() != null && pedido.senha() == null && automacao == null && escolhas.isEmpty()
                    && atual.etapas().stream().allMatch(e -> e.resolvida()
                        || "firma".equals(e.servico()) || "maily".equals(e.servico()))) {
                gravar(carregar().administrador(), "maily", contas.criar("maily", atual.cadastro(), null));
                return situacao();
            }

            boolean precisaSenha = CATALOGO.stream().filter(Servico::senhaPadrao).anyMatch(servico -> {
                var escolha = escolhas.get(servico.id());
                boolean docker = escolha != null ? "DOCKER".equals(escolha.modo()) : !"n8n".equals(servico.id());
                return docker && atual.etapas().stream().noneMatch(e -> servico.id().equals(e.servico()) && e.resolvida());
            });
            if (precisaSenha) validarSenha(pedido.senha());
            var smsAtual = atual.etapas().stream().filter(etapa -> "sms".equals(etapa.servico()))
                    .findFirst().orElseThrow();
            boolean configurarSms = !pedido.pularAndroid()
                    && (!"PRONTO".equals(smsAtual.estado()) || (pedido.senhaSms() != null && !pedido.senhaSms().isEmpty()));
            String usuarioSms = pedido.usuarioSms() == null ? "" : pedido.usuarioSms().strip();
            var dados = inicializar(pedido, atual);
            if (automacao != null) gravar(dados.administrador(), "n8n", automacao);
            var separados = new java.util.HashSet<String>();
            for (var entrada : escolhas.entrySet()) {
                String id = entrada.getKey();
                var destino = entrada.getValue();
                if ("DOCKER".equals(destino.modo()) && !List.of("bpmn", "mailpit", "n8n").contains(id)) continue;
                separados.add(id);
                if (atual.etapas().stream().anyMatch(e -> id.equals(e.servico()) && e.resolvida())) continue;
                if ("n8n".equals(id) && "DOCKER".equals(destino.modo())) {
                    gravar(dados.administrador(), id, n8n.configurarProprietario(dados.cadastro(), pedido.senha(), false));
                } else {
                    String situacao = "DEPOIS".equals(destino.modo()) ? "DISPENSADO" : "ACESSIVEL";
                    gravar(dados.administrador(), id, new ContasServicosInstalacao.Resultado(situacao,
                            "EXTERNO".equals(destino.modo()) ? destino.base() : null, null));
                }
                banco.update("""
                    UPDATE "GLOBAL" SET "GlobalServicosInstalacao" = jsonb_set("GlobalServicosInstalacao",
                        ARRAY[CAST(? AS text), 'origem'], to_jsonb(CAST(? AS text))) WHERE "GlobalId"=?
                    """, id, destino.modo(), dados.administrador());
            }
            if (!separados.contains("sms") && pedido.pularAndroid() && !smsAtual.resolvida()) {
                gravar(dados.administrador(), "sms", new ContasServicosInstalacao.Resultado("DISPENSADO", null, null));
            } else if (configurarSms && !separados.contains("sms") && !smsAtual.resolvida()) {
                var sms = testarSms(usuarioSms, pedido.senhaSms());
                if (!"PRONTO".equals(sms.estado()) && "PRONTO".equals(smsAtual.estado())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, sms.motivo());
                }
                gravar(dados.administrador(), "sms", sms);
                if (!"PRONTO".equals(sms.estado())) return situacao();
                cofre.guardarCredencialSms(dados.administrador(), usuarioSms, pedido.senhaSms());
            }
            if (!separados.contains("whatsapp") && atual.etapas().stream().noneMatch(etapa -> "whatsapp".equals(etapa.servico()) && etapa.resolvida())) {
                gravar(dados.administrador(), "whatsapp", whatsapp.confirmar(pedido.whatsappConectado()));
            }
            for (String servico : SERVICOS) {
                if (separados.contains(servico) || List.of("n8n", "sms", "whatsapp", "bpmn", "mailpit").contains(servico)) continue;
                if (atual.etapas().stream().noneMatch(etapa -> servico.equals(etapa.servico()) && etapa.resolvida())) {
                    var resultado = servico.equals("chatwoot") && whatsappPronto()
                            ? contas.criarChatwootComWhatsapp(dados.cadastro(), pedido.senha(), whatsapp)
                            : contas.criar(servico, dados.cadastro(), pedido.senha());
                    gravar(dados.administrador(), servico, resultado);
                }
            }
            return situacao();
        });
    }

    record PedidoVinculo(String servico, String login, String senha) {}

    Situacao vincular(PedidoVinculo pedido) {
        if (pedido == null || pedido.servico() == null || !List.of("docuseal", "mathesar", "n8n").contains(pedido.servico())
                || pedido.senha() == null || pedido.senha().isEmpty() || pedido.senha().length() > 1024)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o serviço e os dados da conta.");
        var id = pedido.servico();
        boolean usuario = "mathesar".equals(id);
        String login = campo(pedido.login(), usuario ? 150 : 200);
        if (!usuario && !login.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o e-mail da conta.");
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregarBloqueado(id);
            var anterior = dados.cadastro();
            var cadastro = new Cadastro(anterior.nome(), anterior.sobrenome(),
                    usuario ? anterior.email() : login.toLowerCase(Locale.ROOT),
                    usuario ? login : anterior.usuarioLogin());
            var resultado = "n8n".equals(id) ? n8n.configurarProprietario(cadastro, pedido.senha(), true)
                    : contas.vincular(id, cadastro, pedido.senha());
            if (!"PRONTO".equals(resultado.estado()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, resultado.motivo());
            gravar(dados.administrador(), id, resultado);
            return situacao();
        });
    }

    VinculoChatwoot vincularChatwoot(PedidoChatwoot pedido) {
        if (pedido == null || pedido.senha() == null || pedido.senha().isEmpty() || pedido.senha().length() > 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o e-mail e a senha do Chatwoot.");
        }
        String email = campo(pedido.email(), 200).toLowerCase(Locale.ROOT);
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o e-mail do Chatwoot.");
        }
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregarBloqueado("chatwoot");
            var acesso = contas.autenticarChatwoot(email, pedido.senha());
            var organizacoes = acesso.organizacoes();
            if (pedido.organizacao() == null && organizacoes.size() > 1) {
                return new VinculoChatwoot(organizacoes, null);
            }
            var organizacao = pedido.organizacao() == null ? organizacoes.getFirst() : organizacoes.stream()
                    .filter(opcao -> opcao.id() == pedido.organizacao())
                    .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Escolha uma organização ativa que você administra."));
            var resultado = whatsappPronto() ? contas.prepararCaixaChatwoot(email, pedido.senha(), organizacao.id(), whatsapp)
                    : new ContasServicosInstalacao.Resultado("PRONTO", email, null, organizacao.id(), acesso.usuario());
            gravar(dados.administrador(), "chatwoot", resultado);
            return new VinculoChatwoot(List.of(), situacao());
        });
    }

    private boolean whatsappPronto() {
        return situacao().etapas().stream().anyMatch(etapa -> etapa.servico().equals("whatsapp") && etapa.estado().equals("PRONTO"));
    }

    boolean reinicioChatwootDisponivel() {
        return reinicioChatwoot.disponivel();
    }

    Situacao reiniciarChatwoot(String confirmacao) {
        if (!"APAGAR CHATWOOT".equals(confirmacao)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Digite APAGAR CHATWOOT para confirmar.");
        }
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregarBloqueado("chatwoot");
            reinicioChatwoot.executar();
            gravar(dados.administrador(), "chatwoot", new ContasServicosInstalacao.Resultado("PENDENTE", null, null));
            return situacao();
        });
    }

    private Instalacao carregarBloqueado(String id) {
        var dados = carregar();
        if (dados == null || situacao().etapas().stream().noneMatch(etapa ->
                id.equals(etapa.servico()) && "BLOQUEADO".equals(etapa.estado())
                        && (etapa.origem() == null || "DOCKER".equals(etapa.origem())))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este serviço local não tem uma pendência de acesso.");
        }
        return dados;
    }

    String prepararPasskey() {
        return transacao.execute(estado -> {
            bloquear();
            var dados = carregar();
            if (dados == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cadastre o primeiro administrador.");
            if (exigeAcessoAdministrativo() || !situacao().servicosProntos()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Conclua a configuração dos serviços.");
            }
            String segredo = SegredosAssinatura.novoSegredo();
            acesso.emitirConvite(dados.administrador(), SegredosAssinatura.resumo(segredo), 5, true);
            return segredo;
        });
    }

    private Instalacao inicializar(Pedido pedido, Situacao situacao) {
        var atual = carregar();
        String usuarioLogin = campo(pedido.usuarioLogin(), 63);
        if (atual != null && atual.cadastro().usuarioLogin().equals(pedido.usuarioLogin())) return atual;
        if (!pedido.usuarioLogin().matches("[a-z]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o usuário.");
        }
        if (atual != null) {
            var anterior = atual.cadastro();
            if (situacao.etapas().stream().anyMatch(etapa -> "PRONTO".equals(etapa.estado())
                    && "mathesar".equals(etapa.servico()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "O usuário já está associado a um serviço pronto.");
            }
            banco.update("""
                UPDATE "GLOBAL" SET "GlobalUsuarioLogin"=? WHERE "GlobalId"=?
                """, usuarioLogin, atual.administrador());
            return new Instalacao(atual.administrador(),
                    new Cadastro(anterior.nome(), anterior.sobrenome(), anterior.email(), usuarioLogin));
        }

        var cadastro = new Cadastro(campo(pedido.nome(), 50), campo(pedido.sobrenome(), 50),
                campo(pedido.email(), 200).toLowerCase(Locale.ROOT), usuarioLogin);
        if (cadastro.nome().length() + cadastro.sobrenome().length() > 99
                || !cadastro.email().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o e-mail e o usuário.");
        }
        int administrador = banco.queryForObject("""
            INSERT INTO "GLOBAL" ("GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario", "GlobalUsuarioLogin")
            VALUES (?, ?, ?, ?) RETURNING "GlobalId"
            """, Integer.class, cadastro.nome(), cadastro.sobrenome(), cadastro.email(), cadastro.usuarioLogin());
        return new Instalacao(administrador, cadastro);
    }

    private void gravar(int administrador, String servico, ContasServicosInstalacao.Resultado resultado) {
        banco.update("""
            UPDATE "GLOBAL" SET "GlobalServicosInstalacao" = jsonb_set("GlobalServicosInstalacao", ARRAY[CAST(? AS text)],
                jsonb_build_object('estado', CAST(? AS text), 'identificador', CAST(? AS text), 'motivo', CAST(? AS text),
                    'organizacao', CAST(? AS bigint), 'usuario', CAST(? AS bigint), 'caixa', CAST(? AS integer)))
            WHERE "GlobalId"=?
            """, servico, resultado.estado(), resultado.identificador(), resultado.motivo(),
                resultado.organizacao(), resultado.usuario(), resultado.caixa(), administrador);
    }

    boolean administradorDaInstalacao(int usuario) {
        var dados = carregar();
        return dados != null && dados.administrador() == usuario;
    }

    private Instalacao carregar() {
        return banco.query("""
            SELECT "GlobalId", "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario", "GlobalUsuarioLogin"
            FROM "GLOBAL" ORDER BY "GlobalId" LIMIT 1
            """, (linha, indice) -> new Instalacao(linha.getInt(1), new Cadastro(
                linha.getString(2), linha.getString(3), linha.getString(4), linha.getString(5))))
                .stream().findFirst().orElse(null);
    }

    private Etapa daFirma(Instalacao dados) {
        if (dados == null) return new Etapa("firma", "PENDENTE", null, null);
        boolean passkey = exigeAcessoAdministrativo();
        return new Etapa("firma", passkey ? "PRONTO" : "PENDENTE", dados.cadastro().email(),
                passkey ? null : "Cadastre a passkey da conta já criada para habilitar o login.");
    }

    private void bloquear() {
        banco.query("SELECT pg_advisory_xact_lock(300, 1)", linha -> {});
    }

    private static String campo(String dado, int maximo) {
        if (dado == null || dado.isBlank() || dado.length() > maximo || dado.matches("(?s).*\\p{Cc}.*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Preencha os dados do primeiro administrador.");
        return dado.strip();
    }

    private static void validarSenha(String senha) {
        if (senha == null || senha.isBlank() || senha.length() < 14)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use pelo menos 14 caracteres.");
        if (senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A senha é longa demais. Use uma senha mais curta.");
    }

    record Pedido(String nome, String sobrenome, String email, String usuarioLogin,
                  String senha, boolean pularAndroid, boolean whatsappConectado, String usuarioSms, String senhaSms,
                  N8nInstalacao.Escolha n8n, List<DestinosInstalacao.Escolha> destinos) {}
    record PedidoChatwoot(String email, String senha, Long organizacao) {}
    record VinculoChatwoot(List<ContasServicosInstalacao.OrganizacaoChatwoot> organizacoes, Situacao situacao) {}
    record Cadastro(String nome, String sobrenome, String email, String usuarioLogin) {}
    record Etapa(String servico, String estado, String identificador, String motivo, String origem) {
        Etapa(String servico, String estado, String identificador, String motivo) {
            this(servico, estado, identificador, motivo, null);
        }
        boolean resolvida() {
            return "PRONTO".equals(estado) || "ACESSIVEL".equals(estado) || "DISPENSADO".equals(estado);
        }
    }
    record Situacao(Cadastro cadastro, List<Etapa> etapas, List<Servico> catalogo, boolean concluida, boolean servicosProntos) {}
    private record Instalacao(int administrador, Cadastro cadastro) {}
}
