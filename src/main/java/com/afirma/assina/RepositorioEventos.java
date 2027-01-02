package com.afirma.assina;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import com.afirma.assina.ServicoEventos.Protegido;
import com.afirma.assina.ServicoEventos.Resultado;

@Repository
class RepositorioEventos {
    private final JdbcTemplate banco;
    private final ObjectMapper json;
    private final TransactionTemplate tentativa;

    RepositorioEventos(JdbcTemplate banco, ObjectMapper json, PlatformTransactionManager gerente) {
        this.banco = banco;
        this.json = json;
        tentativa = new TransactionTemplate(gerente);
        // Um erro SQL na central não pode inutilizar a transação que vai reter o evento.
        tentativa.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
    }

    List<UUID> instancias(UUID assinatura) {
        return banco.queryForList("""
            SELECT "RdnInstanciaId" FROM "RdnInstancias"
            WHERE "TipoNegocio" = 'AssineAi' AND "NegocioId" = ?
            """, UUID.class, assinatura);
    }

    Resultado gravar(Protegido evento) {
        return tentativa.execute(status -> inserir(evento));
    }

    private Resultado inserir(Protegido evento) {
        var c = evento.contexto();
        UUID regra = banco.queryForObject("""
            SELECT i."RdnId" FROM "RdnInstancias" i JOIN "Rdn" r USING ("RdnId")
            WHERE i."RdnInstanciaId" = ? AND r."RdnVersao" > 0
              AND (?::uuid IS NULL OR EXISTS (SELECT 1 FROM "RdnComandos" cmd
                   WHERE cmd."RdnComandoId" = ? AND cmd."RdnInstanciaId" = i."RdnInstanciaId"))
            """, UUID.class, c.instancia(), c.comando(), c.comando());
        int novas = banco.update("""
            INSERT INTO "RdnEventos" ("RdnEventoId","RdnId","RdnInstanciaId","ElementoId","OcorrenciaId",
              "RdnComandoId","EventoCausaId","AtorTipo","AtorId","GlobalId","Origem","OrigemId","TipoEvento",
              "OcorridoEm","ObjetoTipo","ObjetoId","Dados","PoliticaCaptura","PoliticaFalha","HistoricoOrigemId")
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?::jsonb,?::jsonb,?,?) ON CONFLICT DO NOTHING
            """, c.evento(), regra, c.instancia(), c.elemento(), c.ocorrencia(), c.comando(), c.causa(),
                c.atorTipo(), c.atorId(), c.globalId(), c.origem().name(), c.origemId(), c.tipo(),
                OffsetDateTime.ofInstant(c.ocorridoEm(), ZoneOffset.UTC), c.objetoTipo(), c.objetoId(),
                json.writeValueAsString(evento.dados()), json.writeValueAsString(evento.politicas()),
                evento.falha().name(), c.historico());
        if (novas == 0) {
            Boolean mesmo = banco.queryForObject("""
                SELECT EXISTS(SELECT FROM "RdnEventos" WHERE "RdnInstanciaId"=? AND "Origem"=?
                  AND "OrigemId"=? AND "TipoEvento"=? AND "OcorrenciaId"=?
                  AND "RdnEventoId"=? AND "HistoricoOrigemId" IS NOT DISTINCT FROM ?
                  AND "RdnComandoId" IS NOT DISTINCT FROM ? AND "ElementoId" IS NOT DISTINCT FROM ?
                  AND "EventoCausaId" IS NOT DISTINCT FROM ? AND "AtorTipo"=? AND "AtorId" IS NOT DISTINCT FROM ?
                  AND "GlobalId" IS NOT DISTINCT FROM ? AND "ObjetoTipo" IS NOT DISTINCT FROM ?
                  AND "ObjetoId" IS NOT DISTINCT FROM ? AND "Dados"=?::jsonb AND "PoliticaCaptura"=?::jsonb
                  AND "PoliticaFalha"=?)
                """, Boolean.class, c.instancia(), c.origem().name(), c.origemId(), c.tipo(),
                    c.ocorrencia(), c.evento(), c.historico(), c.comando(), c.elemento(), c.causa(), c.atorTipo(),
                    c.atorId(), c.globalId(), c.objetoTipo(), c.objetoId(), json.writeValueAsString(evento.dados()),
                    json.writeValueAsString(evento.politicas()), evento.falha().name());
            if (!Boolean.TRUE.equals(mesmo)) throw new IllegalArgumentException("Identidade do evento em conflito.");
            return Resultado.REPETIDO;
        }
        banco.queryForList("SELECT pg_notify('rdn_eventos', ?)", c.evento().toString());
        return Resultado.REGISTRADO;
    }

    void enfileirar(Protegido evento) {
        var c = evento.contexto();
        String conteudo = json.writeValueAsString(evento);
        int novas = banco.update("""
            INSERT INTO "RdnEventosPendentes" ("RdnEventoId","RdnInstanciaId","Origem","OrigemId","Evento")
            VALUES (?,?,?,?,?::jsonb) ON CONFLICT DO NOTHING
            """, c.evento(), c.instancia(), c.origem().name(), c.origemId(), conteudo);
        if (novas == 0 && !Boolean.TRUE.equals(banco.queryForObject("""
            SELECT EXISTS(SELECT FROM "RdnEventosPendentes" WHERE "RdnEventoId"=? AND "Evento"=?::jsonb)
            """, Boolean.class, c.evento(), conteudo)))
            throw new IllegalStateException("Retenção do evento não confirmada.");
    }

    boolean reentregar() {
        return Boolean.TRUE.equals(tentativa.execute(status -> {
            var itens = banco.queryForList("""
                SELECT "RdnEventoId","Evento"::text AS conteudo FROM "RdnEventosPendentes"
                WHERE ("Estado"='PENDENTE' AND "ProximaTentativaEm" <= now())
                   OR ("Estado"='PROCESSANDO' AND "ReservadoAte" <= now())
                ORDER BY "ProximaTentativaEm" LIMIT 1 FOR UPDATE SKIP LOCKED
                """);
            if (itens.isEmpty()) return false;
            var item = itens.getFirst();
            var id = (UUID) item.get("RdnEventoId");
            try {
                var evento = json.readValue((String) item.get("conteudo"), Protegido.class);
                if (!id.equals(evento.contexto().evento())) throw new IllegalArgumentException();
                gravar(evento);
            } catch (RuntimeException erro) {
                banco.update("""
                    UPDATE "RdnEventosPendentes" SET "Tentativas"="Tentativas"+1,
                      "UltimaTentativaEm"=now(), "ProximaTentativaEm"=now()+interval '30 seconds',
                      "Estado"=CASE WHEN "Tentativas">=9 THEN 'FALHA' ELSE 'PENDENTE' END,
                      "ReservadoPor"=NULL, "ReservadoAte"=NULL, "CodigoErro"='REENTREGA_NAO_CONFIRMADA'
                    WHERE "RdnEventoId"=?
                    """, id);
                return true;
            }
            banco.update("DELETE FROM \"RdnEventosPendentes\" WHERE \"RdnEventoId\"=?", id);
            return true;
        }));
    }
}
