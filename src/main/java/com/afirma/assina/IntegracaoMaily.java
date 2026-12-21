package com.afirma.assina;

import java.io.IOException;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class IntegracaoMaily {
  private final String endereco;
  private final ObjectMapper json;
  private final DestinosInstalacao destinos;

  IntegracaoMaily(@Value("${APP_MAILY_URL_INTERNA:}") String endereco, ObjectMapper json, DestinosInstalacao destinos) {
    this.destinos = destinos;
    this.endereco = endereco.replaceAll("/+$", "");
    this.json = json;
  }

  String renderizar(JsonNode documento, String htmlLocal) {
    var atual = destinos.atuais().get("maily");
    String base = atual == null ? endereco : atual.base();
    if (base == null || base.isBlank() || documento == null || documento.isNull()) return htmlLocal;
    var cliente = N8nInstalacao.cliente(atual == null || !"EXTERNO".equals(atual.modo()));
    var dados = Map.of("content", documento.toString());
    var pedido = new Request.Builder().url(base + "/api/v1/emails/preview")
        .post(RequestBody.create(json.writeValueAsString(dados), MediaType.get("application/json"))).build();
    try (var resposta = cliente.newCall(pedido).execute()) {
      if (resposta.code() != 200) throw indisponivel();
      var html = json.readTree(resposta.body().string()).path("html");
      if (!html.isTextual() || html.asText().isBlank()) throw indisponivel();
      return html.asText();
    } catch (IOException | tools.jackson.core.JacksonException erro) {
      throw indisponivel();
    }
  }

  private static ResponseStatusException indisponivel() {
    return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O Maily não conseguiu renderizar a prévia.");
  }
}
