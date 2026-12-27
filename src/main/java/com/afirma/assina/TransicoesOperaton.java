package com.afirma.assina;

import java.io.IOException;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
class TransicoesOperaton {
    private final JdbcTemplate banco;
    private final ClienteOperaton cliente;
    private final DestinosInstalacao destinos;

    TransicoesOperaton(JdbcTemplate banco, ClienteOperaton cliente, DestinosInstalacao destinos) {
        this.banco = banco;
        this.cliente = cliente;
        this.destinos = destinos;
    }

    private record Vinculo(UUID id, String externa, String definicao, UUID publicacao) {}
    private record Comando(UUID id, String tarefa, String instancia, String resultado, String estado) {}

    private void validarOrigem() throws IOException {
        var destino = destinos.atuais().get("operaton");
        if (destino == null) throw new IOException("Operaton não configurado.");
        cliente.definicao(destino.base());
    }

    // O comando só fica visível ao expedidor quando a gravação do negócio confirma.
    @Transactional(propagation = Propagation.MANDATORY)
    void registrar(UUID envelope, String etapa, String resultado) {
        var linhas = banco.query("""
            SELECT "RdnInstanciaId", "InstanciaExternaId", "DefinicaoId", "RdnId"
            FROM "RdnInstancias" WHERE "NegocioId" = ? AND "TipoNegocio" = 'AssineAi'
              AND "Estado" = 'INICIADA' AND NOT EXISTS (
                SELECT 1 FROM "RdnComandos" c WHERE c."RdnInstanciaId"="RdnInstancias"."RdnInstanciaId"
                  AND c."Estado" <> 'CONFIRMADO') FOR UPDATE
            """, (r, n) -> new Vinculo(r.getObject(1, UUID.class), r.getString(2), r.getString(3),
                    r.getObject(4, UUID.class)), envelope);
        try {
            if (linhas.size() != 1) throw new IOException("Vínculo indisponível.");
            var v = linhas.getFirst();
            validarOrigem();
            cliente.verificar(v.definicao(), "assinatura", v.publicacao());
            String tarefa = cliente.tarefa(v.externa(), etapa);
            if (resultado == null) return;
            var chave = UUID.nameUUIDFromBytes(("tarefa:" + tarefa).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            int gravados = banco.update("""
                INSERT INTO "RdnComandos" ("RdnComandoId","RdnInstanciaId","Tipo","ChaveIdempotencia",
                    "Estado","CriadoEm","Resultado")
                VALUES (?, ?, ?, ?, 'PRONTO', now(), jsonb_build_object('tarefa', CAST(? AS text)))
                ON CONFLICT ("ChaveIdempotencia") DO NOTHING
                """, UUID.randomUUID(), v.id(), resultado, chave, tarefa);
            if (gravados != 1) throw new IOException("Tarefa em conferência.");
        } catch (IOException | RuntimeException falha) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A tarefa não está disponível. Confira a instância no Operaton.");
        }
    }

    void processar() {
        var comandos = banco.query("""
            SELECT c."RdnComandoId", c."Resultado"->>'tarefa', i."InstanciaExternaId", c."Tipo", c."Estado"
            FROM "RdnComandos" c JOIN "RdnInstancias" i USING ("RdnInstanciaId")
            WHERE c."Tipo" IN ('GRAVADO','FINALIZADO','RECUSADO') AND
              (c."Estado" = 'PRONTO' OR (c."Estado" IN ('INCERTO','ENVIANDO')
                AND c."CriadoEm" < now() - interval '30 seconds'))
            ORDER BY c."Estado" = 'PRONTO' DESC, c."CriadoEm"
            """, (r, n) -> new Comando(r.getObject(1, UUID.class), r.getString(2),
                    r.getString(3), r.getString(4), r.getString(5)));
        for (var c : comandos) {
            boolean novo = "PRONTO".equals(c.estado());
            try {
                validarOrigem();
                if (novo) {
                    int obtidos = banco.update("""
                        UPDATE "RdnComandos" SET "Estado"='ENVIANDO'
                        WHERE "RdnComandoId"=? AND "Estado"='PRONTO'
                        """, c.id());
                    if (obtidos == 0) continue;
                    cliente.concluir(c.tarefa(), c.resultado());
                } else if (!cliente.concluida(c.tarefa(), c.instancia(), c.resultado())) continue;
                banco.update("""
                    WITH confirmado AS (
                        UPDATE "RdnComandos" SET "Estado"='CONFIRMADO',"Erro"=NULL,
                            "ReconciliadoEm"=CASE WHEN ? THEN now() END
                        WHERE "RdnComandoId"=? AND "Estado" IN ('ENVIANDO','INCERTO')
                        RETURNING "RdnInstanciaId","Tipo"
                    )
                    UPDATE "RdnInstancias" i SET "AtualizadaEm"=now(),
                        "Estado"=CASE WHEN c."Tipo"='GRAVADO' THEN 'INICIADA' ELSE c."Tipo" END
                    FROM confirmado c WHERE i."RdnInstanciaId"=c."RdnInstanciaId"
                    """, !novo, c.id());
            } catch (IOException | RuntimeException falha) {
                banco.update("""
                    UPDATE "RdnComandos" SET "Estado"='INCERTO',"Erro"='Confira o histórico da tarefa'
                    WHERE "RdnComandoId"=? AND "Estado"='ENVIANDO'
                    """, c.id());
            }
        }
    }
}
