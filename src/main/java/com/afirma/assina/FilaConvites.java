package com.afirma.assina;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class FilaConvites {
    private final RepositorioEntregas fila;
    private final ServicoPedidosAssinatura protecao;
    private final SegredosAssinatura segredos;
    private final Optional<CanalConvite> canal;
    private final java.util.concurrent.ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(
            Thread.ofVirtual().name("convites-assineai").factory());

    FilaConvites(RepositorioEntregas fila, ServicoPedidosAssinatura protecao, SegredosAssinatura segredos,
            Optional<CanalConvite> canal) {
        this.fila = fila;
        this.protecao = protecao;
        this.segredos = segredos;
        this.canal = canal;
    }

    String impedimento() {
        if (!segredos.configurado()) return "Configure a proteção dos convites antes de enviar por e-mail.";
        return canal.map(CanalConvite::impedimento).orElse("Envio por e-mail indisponível nesta instalação.");
    }

    private String contexto(UUID pessoa, String email) {
        return "convite-email/" + pessoa + "/" + email;
    }

    void solicitar(UUID assinatura, UUID pessoa, String email, String chave) {
        if (!impedimento().isEmpty()) throw new IllegalStateException("Canal indisponível");
        String versao = segredos.identificadorChave();
        byte[] nome = versao.getBytes(StandardCharsets.US_ASCII);
        byte[] dados = protecao.cifrar(true, versao, contexto(pessoa, email), chave.getBytes(StandardCharsets.US_ASCII));
        fila.incluir(assinatura, pessoa, ByteBuffer.allocate(1 + nome.length + dados.length)
                .put((byte) nome.length).put(nome).put(dados).array());
    }

    @EventListener(ApplicationReadyEvent.class)
    void iniciar() {
        if (canal.isEmpty()) return;
        executor.scheduleWithFixedDelay(() -> {
            try {
                for (int i = 0; i < 20 && !executor.isShutdown(); i++) if (!processar()) break;
            } catch (RuntimeException falha) {
                org.slf4j.LoggerFactory.getLogger(FilaConvites.class).warn("Falha ao consultar ou atualizar a fila de convites.");
            }
        }, 1, 5, TimeUnit.SECONDS);
    }

    @jakarta.annotation.PreDestroy
    void parar() { executor.shutdownNow(); }

    boolean processar() {
        if (!impedimento().isEmpty()) return false;
        var item = fila.reservar();
        if (item == null) return false;
        String chave;
        try {
            var buffer = ByteBuffer.wrap(item.conteudo());
            byte[] nome = new byte[Byte.toUnsignedInt(buffer.get())];
            buffer.get(nome);
            byte[] dados = new byte[buffer.remaining()];
            buffer.get(dados);
            chave = new String(protecao.cifrar(false, new String(nome, StandardCharsets.US_ASCII),
                    contexto(item.pessoa(), item.email()), dados), StandardCharsets.US_ASCII);
        } catch (RuntimeException erro) {
            fila.terminar(item, "FALHOU");
            return true;
        }
        if (!fila.iniciar(item, SegredosAssinatura.resumo(chave))) {
            fila.terminar(item, "CANCELADA");
            return true;
        }
        String estado;
        try {
            canal.orElseThrow().enviar(item.email(), chave);
            estado = "ACEITA";
        } catch (CanalConvite.Recusa erro) {
            estado = erro.temporaria && item.tentativas() < 2 ? "PENDENTE" : "FALHOU";
        } catch (RuntimeException falha) {
            estado = "INCERTA";
        }
        fila.terminar(item, estado);
        return true;
    }
}
