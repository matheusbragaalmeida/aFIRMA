package com.afirma.assina;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
final class MonitorOperaton {
    private final ClienteOperaton cliente;
    private final TransicoesOperaton transicoes;
    private final DestinosInstalacao destinos;
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<ExecucaoOperaton> execucao;
    private final AtomicBoolean alerta = new AtomicBoolean();
    private final java.util.concurrent.ScheduledExecutorService agenda =
            Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("saude-operaton").factory());

    MonitorOperaton(ClienteOperaton cliente, DestinosInstalacao destinos, TransicoesOperaton transicoes) {
        this.transicoes = transicoes;
        this.cliente = cliente;
        this.destinos = destinos;
    }

    boolean indisponivel() { return alerta.get(); }

    @PostConstruct
    void ativar() {
        agenda.scheduleWithFixedDelay(() -> {
            conferir();
            if (alerta.get()) return;
            try {
                execucao.getObject().conferirPendentes();
                transicoes.conferirPrazos();
                transicoes.conferirEntregas();
            } catch (IOException | RuntimeException falha) {
                LoggerFactory.getLogger(getClass()).warn("Conferência de instâncias interrompida.");
            }
        }, 30, 60, TimeUnit.SECONDS);
        agenda.scheduleWithFixedDelay(() -> {
            try {
                transicoes.processar();
            } catch (RuntimeException falha) {
                LoggerFactory.getLogger(getClass()).warn("Não foi possível consultar os comandos do Operaton.");
            }
        }, 2, 3, TimeUnit.SECONDS);
    }

    @PreDestroy
    void encerrar() {
        agenda.shutdownNow();
    }

    void conferir() {
        try {
            var destino = destinos.atuais().get("operaton");
            if (destino == null || "DEPOIS".equals(destino.modo())) {
                alerta.set(false);
                return;
            }
            cliente.testar(destino.base());
            if (alerta.getAndSet(false))
                LoggerFactory.getLogger(getClass()).info("Operaton acessível. Comandos pendentes exigem conferência.");
        } catch (IOException | RuntimeException falha) {
            if (!alerta.getAndSet(true))
                LoggerFactory.getLogger(getClass()).warn("Operaton indisponível. Confira a origem e a credencial técnica.");
        }
    }
}
