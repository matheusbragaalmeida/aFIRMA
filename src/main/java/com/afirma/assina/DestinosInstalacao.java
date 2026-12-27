package com.afirma.assina;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import okhttp3.Request;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
final class DestinosInstalacao {
    private static final Map<String,String> ROTAS = Map.of(
        "docuseal", "/sign_in", "chatwoot", "/api", "mathesar", "/auth/login/", "maily", "/playground",
        "operaton", "/engine-rest/engine", "n8n", "/healthz/readiness", "sms", "/health", "whatsapp", "/", "bpmn", "/", "mailpit", "/livez");
    private static final Map<String,String> DOCKER = Map.of(
        "docuseal", "http://docuseal:3000", "chatwoot", "http://chatwoot:3000",
        "mathesar", "http://mathesar:8000", "maily", "http://maily:3000", "operaton", "http://operaton:8080", "n8n", "http://n8n:5678",
        "sms", "http://sms:3000", "whatsapp", "http://baileys:8091", "bpmn", "http://bpmn", "mailpit", "http://mailpit:8025");
    private final ClienteOperaton operaton;
    private final Environment ambiente;
    private final ObjectMapper json;

    private final JdbcTemplate banco;

    DestinosInstalacao(Environment ambiente, ObjectMapper json, JdbcTemplate banco, ClienteOperaton operaton) {
        this.operaton = operaton;
        this.banco = banco;
        this.ambiente = ambiente;
        this.json = json;
    }

    record Escolha(String servico, String modo, String endereco, Boolean confirmado) {}
    record Destino(String modo, String base) {
        boolean exigeVinculo() {
            return "LOCAL".equals(modo) || "EXTERNO".equals(modo);
        }
    }

    Map<String,Destino> validar(List<Escolha> lista) {
        var destinos = new LinkedHashMap<String,Destino>();
        if (lista == null) return destinos;
        if (lista.size() > ROTAS.size()) throw erro("Muitos destinos.");
        for (Escolha item : lista) {
            if (item != null && item.servico() != null && ROTAS.containsKey(item.servico()))
                ProgressoInstalacao.etapa(item.servico(), "teste", "Conferindo a origem.");
            var destino = resolver(item);
            if (destinos.putIfAbsent(item.servico(), destino) != null) throw erro("Serviço repetido.");
        }
        for (var item : destinos.entrySet()) {
            if (item.getValue().exigeVinculo())
                testar(item.getKey(), item.getValue());
        }
        return destinos;
    }

    void testar(Escolha item) {
        var destino = resolver(item);
        if ("DEPOIS".equals(destino.modo())) throw erro("Escolha um destino.");
        testar(item.servico(), destino);
    }

    Destino resolver(Escolha item) {
        if (item == null || item.servico() == null || !ROTAS.containsKey(item.servico()) || item.modo() == null)
            throw erro("Serviço inválido.");
        String chave = item.servico();
        String base = switch (item.modo()) {
            case "DEPOIS" -> throw erro("Todos os serviços são obrigatórios. Escolha uma origem para " + chave + ".");
            case "DOCKER" -> {
                if ("n8n".equals(chave) && !ambiente.getProperty("app.n8n.local", Boolean.class, false))
                    throw erro("O n8n não está ativo. Inicie o ambiente com compose.local.yaml e confira a conexão.");
                yield DOCKER.get(chave);
            }
            case "LOCAL" -> {
                String autorizado = ambiente.getProperty("APP_INSTALACAO_LOCAL_" + chave.toUpperCase(Locale.ROOT), "");
                if (autorizado.isBlank()) throw erro("O administrador ainda não autorizou um destino local para este serviço.");
                try {
                    var uri = URI.create(autorizado);
                    if (uri.getHost() == null || uri.getPort() == 0 || uri.getPort() > 65535 || !List.of("http","https").contains(uri.getScheme())
                            || uri.getUserInfo() != null || uri.getRawQuery() != null || uri.getFragment() != null
                            || !List.of("", "/").contains(uri.getRawPath())) throw new IllegalArgumentException();
                } catch (IllegalArgumentException ex) { throw erro("Revise o endereço local autorizado."); }
                yield autorizado.replaceFirst("/$", "");
            }
            case "EXTERNO" -> {
                if (!Boolean.TRUE.equals(item.confirmado())) throw erro("Confirme o domínio antes de testar.");
                yield N8nInstalacao.origem(item.endereco());
            }
            default -> throw erro("Origem inválida.");
        };
        return new Destino(item.modo(), base);
    }

