package com.afirma.assina;

import java.io.IOException;
import java.net.Proxy;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import okhttp3.Dns;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
final class N8nInstalacao {
    private final boolean local;
    private final ObjectMapper json;

    N8nInstalacao(@Value("${app.n8n.local:false}") boolean local, ObjectMapper json) {
        this.local = local;
        this.json = json;
    }

    record Escolha(String modo, String endereco, Boolean confirmado) {}

    ContasServicosInstalacao.Resultado verificar(Escolha escolha) {
        if (escolha == null || "DEPOIS".equals(escolha.modo()))
            return new ContasServicosInstalacao.Resultado("DISPENSADO", null, null);
        boolean interno = "LOCAL".equals(escolha.modo());
        if (interno && !local) throw erro("Ative o complemento local do n8n ou escolha configurar depois.");
        if (!interno && !"EXTERNO".equals(escolha.modo())) throw erro("Escolha o modo de conexão do n8n.");
        if (!interno && !Boolean.TRUE.equals(escolha.confirmado())) throw erro("Confirme o domínio antes de testar.");
        String base = interno ? "http://n8n:5678" : origem(escolha.endereco());
        var cliente = cliente(interno);
        var pedido = new Request.Builder().url(base + "/healthz/readiness").build();
        try (var resposta = cliente.newCall(pedido).execute()) {
            if (resposta.code() == 200 && "ok".equals(json.readTree(resposta.peekBody(1024).bytes())
                    .path("status").asString("")))
                return new ContasServicosInstalacao.Resultado("PRONTO", interno ? "LOCAL" : base, null);
        } catch (IOException | tools.jackson.core.JacksonException ignorada) {
            // Não expor dados da requisição ou o conteúdo retornado.
        }
        throw erro("Não foi possível confirmar a conexão com o n8n. Confira o serviço e tente novamente.");
    }

    // Só o complemento Docker pode receber a senha padrão. Nunca usar a URL do formulário.
    ContasServicosInstalacao.Resultado configurarProprietario(ServicoInstalacao.Cadastro cadastro, String senha, boolean apenasLogin) {
        if (!local) return ContasServicosInstalacao.bloqueado("Ative o complemento Docker do n8n.");
        var http = cliente(true);
        String base = "http://n8n:5678/rest/";
        try {
            boolean criar;
            var consulta = new Request.Builder().url(base + "settings").build();
            try (var resposta = http.newCall(consulta).execute()) {
                if (!resposta.isSuccessful()) throw new IOException();
                var inicial = json.readTree(resposta.peekBody(262144).bytes()).path("data")
                        .path("userManagement").path("showSetupOnFirstLoad");
                if (!inicial.isBoolean()) throw new IOException();
                criar = inicial.asBoolean();
                if (criar && apenasLogin)
                    return ContasServicosInstalacao.bloqueado("O n8n ainda não tem proprietário. Volte a Senha para criar a conta.");
            }
            ProgressoInstalacao.etapa("n8n", criar ? "criacao" : "login",
                    criar ? "Criando o proprietário." : "Conferindo o acesso do proprietário.");
            var campos = criar
                    ? Map.of("email", cadastro.email(), "firstName", cadastro.nome(),
                            "lastName", cadastro.sobrenome(), "password", senha)
                    : Map.of("emailOrLdapLoginId", cadastro.email(), "password", senha);
            var pedido = new Request.Builder().url(base + (criar ? "owner/setup" : "login"))
                    .post(RequestBody.create(json.writeValueAsString(campos), MediaType.get("application/json")))
                    .build();
            try (var resposta = http.newCall(pedido).execute()) {
                if (resposta.isSuccessful()) {
                    var conta = json.readTree(resposta.peekBody(65536).bytes()).path("data");
                    if (cadastro.email().equalsIgnoreCase(conta.path("email").asString(""))
                            && conta.path("isOwner").asBoolean(false))
                        return new ContasServicosInstalacao.Resultado("PRONTO", cadastro.email(), null);
                }
                return ContasServicosInstalacao.bloqueado(criar
                        ? "O n8n não confirmou a criação do proprietário. Confira os dados e tente novamente."
                        : "O n8n já tem proprietário. Confira o e-mail e a senha e use Vincular conta.");
            }
        } catch (IOException | tools.jackson.core.JacksonException erro) {
            return ContasServicosInstalacao.bloqueado("Não foi possível confirmar o proprietário do n8n. Tente novamente.");
        }
    }

    static OkHttpClient cliente(boolean interno) {
        var cliente = new OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
                .addInterceptor(ProgressoInstalacao.HTTP)
                .followRedirects(false).callTimeout(Duration.ofSeconds(6));
        // Filtrar os endereços usados pela própria conexão, sem segunda resolução.
        if (!interno) cliente.dns(host -> {
            var ips = Dns.SYSTEM.lookup(host);
            for (var ip : ips) {
                if (!ColetaDadosAssinatura.publico(ip.getHostAddress())
                        || (ip.getAddress().length == 16 && (ip.getAddress()[0] & 0xe0) != 0x20))
                    throw new UnknownHostException();
            }
            return ips;
        });
        return cliente.build();
    }

    static String origem(String valor) {
        try {
            URI uri = URI.create(valor == null ? "" : valor.strip());
            String host = uri.getHost();
            if ("https".equalsIgnoreCase(uri.getScheme()) && host != null && host.length() <= 253
                    && host.matches("[a-zA-Z0-9.-]+[.][a-zA-Z]{2,}")
                    && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null
                    && (uri.getRawPath().isEmpty() || uri.getRawPath().equals("/"))
                    && !uri.getRawAuthority().endsWith(":") && uri.getPort() != 0 && uri.getPort() <= 65535)
                return "https://" + uri.getRawAuthority();
        } catch (IllegalArgumentException ignorada) {
            // Usar a mesma orientação para qualquer entrada inválida.
        }
        throw erro("Informe o domínio HTTPS público, sem caminho, parâmetros ou credenciais.");
    }

    private static ResponseStatusException erro(String mensagem) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }
}
