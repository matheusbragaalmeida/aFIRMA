package com.afirma.assina;

import java.io.IOException;
import java.util.Map;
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

    private final ServicoEventos eventos;

    TransicoesOperaton(JdbcTemplate banco, ClienteOperaton cliente, DestinosInstalacao destinos, ServicoEventos eventos) {
        this.eventos = eventos;
        this.banco = banco;
        this.cliente = cliente;
        this.destinos = destinos;
    }

    private record Vinculo(UUID id, String externa, String definicao, UUID publicacao) {}
    private record Comando(UUID id, String tarefa, String instancia, String resultado, String estado,
                           UUID pessoa, UUID envelope, boolean leitura) {}

    private void validarOrigem() throws IOException {
        var destino = destinos.atuais().get("operaton");
        if (destino == null) throw new IOException("Operaton não configurado.");
        cliente.definicao(destino.base());
    }

    private Vinculo vinculo(UUID envelope) throws IOException {
        var linhas = banco.query("""
            SELECT "RdnInstanciaId", "InstanciaExternaId", "DefinicaoId", "RdnId"
            FROM "RdnInstancias" WHERE "NegocioId" = ? AND "TipoNegocio" = 'AssineAi'
              AND "Estado" = 'INICIADA' AND NOT EXISTS (
                SELECT 1 FROM "RdnComandos" c WHERE c."RdnInstanciaId"="RdnInstancias"."RdnInstanciaId"
                  AND c."Estado" <> 'CONFIRMADO') FOR UPDATE
            """, (r, n) -> new Vinculo(r.getObject(1, UUID.class), r.getString(2), r.getString(3),
                    r.getObject(4, UUID.class)), envelope);
        if (linhas.size() != 1) throw new IOException("Vínculo indisponível.");
        var v = linhas.getFirst();
        validarOrigem();
        cliente.verificar(v.definicao(), "AssineAi", v.publicacao());
        return v;
    }

    @Transactional
    void acesso(UUID envelope, UUID pessoa, boolean autenticado) {
        try {
            var externa = vinculo(envelope).externa();
            var tarefa = cliente.atual(externa, pessoa);
            if ("Reenviar".equals(tarefa.etapa())) {
                // O acesso com o link individual também comprova que o convite está disponível.
                cliente.concluir(tarefa.id(), Map.of("disponiveis", pessoa.toString()));
                tarefa = cliente.atual(externa, pessoa);
            }
            if ("Ler".equals(tarefa.etapa())) return;
            if ("Acessar".equals(tarefa.etapa())) {
                cliente.concluir(tarefa.id(), Map.of("codigoEnviado", true));
                if (!autenticado) return;
                tarefa = cliente.atual(externa, pessoa);
            }
            if (!"Informar".equals(tarefa.etapa())) throw new IOException("Etapa inválida.");
            if (autenticado) cliente.concluir(tarefa.id(), Map.of("codigoValido", true));
        } catch (IOException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Confira o convite no Operaton.");
        }
    }

    // A tarefa de assinatura só avança após a confirmação da transação do PDF.
    @Transactional(propagation = Propagation.MANDATORY)
    void registrar(UUID envelope, String etapa, String resultado, UUID pessoa) {
        try {
            var v = vinculo(envelope);
            String tarefa = "CANCELADO".equals(resultado) ? "cancelar:" + v.id() : cliente.tarefa(v.externa(), etapa, pessoa);
            if (resultado == null) return;
            var chave = UUID.nameUUIDFromBytes(("tarefa:" + tarefa).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            UUID comando = UUID.randomUUID();
            int gravados = banco.update("""
                INSERT INTO "RdnComandos" ("RdnComandoId","RdnInstanciaId","Tipo","ChaveIdempotencia",
                    "Estado","CriadoEm","Resultado")
                VALUES (?, ?, ?, ?, 'PRONTO', now(), jsonb_build_object('tarefa', CAST(? AS text),
                    'pessoa', CAST(? AS uuid), 'leitura', CAST(? AS boolean)))
                ON CONFLICT ("ChaveIdempotencia") DO NOTHING
                """, comando, v.id(), resultado, chave, tarefa, pessoa, "Ler".equals(etapa));
            if (gravados != 1) throw new IOException("Tarefa em conferência.");
            eventos.comando(v.id(), comando, etapa, pessoa, envelope);
        } catch (IOException | RuntimeException falha) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A tarefa não está disponível. Confira a instância no Operaton.");
        }
    }

    private Map<String, ?> variaveis(Comando c) {
        if ("GRAVADO".equals(c.resultado())) {
            return banco.queryForObject("""
                SELECT count(*), string_agg("SignatarioId"::text, ',' ORDER BY "SignatarioId"),
                    string_agg(CASE WHEN 'email'=ANY("SignatarioFormasNotificacao") THEN 'email'
                                    ELSE 'manual' END, ',' ORDER BY "SignatarioId"),
                    min("SignatarioConviteExpiraEm"),
                    coalesce(string_agg("SignatarioId"::text, ',') FILTER (WHERE
                        cardinality("SignatarioFormasNotificacao")=0 OR EXISTS (
                            SELECT 1 FROM "AssineAiEntregas" e WHERE e."SignatarioId"=s."SignatarioId"
                                AND e."EntregaEstado" IN ('ACEITA','CONFIRMADA'))), '')
                FROM "AssineAiSignatarios" s WHERE "AssineAiId"=?
                """, (r, n) -> Map.of("valido", true, "voltar", false, "preparacao", "GRAVADO",
                        "totalPessoas", r.getInt(1), "pessoas", r.getString(2), "canais", r.getString(3),
                        "vencimento", r.getTimestamp(4).toInstant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString(),
                        "disponiveis", r.getString(5)), c.envelope());
        }
        if (c.leitura()) return Map.of("aceitou", !"RECUSADO".equals(c.resultado()),
                "desfecho", "RECUSADO".equals(c.resultado()) ? "RECUSADO" : "ACEITO");
        return Map.of("mesmaVersao", true, "desfecho", c.resultado());
    }

    void conferirEntregas() throws IOException {
        validarOrigem();
        for (var tarefa : cliente.aguardandoEnvio()) {
            var pessoas = banco.query("""
                SELECT s."SignatarioId" FROM "RdnInstancias" i
                JOIN "AssineAiSignatarios" s ON s."AssineAiId"=i."NegocioId"
                JOIN "AssineAiEntregas" e USING ("SignatarioId")
                WHERE i."InstanciaExternaId"=? AND i."Estado"='INICIADA'
                    AND s."SignatarioId"::text=? AND e."EntregaEstado" IN ('ACEITA','CONFIRMADA')
                """, (r, n) -> r.getObject(1, UUID.class), tarefa.instancia(), tarefa.pessoa());
            if (pessoas.size() == 1) cliente.concluir(tarefa.id(), Map.of("disponiveis", tarefa.pessoa()));
        }
    }

    void conferirPrazos() {
        var vencidas = banco.query("""
            SELECT i."RdnInstanciaId", i."InstanciaExternaId" FROM "RdnInstancias" i
            JOIN "AssineAi" a ON a."AssineAiId"=i."NegocioId"
            WHERE i."Estado"='INICIADA' AND a."AssineAiExpiraEm"<=now()
              AND a."AssineAiCanceladaEm" IS NULL AND a."AssineAiFinalizadaEm" IS NULL
            """, (r,n) -> Map.entry(r.getObject(1, UUID.class), r.getString(2)));
        for (var v : vencidas) {
            try {
                validarOrigem();
                if (cliente.terminou(v.getValue(), "FimPrazo")) banco.update("""
                    WITH prazo AS (
                        UPDATE "RdnInstancias" SET "Estado"='EXPIRADO', "AtualizadaEm"=now()
                        WHERE "RdnInstanciaId"=? AND "Estado"='INICIADA' RETURNING "NegocioId"
                    )
                    UPDATE "AssineAi" SET "AssineAiStatus"='EXPIRADO' FROM prazo
                    WHERE "AssineAiId"=prazo."NegocioId" AND "AssineAiFinalizadaEm" IS NULL AND "AssineAiCanceladaEm" IS NULL
                    """, v.getKey());
            } catch (IOException erro) {
                return;
            }
        }
    }

    void processar() {
        var comandos = banco.query("""
            SELECT c."RdnComandoId", c."Resultado"->>'tarefa', i."InstanciaExternaId", c."Tipo", c."Estado",
                (c."Resultado"->>'pessoa')::uuid, i."NegocioId", (c."Resultado"->>'leitura')::boolean
            FROM "RdnComandos" c JOIN "RdnInstancias" i USING ("RdnInstanciaId")
            WHERE c."Tipo" IN ('GRAVADO','ASSINADO','FINALIZADO','RECUSADO','CANCELADO') AND
              (c."Estado" = 'PRONTO' OR (c."Estado" IN ('INCERTO','ENVIANDO')
                AND c."CriadoEm" < now() - interval '30 seconds'))
            ORDER BY c."Estado" = 'PRONTO' DESC, c."CriadoEm"
            """, (r, n) -> new Comando(r.getObject(1, UUID.class), r.getString(2),
                    r.getString(3), r.getString(4), r.getString(5), r.getObject(6, UUID.class),
                    r.getObject(7, UUID.class), r.getBoolean(8)));
        for (var c : comandos) {
            boolean novo = "PRONTO".equals(c.estado());
            try {
                validarOrigem();
                boolean cancelar = "CANCELADO".equals(c.resultado());
                boolean assinar = c.leitura() && !"RECUSADO".equals(c.resultado());
                if (novo) {
                    var valores = variaveis(c);
                    int obtidos = banco.update("""
                        UPDATE "RdnComandos" SET "Estado"='ENVIANDO'
                        WHERE "RdnComandoId"=? AND "Estado"='PRONTO'
                        """, c.id());
                    if (obtidos == 0) continue;
                    if (cancelar) cliente.mensagem(c.instancia(), "Cancelamento da solicitação");
                    else cliente.concluir(c.tarefa(), valores);
                } else if (cancelar) {
                    if (!cliente.terminou(c.instancia(), "FimCancelado")) continue;
                } else if (!cliente.concluida(c.tarefa(), c.instancia(), assinar ? "ACEITO" : c.resultado())) continue;
                if (assinar) {
                    String proxima = cliente.tarefa(c.instancia(), "AssinarTela", c.pessoa());
                    banco.update("""
                        UPDATE "RdnComandos" SET "Estado"='PRONTO',"Erro"=NULL,"CriadoEm"=now(),
                            "Resultado"="Resultado" || jsonb_build_object('tarefa', CAST(? AS text), 'leitura', false)
                        WHERE "RdnComandoId"=? AND "Estado" IN ('ENVIANDO','INCERTO') AND "Resultado"->>'tarefa'=?
                        """, proxima, c.id(), c.tarefa());
                    continue;
                }
                banco.update("""
                    WITH confirmado AS (
                        UPDATE "RdnComandos" SET "Estado"='CONFIRMADO',"Erro"=NULL,
                            "ReconciliadoEm"=CASE WHEN ? THEN now() END
                        WHERE "RdnComandoId"=? AND "Estado" IN ('ENVIANDO','INCERTO')
                        RETURNING "RdnInstanciaId","Tipo"
                    )
                    UPDATE "RdnInstancias" i SET "AtualizadaEm"=now(),
                        "Estado"=CASE WHEN c."Tipo" IN ('GRAVADO','ASSINADO') THEN 'INICIADA' ELSE c."Tipo" END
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