    String prontidao(String id) {
        if (!DOCKER.containsKey(id)) throw erro("Serviço desconhecido.");
        try {
            testar(id, new Destino("DOCKER", DOCKER.get(id)));
            if (!"n8n".equals(id)) return "DISPONIVEL";
            var consulta = new Request.Builder().url(DOCKER.get(id) + "/rest/settings").build();
            try (var resposta = N8nInstalacao.cliente(true).newCall(consulta).execute()) {
                if (resposta.isSuccessful()) {
                    var inicial = json.readTree(resposta.peekBody(262144).bytes()).path("data")
                            .path("userManagement").path("showSetupOnFirstLoad");
                    if (inicial.isBoolean()) return inicial.asBoolean() ? "CRIAR" : "VINCULAR";
                }
            }
        } catch (ResponseStatusException | java.io.IOException | tools.jackson.core.JacksonException ignorada) {
            // A inicialização pode ainda estar em curso.
        }
        return "AGUARDANDO";
    }

    void testar(String servico, Destino destino) {
        ProgressoInstalacao.etapa(servico, "teste", "Testando a conexão.");
        if ("operaton".equals(servico)) {
            try {
                operaton.testar(destino.base());
                return;
            } catch (java.io.IOException | RuntimeException falha) {
                String motivo = String.valueOf(falha.getMessage());
                if (motivo.matches("Operaton HTTP (401|403)"))
                    throw erro("O Operaton recusou o acesso (" + motivo + "). Confira usuário, senha técnica e permissões.");
                if (motivo.matches("Operaton HTTP [0-9]{3}"))
                    throw erro(motivo + ". Confira o serviço e a rota da API.");
                if (motivo.equals("Destino diferente do autorizado.") || motivo.equals("Credencial técnica incompleta.")
                        || motivo.equals("Resposta inválida do motor.")) throw erro(motivo);
                if (falha instanceof java.io.InterruptedIOException)
                    throw erro("O Operaton não respondeu a tempo. Teste a conexão novamente.");
                throw erro("Falha de comunicação com o Operaton. Confira se o serviço está ativo e teste a conexão novamente.");
            }
        }
        var cliente = N8nInstalacao.cliente(!"EXTERNO".equals(destino.modo()));
        var pedido = new Request.Builder().url(destino.base() + ROTAS.get(servico)).build();
        try (var resposta = cliente.newCall(pedido).execute()) {
            if ("n8n".equals(servico)) {
                if (resposta.code() == 200 && "ok".equals(json.readTree(resposta.peekBody(1024).bytes()).path("status").asString(""))) return;
            } else if (resposta.isSuccessful() || resposta.code() == 401 || resposta.code() == 403) return;
            else if (resposta.code() == 302) {
                String local = resposta.header("Location");
                if ("docuseal".equals(servico) && (destino.base() + "/setup").equals(local)) return;
                if ("mathesar".equals(servico) && "/complete_installation/".equals(local)) return;
            }
        } catch (java.io.IOException | tools.jackson.core.JacksonException ignorada) {
            // Não incluir conteúdo ou endereço da resposta na mensagem pública.
        }
        throw erro("Não foi possível confirmar o servidor de " + servico + ". Confira o destino e tente novamente.");
    }

    // O primeiro administrador guarda as escolhas da instalação inteira.
    Map<String, Destino> atuais() {
        var escolhas = banco.query("""
            SELECT chave, valor->>'origem', valor->>'identificador'
            FROM (SELECT "GlobalServicosInstalacao" AS dados FROM "GLOBAL" ORDER BY "GlobalId" LIMIT 1) admin,
                jsonb_each(admin.dados) AS item(chave, valor)
            WHERE valor->>'origem' IS NOT NULL
            """, (linha, indice) -> new Escolha(linha.getString(1), linha.getString(2), linha.getString(3), true));
        var resultado = new LinkedHashMap<String, Destino>();
        for (var item : escolhas) {
            try {
                resultado.put(item.servico(), resolver(item));
            } catch (ResponseStatusException ex) {
                resultado.put(item.servico(), new Destino("INDISPONIVEL", null));
            }
        }
        return resultado;
    }

    // Uma chave do ambiente só vale para a origem configurada junto dela.
    boolean autorizado(String id, String configurado) {
        var atual = atuais().get(id);
        if (atual == null || "DOCKER".equals(atual.modo())) return true;
        if (atual.base() == null || configurado.isBlank()) return false;
        try {
            return URI.create(atual.base()).resolve("/").equals(URI.create(configurado).resolve("/"));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    String publico(Map<String, Destino> atuais, String id, String padrao, String caminho) {
        var atual = atuais.get(id);
        if (atual == null || "DOCKER".equals(atual.modo())) return padrao;
        if ("EXTERNO".equals(atual.modo())) return atual.base() + caminho;
        if ("LOCAL".equals(atual.modo()))
            return ambiente.getProperty("APP_INSTALACAO_LOCAL_" + id.toUpperCase(Locale.ROOT) + "_PUBLICO", "");
        return "";
    }

    private static ResponseStatusException erro(String mensagem) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }
}
