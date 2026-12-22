package com.afirma.assina;

import java.io.IOException;
import java.util.Map;
import okhttp3.FormBody;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.jsoup.Jsoup;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

final class AutenticacaoDestino {
    record Entrada(DestinosInstalacao.Escolha destino, String login, String senha) {}

    static void conferir(Entrada entrada, DestinosInstalacao.Destino destino, ObjectMapper json) {
        String id = entrada.destino().servico();
        String login = entrada.login();
        String senha = entrada.senha();
        if (!destino.exigeVinculo() || !ServicoInstalacao.exigeConta(id)
                || login == null || login.isBlank() || login.length() > 200
                || senha == null || senha.isEmpty() || senha.length() > 1024) throw recusado();
        ProgressoInstalacao.etapa(id, "vinculo", "Confirmando a conta no destino escolhido.");
        var cliente = N8nInstalacao.cliente("LOCAL".equals(destino.modo()));
        String base = destino.base();
        try {
            boolean n8n = "n8n".equals(id);
            if (n8n || "chatwoot".equals(id)) {
                var campos = Map.of(n8n ? "emailOrLdapLoginId" : "email", login, "password", senha);
                var pedido = new Request.Builder().url(base + (n8n ? "/rest/login" : "/auth/sign_in"))
                        .post(RequestBody.create(json.writeValueAsString(campos), MediaType.get("application/json"))).build();
                try (var resposta = cliente.newCall(pedido).execute()) {
                    if (resposta.code() != 200) throw recusado();
                    var conta = json.readTree(resposta.peekBody(131072).bytes()).path("data");
                    if (login.equalsIgnoreCase(conta.path("email").asString(""))
                            && (n8n ? conta.path("isOwner").asBoolean(false)
                                    : !resposta.header("access-token", "").isBlank())) return;
                }
            } else if ("mathesar".equals(id) || "docuseal".equals(id)) {
                boolean mathesar = "mathesar".equals(id);
                String rota = mathesar ? "/auth/login/" : "/sign_in";
                String csrf = mathesar ? "csrfmiddlewaretoken" : "authenticity_token";
                var pagina = new Request.Builder().url(base + rota).build();
                // O formulário remoto não pode escolher outro endereço para receber a senha.
                try (var resposta = cliente.newCall(pagina).execute()) {
                    if (resposta.code() != 200) throw recusado();
                    var doc = Jsoup.parse(resposta.peekBody(524288).string());
                    var token = doc.selectFirst("input[name=" + csrf + "]");
                    if (token == null || token.val().isBlank()) throw recusado();
                    var corpo = new FormBody.Builder().add(csrf, token.val())
                            .add(mathesar ? "username" : "user[email]", login)
                            .add(mathesar ? "password" : "user[password]", senha).build();
                    var pedido = pagina.newBuilder().header("Referer", base + rota)
                            .header("Cookie", cookies(resposta)).post(corpo).build();
                    try (var acesso = cliente.newCall(pedido).execute()) {
                        if (!acesso.isRedirect()) throw recusado();
                        String sessao = cookies(acesso);
                        if (mathesar && sessao.matches(".*\\bsessionid=[^; ]+.*")) return;
                        if (!mathesar && !sessao.isBlank()) {
                            var painel = new Request.Builder().url(base + "/").header("Cookie", sessao).build();
                            try (var inicio = cliente.newCall(painel).execute()) {
                                if (inicio.code() == 200 && Jsoup.parse(inicio.peekBody(524288).string())
                                        .selectFirst("[href$=/sign_out], [action$=/sign_out]") != null) return;
                            }
                        }
                    }
                }
            }
        } catch (IOException | tools.jackson.core.JacksonException | IllegalArgumentException erro) {
            // Nunca devolver a resposta do provedor, cookies ou credenciais ao guia.
        }
        throw recusado();
    }

    private static String cookies(Response resposta) {
        return okhttp3.Cookie.parseAll(resposta.request().url(), resposta.headers()).stream()
                .filter(c -> c.expiresAt() > System.currentTimeMillis()
                        && (!c.secure() || resposta.request().isHttps()))
                .map(c -> c.name() + "=" + c.value()).collect(java.util.stream.Collectors.joining("; "));
    }

    private static ResponseStatusException recusado() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "O serviço não confirmou a conta. Confira o destino e as credenciais ou configure depois.");
    }
}
