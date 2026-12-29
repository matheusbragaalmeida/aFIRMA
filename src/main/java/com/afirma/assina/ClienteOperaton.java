package com.afirma.assina;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import okhttp3.MultipartBody;
import java.util.concurrent.TimeUnit;
import okhttp3.Credentials;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
final class ClienteOperaton {
    private final Environment ambiente;
    private final ObjectMapper json;
    private final OkHttpClient http;

    @org.springframework.beans.factory.annotation.Autowired
    ClienteOperaton(Environment ambiente, ObjectMapper json) {
        this(ambiente, json, new OkHttpClient());
    }

    ClienteOperaton(Environment ambiente, ObjectMapper json, OkHttpClient base) {
        this.ambiente = ambiente;
        this.json = json;
        this.http = base.newBuilder().addInterceptor(ProgressoInstalacao.HTTP)
            .callTimeout(10, TimeUnit.SECONDS).retryOnConnectionFailure(false)
            .followRedirects(false).followSslRedirects(false).build();
    }

    private HttpUrl.Builder rota(String caminho) {
        var base = HttpUrl.get(ambiente.getRequiredProperty("OPERATON_URL"));
        if ((!base.isHttps() && !base.toString().equals("http://operaton:8080/engine-rest/"))
                || !base.username().isEmpty() || !base.password().isEmpty()
                || base.query() != null || base.fragment() != null)
            throw new IllegalStateException("Origem do Operaton inválida.");
        return base.newBuilder().addPathSegments(caminho);
    }

    private JsonNode consultar(HttpUrl.Builder url, Map<String,?> dados) throws IOException {
        return consultar(url, dados, null);
    }

    private JsonNode consultar(HttpUrl.Builder url, Map<String,?> dados, RequestBody arquivo) throws IOException {
        String segredo = url.build().host().equals("operaton") && url.build().scheme().equals("http")
                ? ambiente.getProperty("OPERATON_SENHA_LOCAL", ambiente.getProperty("OPERATON_SENHA", ""))
                : ambiente.getRequiredProperty("OPERATON_SENHA");
        if (ambiente.getRequiredProperty("OPERATON_USUARIO").isBlank()
                || segredo.isBlank())
            throw new IOException("Credencial técnica incompleta.");
        var pedido = new Request.Builder().url(url.build()).header("Authorization",
                Credentials.basic(ambiente.getRequiredProperty("OPERATON_USUARIO"),
                        segredo));
        if (arquivo != null) pedido.post(arquivo);
        else if (dados != null) {
            byte[] bytes = json.writeValueAsBytes(dados);
            pedido.post(new RequestBody() {
                public MediaType contentType() { return MediaType.get("application/json"); }
                public boolean isOneShot() { return true; }
                public void writeTo(okio.BufferedSink saida) throws IOException { saida.write(bytes); }
            });
        }
        // O teste do guia usa uma conexão nova, sem repetir comandos do processo.
        var cliente = dados == null && "1".equals(url.build().queryParameter("maxResults"))
                ? http.newBuilder().connectionPool(new okhttp3.ConnectionPool(0, 1, TimeUnit.SECONDS)).build()
                : http;
        try (var resposta = cliente.newCall(pedido.build()).execute()) {
            if (resposta.code() == 204 && dados != null && (url.build().encodedPath().endsWith("/complete")
                    || url.build().encodedPath().endsWith("/message")))
                return json.createObjectNode();
            if (resposta.code() != 200) throw new IOException("Operaton HTTP " + resposta.code());
            return json.readTree(resposta.body().byteStream());
        }
    }

    void definicao(String origem) throws IOException {
        if (origem == null || !(origem + "/engine-rest/").equals(ambiente.getRequiredProperty("OPERATON_URL")))
            throw new IOException("Origem indisponível.");
    }

    void implantar(String origem, UUID id, String modelo) throws IOException {
        definicao(origem);
        String xml = ModeloOperaton.gerar(modelo, id);
        var pacote = new MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("deployment-name", "afirma-" + id)
                .addFormDataPart("enable-duplicate-filtering", "true")
                .addFormDataPart("data", "AssineAi.bpmn", RequestBody.create(xml, MediaType.get("application/xml")))
                .build();
        consultar(rota("deployment/create"), null, pacote);
        verificar(publicada(origem, id), "AssineAi", id);
    }

    String publicada(String origem, java.util.UUID publicacao) throws IOException {
        definicao(origem);
        var lista = consultar(rota("process-definition").addQueryParameter("key", "AssineAi")
                .addQueryParameter("versionTag", publicacao.toString()).addQueryParameter("maxResults", "2"), null);
        if (!lista.isArray() || lista.size() != 1 || lista.get(0).path("id").asString("").isBlank())
            throw new IOException("Definição ausente ou ambígua.");
        return lista.get(0).get("id").asString();
    }

    String tarefa(String instancia, String etapa, UUID pessoa) throws IOException {
        var tarefa = atual(instancia, pessoa);
        if (!etapa.equals(tarefa.etapa())) throw new IOException("Etapa inesperada.");
        return tarefa.id();
    }

    void mensagem(String instancia, String nome) throws IOException {
        consultar(rota("message"), Map.of("processInstanceId", instancia, "messageName", nome));
    }

