package com.afirma.assina;

import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
class HistoricoAssineAi {
    private final JdbcTemplate banco;
    private final ObjectMapper json;

    private final ServicoEventos eventos;

    HistoricoAssineAi(JdbcTemplate banco, ObjectMapper json, ServicoEventos eventos) {
        this.eventos = eventos;
        this.banco = banco;
        this.json = json;
    }

    @org.springframework.transaction.annotation.Transactional
    void registrar(UUID assinatura, UUID signatario, String acao, String estado, String autor,
            Map<String, ?> detalhes) {
        registrar(assinatura, signatario, acao, estado, autor, null, null, detalhes);
    }

    @org.springframework.transaction.annotation.Transactional
    void registrar(UUID assinatura, UUID signatario, String acao, String estado, String autor,
            String ip, String dispositivo, Map<String, ?> detalhes) {
        UUID id = UUID.randomUUID();
        var instante = banco.queryForObject("""
            INSERT INTO "AssineAiHistoricos" ("HistoricoId", "AssineAiId", "SignatarioId", "HistoricoAcao",
                "HistoricoStatus", "HistoricoOcorridoEm", "HistoricoIp", "HistoricoDispositivo",
                "HistoricoAutor", "HistoricoDados")
            VALUES (?, ?, ?, ?, ?, clock_timestamp(), CAST(? AS inet), ?, ?, CAST(? AS jsonb))
            RETURNING "HistoricoOcorridoEm"
            """, java.time.OffsetDateTime.class, id, assinatura, signatario, acao, estado, ip, dispositivo, autor,
                detalhes == null ? null : json.writeValueAsString(detalhes));
        eventos.assinatura(id, assinatura, signatario, acao, instante.toInstant(), estado, autor != null);
    }
}
