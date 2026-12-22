package com.afirma.assina;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class RepositorioEntregas {
    private final JdbcTemplate banco;
    private final HistoricoAssineAi historico;

    RepositorioEntregas(JdbcTemplate banco, HistoricoAssineAi historico) {
        this.banco = banco;
        this.historico = historico;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void incluir(UUID assinatura, UUID pessoa, byte[] protegido) {
        banco.update("""
            INSERT INTO "AssineAiEntregas" ("EntregaId","SignatarioId","EntregaCanal","EntregaEstado",
                "EntregaConviteCifrado","EntregaCriadaEm","EntregaAtualizadaEm")
            VALUES (?,?,'EMAIL','PENDENTE',?,now(),now())
            """, UUID.randomUUID(), pessoa, protegido);
        historico.registrar(assinatura, pessoa, "ENVIO_SOLICITADO", "PENDENTE", "AssineAi", null);
    }

    record Item(UUID id, UUID assinatura, UUID pessoa, UUID reserva, String email, byte[] conteudo,
            int tentativas, boolean incerta, boolean autorizada) {}

    private static final String AUTORIZADA = """
        s."SignatarioStatus"='PENDENTE' AND s."SignatarioAssinadoEm" IS NULL AND s."SignatarioRecusadoEm" IS NULL
        AND s."SignatarioUltimoAcessoEm" IS NULL AND s."SignatarioAutenticadoEm" IS NULL
        AND s."SignatarioConviteExpiraEm">now() AND 'email'=ANY(s."SignatarioFormasNotificacao")
        AND a."AssineAiFinalizadaEm" IS NULL AND a."AssineAiCanceladaEm" IS NULL
        AND a."AssineAiExcluidaEm" IS NULL AND a."AssineAiExpiraEm">now()
        """;

    @Transactional
    Item reservar() {
        UUID reserva = UUID.randomUUID();
        var itens = banco.query("""
            SELECT e."EntregaId", a."AssineAiId", s."SignatarioId", s."SignatarioEmail",
                e."EntregaConviteCifrado", e."EntregaTentativas", e."EntregaEstado"='ENVIANDO',
            """ + AUTORIZADA + """
            FROM "AssineAiEntregas" e JOIN "AssineAiSignatarios" s USING ("SignatarioId")
            JOIN "AssineAi" a USING ("AssineAiId")
            WHERE (e."EntregaEstado"='PENDENTE' AND coalesce(e."EntregaProximaTentativaEm",now())<=now())
               OR (e."EntregaEstado" IN ('RESERVADA','ENVIANDO') AND e."EntregaReservaAte"<=now())
            ORDER BY e."EntregaCriadaEm" LIMIT 1 FOR UPDATE OF e SKIP LOCKED
            """, (rs, i) -> new Item(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getObject(3, UUID.class), reserva, rs.getString(4), rs.getBytes(5), rs.getInt(6),
                rs.getBoolean(7), rs.getBoolean(8)));
        if (itens.isEmpty()) return null;
        var item = itens.getFirst();
        banco.update("""
            UPDATE "AssineAiEntregas" SET "EntregaReserva"=?, "EntregaReservaAte"=now()+interval '2 minutes',
                "EntregaAtualizadaEm"=now(), "EntregaProximaTentativaEm"=NULL,
                "EntregaEstado"=CASE WHEN "EntregaEstado"='ENVIANDO' THEN 'ENVIANDO' ELSE 'RESERVADA' END
            WHERE "EntregaId"=?
            """, reserva, item.id());
        if (item.incerta() || !item.autorizada()) {
            terminar(item, item.incerta() ? "INCERTA" : "CANCELADA");
            return null;
        }
        return item;
    }

    @Transactional
    boolean iniciar(Item item, String resumo) {
        int linhas = banco.update("""
            UPDATE "AssineAiEntregas" e SET "EntregaEstado"='ENVIANDO', "EntregaTentativas"="EntregaTentativas"+1,
                "EntregaAtualizadaEm"=now(), "EntregaReservaAte"=now()+interval '2 minutes'
            FROM "AssineAiSignatarios" s JOIN "AssineAi" a USING ("AssineAiId")
            WHERE e."SignatarioId"=s."SignatarioId" AND e."EntregaId"=? AND e."EntregaReserva"=?
              AND e."EntregaEstado"='RESERVADA' AND e."EntregaReservaAte">now()
              AND s."SignatarioEmail"=? AND s."SignatarioResumoConvite"=? AND
            """ + AUTORIZADA, item.id(), item.reserva(), item.email(), resumo);
        if (linhas == 1) historico.registrar(item.assinatura(), item.pessoa(), "ENVIO_INICIADO", "ENVIANDO", "AssineAi", null);
        return linhas == 1;
    }

    @Transactional
    void terminar(Item item, String estado) {
        int linhas = banco.update("""
            UPDATE "AssineAiEntregas" SET "EntregaEstado"=?, "EntregaAtualizadaEm"=now(),
                "EntregaReserva"=NULL,"EntregaReservaAte"=NULL,
                "EntregaAceitaEm"=CASE WHEN ?='ACEITA' THEN now() END,
                "EntregaProximaTentativaEm"=CASE WHEN ?='PENDENTE' THEN now()+interval '1 minute'*(1+"EntregaTentativas") END,
                "EntregaConviteCifrado"=CASE WHEN ?='PENDENTE' THEN "EntregaConviteCifrado" END
            WHERE "EntregaId"=? AND "EntregaReserva"=? AND "EntregaEstado" IN ('ENVIANDO','RESERVADA')
            """, estado, estado, estado, estado, item.id(), item.reserva());
        if (linhas == 1) historico.registrar(item.assinatura(), item.pessoa(), "ENVIO_" + estado, estado, "AssineAi", null);
    }
}