    boolean terminou(String instancia, String etapa) throws IOException {
        var dados = consultar(rota("history/activity-instance").addQueryParameter("processInstanceId", instancia)
                .addQueryParameter("activityId", etapa), null);
        return dados.isArray() && dados.size() == 1 && dados.get(0).path("endTime").isString()
                && instancia.equals(dados.get(0).path("processInstanceId").asString(""));
    }

    record Envio(String id, String instancia, String pessoa) {}

    java.util.List<Envio> aguardandoEnvio() throws IOException {
        var lista = consultar(rota("task").addQueryParameter("processDefinitionKey", "AssineAi")
                .addQueryParameter("taskDefinitionKey", "Reenviar").addQueryParameter("active", "true"), null);
        if (!lista.isArray()) throw new IOException("Resposta inválida.");
        var tarefas = new java.util.ArrayList<Envio>();
        for (var item : lista) {
            if ("Reenviar".equals(item.path("taskDefinitionKey").asString("")))
                tarefas.add(new Envio(item.path("id").asString(""), item.path("processInstanceId").asString(""),
                        item.path("assignee").asString("")));
        }
        return tarefas;
    }

    record Atividade(String id, String etapa) {}

    Atividade atual(String instancia, UUID pessoa) throws IOException {
        var url = rota("task").addQueryParameter("processInstanceId", instancia).addQueryParameter("maxResults", "2");
        if (pessoa != null) url.addQueryParameter("assignee", pessoa.toString());
        var lista = consultar(url, null);
        if (!lista.isArray() || lista.size() != 1) throw new IOException("Etapa indisponível.");
        var item = lista.get(0);
        if (!instancia.equals(item.path("processInstanceId").asString(""))
                || item.path("suspended").asBoolean(true) || item.path("id").asString("").isBlank()
                || (pessoa != null && !pessoa.toString().equals(item.path("assignee").asString(""))))
            throw new IOException("Tarefa inválida.");
        return new Atividade(item.get("id").asString(), item.path("taskDefinitionKey").asString(""));
    }

    void concluir(String tarefa, Map<String, ?> valores) throws IOException {
        var variaveis = new java.util.HashMap<String, Object>();
        valores.forEach((nome, valor) -> variaveis.put(nome, Map.of("value", valor)));
        consultar(rota("task").addPathSegment(tarefa).addPathSegment("complete"), Map.of("variables", variaveis));
    }

    boolean concluida(String tarefa, String instancia, String resultado) throws IOException {
        var lista = consultar(rota("history/task").addQueryParameter("taskId", tarefa), null);
        if (!lista.isArray() || lista.size() != 1) return false;
        var dado = lista.get(0);
        var valores = consultar(rota("history/variable-instance").addQueryParameter("processInstanceId", instancia)
                .addQueryParameter("variableName", "GRAVADO".equals(resultado) ? "preparacao" : "desfecho"), null);
        if (!valores.isArray() || valores.size() != 1
                || !resultado.equals(valores.get(0).path("value").asString(""))) return false;
        return instancia.equals(dado.path("processInstanceId").asString(""))
                && tarefa.equals(dado.path("id").asString("")) && dado.path("endTime").isString()
                && "completed".equals(dado.path("deleteReason").asString(""));
    }

    void testar(String origem) throws IOException {
        if (!(origem + "/engine-rest/").equals(ambiente.getRequiredProperty("OPERATON_URL")))
            throw new IOException("Destino diferente do autorizado.");
        var definicoes = consultar(rota("process-definition").addQueryParameter("maxResults", "1"), null);
        if (!definicoes.isArray()) throw new IOException("Resposta inválida do motor.");
    }

    void verificar(String definicao, String chave, java.util.UUID publicacao) throws IOException {
        var d = consultar(rota("process-definition").addPathSegment(definicao), null);
        if (!publicacao.toString().equals(d.path("versionTag").asString(""))
                || !definicao.equals(d.path("id").asString("")) || !chave.equals(d.path("key").asString(""))
                || !d.path("suspended").isBoolean() || d.path("suspended").asBoolean())
            throw new IOException("Definição indisponível.");
    }

    String iniciar(String definicao, String chave) throws IOException {
        var resposta = consultar(rota("process-definition").addPathSegment(definicao)
                .addPathSegment("start"), Map.of("businessKey", chave));
        return identificar(resposta, definicao, chave, "definitionId");
    }

    String conferir(String definicao, String chave) throws IOException {
        var itens = consultar(rota("history/process-instance").addQueryParameter("processInstanceBusinessKey", chave)
                .addQueryParameter("maxResults", "2"), null);
        if (!itens.isArray() || itens.size() != 1) throw new IOException("Resultado inconclusivo.");
        return identificar(itens.get(0), definicao, chave, "processDefinitionId");
    }

    private String identificar(JsonNode item, String definicao, String chave, String campo) throws IOException {
        var id = item.path("id").asString("");
        if (id.isBlank() || !chave.equals(item.path("businessKey").asString(""))
                || !definicao.equals(item.path(campo).asString("")))
            throw new IOException("Identidade da execução divergente.");
        return id;
    }
}
