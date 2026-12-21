package com.afirma.assina;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.io.BufferedReader;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Component
final class ControleServicosLocais {
    private final String canal;
    private final ObjectMapper json;

    ControleServicosLocais(@Value("${APP_CANAL_SERVICOS:}") String canal, ObjectMapper json) {
        this.canal = canal;
        this.json = json;
    }

    String estado() {
        if (canal.isBlank()) return "";
        try {
            return consultar(Map.of("acao", "estado"));
        } catch (ResponseStatusException erro) {
            return "";
        }
    }

    void executar(Map<String, String> pedido) {
        if (!"OK".equals(consultar(pedido))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "senha".equals(pedido.get("acao"))
                    ? "Confira a nova senha e a autorização local para recuperar o Mathesar."
                    : "Não foi possível concluir a limpeza. Confira o serviço no Docker antes de tentar novamente.");
        }
    }

    private String consultar(Map<String, String> pedido) {
        if (!canal.isBlank()) {
            try (var socket = SocketChannel.open(StandardProtocolFamily.UNIX)) {
                socket.connect(UnixDomainSocketAddress.of(canal));
                var mensagem = StandardCharsets.UTF_8.encode(json.writeValueAsString(pedido) + "\n");
                while (mensagem.hasRemaining()) socket.write(mensagem);
                socket.shutdownOutput();
                var leitor = new BufferedReader(Channels.newReader(socket, StandardCharsets.UTF_8));
                String id = pedido.get("servico");
                for (String linha; (linha = leitor.readLine()) != null;) {
                    if (id == null) return linha;
                    switch (linha) {
                        case "PARANDO" -> ProgressoInstalacao.etapa(id, "parada", "Parando o serviço.");
                        case "EXCLUINDO" -> ProgressoInstalacao.etapa(id, "limpeza", "Removendo os dados locais.");
                        case "EXCLUIDO" -> ProgressoInstalacao.emitir(id, "limpeza", "concluido", "Dados locais excluídos.");
                        case "INICIANDO" -> ProgressoInstalacao.etapa(id, "reinicio", "Recriando o contêiner.");
                        case "INICIADO" -> ProgressoInstalacao.emitir(id, "reinicio", "concluido", "Contêiner iniciado.");
                        default -> { return linha; }
                    }
                }
            } catch (IOException erro) {
                // Não incluir dados do pedido no erro público.
            }
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Controle local indisponível.");
    }
}
