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

    HistoricoAssineAi(JdbcTemplate banco, ObjectMapper json) {
        this.banco = banco;
        this.json = json;
    }

    void registrar(UUID assinatura, UUID signatario, String acao, String estado, String autor,
            Map<String, ?> detalhes) {
        registrar(assinatura, signatario, acao, estado, autor, null, null, detalhes);
    }

    void registrar(UUID assinatura, UUID signatario, String acao, String estado, String autor,
            String ip, String dispositivo, Map<String, ?> detalhes) {
        banco.update("""
            INSERT INTO "AssineAiHistoricos" ("HistoricoId", "AssineAiId", "SignatarioId", "HistoricoAcao",
                "HistoricoStatus", "HistoricoOcorridoEm", "HistoricoIp", "HistoricoDispositivo",
                "HistoricoAutor", "HistoricoDados")
            VALUES (?, ?, ?, ?, ?, clock_timestamp(), CAST(? AS inet), ?, ?, CAST(? AS jsonb))
            """, UUID.randomUUID(), assinatura, signatario, acao, estado, ip, dispositivo, autor,
                detalhes == null ? null : json.writeValueAsString(detalhes));
    }
}
