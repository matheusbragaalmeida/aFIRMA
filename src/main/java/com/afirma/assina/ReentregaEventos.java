package com.afirma.assina;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
final class ReentregaEventos {
    private final RepositorioEventos eventos;
    private final ScheduledExecutorService agenda = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("reentrega-eventos").factory());

    ReentregaEventos(RepositorioEventos eventos) {
        this.eventos = eventos;
    }

    @PostConstruct
    void iniciar() {
        agenda.scheduleWithFixedDelay(this::executar, 15, 5, TimeUnit.SECONDS);
    }

    void executar() {
        try {
            for (int i = 0; i < 100; i++) {
                if (!eventos.reentregar()) break;
            }
        } catch (RuntimeException falha) {
            System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                    "Fila de eventos indisponível. Nova tentativa no próximo ciclo.");
        }
    }

    @PreDestroy
    void encerrar() {
        agenda.shutdownNow();
    }
}
