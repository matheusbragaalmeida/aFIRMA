package com.afirma.assina;

import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
final class ExecucaoOperaton {
    private final ServicoEventos eventos;
    private final JdbcTemplate banco;
    private final ClienteOperaton cliente;
    private final DestinosInstalacao destinos;
    private final MonitorOperaton monitor;
    private final TransactionTemplate transacao;

    ExecucaoOperaton(JdbcTemplate banco, ClienteOperaton cliente, PlatformTransactionManager gerente, DestinosInstalacao destinos,
            MonitorOperaton monitor, ServicoEventos eventos) {
        this.eventos = eventos;
        this.monitor = monitor;
        this.destinos = destinos;
        this.banco = banco;
        this.cliente = cliente;
        this.transacao = new TransactionTemplate(gerente);
        transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    record Inicio(UUID requisicao, UUID publicacao, String definicao) {}

    private UUID chave(UUID pedido, int usuario) {
        return UUID.nameUUIDFromBytes(("AssineAi:" + usuario + ":" + pedido)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String origem() throws IOException {
        var destino = destinos.atuais().get("operaton");
        if (destino == null || destino.base() == null) throw new IOException("Configure o Operaton.");
        return destino.base();
    }

    void abrir(UUID pedido, int usuario, UUID publicacao) {
        UUID id = chave(pedido, usuario);
        try {
            String base = origem();
            var existentes = banco.query("""
                SELECT "Estado" FROM "RdnInstancias" WHERE "RdnInstanciaId" = ?
                """, (r, n) -> r.getString(1), id);
            if (!existentes.isEmpty()) {
                if ("PENDENTE".equals(existentes.getFirst())) reconciliar(id);
                else if (!"INICIADA".equals(existentes.getFirst())) throw new IOException("Instância impedida.");
                return;
            }
            if (publicacao == null) throw new IOException("Publique a regra.");
            String definicao = cliente.publicada(base, publicacao);
            iniciar(new Inicio(id, publicacao, definicao), pedido, usuario);
        } catch (IOException | RuntimeException falha) {
            monitor.conferir();
            throw impedimento();
        }
    }

    private static final java.util.List<String> ETAPAS =
            java.util.List.of("Signatarios", "Documentos", "Campos", "Finalizar");

    void descartar(UUID pedido, int usuario) {
        var id = chave(pedido, usuario);
        transacao.executeWithoutResult(status -> {
            var dados = banco.query("""
                SELECT "InstanciaExternaId", "RdnId", "DefinicaoId" FROM "RdnInstancias"
                WHERE "RdnInstanciaId"=? AND "NegocioId" IS NULL AND "Estado"='INICIADA'
                    AND "TipoNegocio"='AssineAi' FOR UPDATE
                """, (r, n) -> new Preparacao(r.getString(1), r.getObject(2, UUID.class), r.getString(3)), id);
            if (dados.isEmpty()) throw impedimento();
            var v = dados.getFirst();
            try {
                cliente.definicao(origem());
                cliente.verificar(v.definicao(), "AssineAi", v.publicacao());
                if (!cliente.terminou(v.externa(), "Descartado"))
                    cliente.mensagem(v.externa(), "Descarte confirmado");
                banco.update("""
                    UPDATE "RdnInstancias" SET "Estado"='DESCARTADO', "AtualizadaEm"=now()
                    WHERE "RdnInstanciaId"=?
                    """, id);
            } catch (IOException erro) {
                throw impedimento();
            }
        });
    }

    void passo(UUID pedido, int usuario, int de, int para) {
        if (de < 0 || para < 0 || de >= ETAPAS.size() || para >= ETAPAS.size() || Math.abs(de - para) != 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Etapa inválida.");
        transacao.executeWithoutResult(status -> {
            var vinculo = banco.query("""
                SELECT "InstanciaExternaId", "RdnId", "DefinicaoId" FROM "RdnInstancias"
                WHERE "RdnInstanciaId"=? AND "NegocioId" IS NULL AND "Estado"='INICIADA'
                    AND "TipoNegocio"='AssineAi' FOR UPDATE
                """, (r, n) -> new Preparacao(r.getString(1), r.getObject(2, UUID.class), r.getString(3)),
                    chave(pedido, usuario)).stream().findFirst().orElseThrow(this::impedimento);
            try {
                cliente.definicao(origem());
                cliente.verificar(vinculo.definicao(), "AssineAi", vinculo.publicacao());
                var tarefa = cliente.atual(vinculo.externa(), null);
                if (!ETAPAS.get(para).equals(tarefa.etapa())) {
                    if (!ETAPAS.get(de).equals(tarefa.etapa()))
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Etapa desatualizada.");
                    cliente.concluir(tarefa.id(), java.util.Map.of("voltar", de > para, "valido", true));
                }
                banco.update("""
                    UPDATE "RdnComandos" SET "Resultado"="Resultado" || jsonb_build_object('etapa', CAST(? AS integer))
                    WHERE "RdnInstanciaId"=? AND "Tipo"='INICIAR'
                    """, para, chave(pedido, usuario));
            } catch (IOException erro) {
                throw impedimento();
            }
        });
    }

    private record Preparacao(String externa, UUID publicacao, String definicao) {}

    private ResponseStatusException impedimento() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Início sem confirmação. Confira a publicação, o Operaton e o histórico da instância.");
    }

    RegrasNegocio.ModeloAssinatura vincular(UUID pedido, int usuario) {
        UUID id = chave(pedido, usuario);
        var modelos = banco.query("""
            SELECT r."RdnId", r."RdnVersao", r."RdnBpmn", i."DefinicaoId"
            FROM "RdnInstancias" i JOIN "Rdn" r ON r."RdnId" = i."RdnId"
            WHERE i."RdnInstanciaId" = ? AND i."Estado" = 'INICIADA'
              AND (i."NegocioId" IS NULL OR i."NegocioId" = ?) FOR UPDATE OF i
            """, (r, n) -> new InicioVinculado(new RegrasNegocio.ModeloAssinatura(
                r.getObject(1, UUID.class), r.getString(2), r.getString(3)), r.getString(4)), id, pedido);
        if (modelos.isEmpty()) throw impedimento();
        var vinculo = modelos.getFirst();
        try {
            cliente.definicao(origem());
            cliente.verificar(vinculo.definicao(), "AssineAi", vinculo.modelo().id());
        } catch (IOException | RuntimeException falha) {
            monitor.conferir();
            throw impedimento();
        }
        banco.update("""
            UPDATE "RdnInstancias" SET "NegocioId" = ?, "AtualizadaEm" = now() WHERE "RdnInstanciaId" = ?
            """, pedido, id);
        return vinculo.modelo();
    }

    private record InicioVinculado(RegrasNegocio.ModeloAssinatura modelo, String definicao) {}

    private void iniciar(Inicio inicio, UUID pedido, int usuario) throws IOException {
        cliente.verificar(inicio.definicao(), "AssineAi", inicio.publicacao());
        boolean enviar = transacao.execute(status -> reservar(inicio, pedido, usuario));
        if (!enviar) return;
        String externo;
        try {
            externo = cliente.iniciar(inicio.definicao(), inicio.requisicao().toString());
        } catch (IOException | RuntimeException falha) {
            transacao.executeWithoutResult(status -> {
                banco.update("""
                    UPDATE "RdnComandos" SET "Estado" = 'INCERTO', "Erro" = 'Conferir o histórico do motor'
                    WHERE "ChaveIdempotencia" = ? AND "Estado" = 'ENVIANDO'
                    """, inicio.requisicao());
            });
            throw falha;
        }
        confirmar(inicio, externo, false);
    }

    private boolean reservar(Inicio inicio, UUID pedido, int usuario) {
        int novas = banco.update("""
            INSERT INTO "RdnInstancias" ("RdnInstanciaId", "RdnId", "DefinicaoId", "TipoNegocio",
                "Estado", "CriadaEm", "AtualizadaEm")
            SELECT ?, "RdnId", ?, 'AssineAi', 'PENDENTE', now(), now() FROM "Rdn"
            WHERE "RdnId" = ? AND "RdnVersao" > 0 AND "RdnChave" = 'assinatura'
            ON CONFLICT ("RdnInstanciaId") DO NOTHING
            """, inicio.requisicao(), inicio.definicao(), inicio.publicacao());
        if (novas == 0) {
            if (!Boolean.TRUE.equals(banco.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM "RdnInstancias" WHERE "RdnInstanciaId" = ?
                    AND "DefinicaoId" = ? AND "RdnId" = ? AND "Estado" = 'INICIADA')
                """, Boolean.class, inicio.requisicao(), inicio.definicao(), inicio.publicacao())))
                throw new IllegalStateException("Publicação inválida ou comando pendente de conferência.");
            return false;
        }
        banco.update("""
            INSERT INTO "RdnComandos" ("RdnComandoId", "RdnInstanciaId", "Tipo", "ChaveIdempotencia",
                "Estado", "CriadoEm", "Resultado") VALUES (?, ?, 'INICIAR', ?, 'ENVIANDO', now(),
                jsonb_build_object('usuario', CAST(? AS integer), 'pedido', CAST(? AS uuid), 'etapa', 0))
            """, UUID.randomUUID(), inicio.requisicao(), inicio.requisicao(), usuario, pedido);
        return true;
    }

    void conferirPendentes() {
        var pendentes = banco.query("""
            SELECT "RdnInstanciaId" FROM "RdnInstancias"
            WHERE "Estado"='PENDENTE' AND "CriadaEm" < now() - interval '30 seconds'
            """, (r, n) -> r.getObject(1, UUID.class));
        for (var id : pendentes) {
            try {
                reconciliar(id);
            } catch (IOException | RuntimeException falha) {
                // O próximo ciclo só lê o histórico. Nenhum início é reenviado.
                banco.update("""
                    UPDATE "RdnComandos" SET "Estado"='INCERTO', "Erro"='Conferir o histórico do motor'
                    WHERE "ChaveIdempotencia"=? AND "Estado"='ENVIANDO'
                    """, id);
            }
        }
    }

    void reconciliar(UUID requisicao) throws IOException {
        cliente.definicao(origem());
        var inicio = banco.queryForObject("""
            SELECT "RdnId", "DefinicaoId" FROM "RdnInstancias"
            WHERE "RdnInstanciaId" = ? AND "Estado" = 'PENDENTE'
            """, (r, i) -> new Inicio(requisicao, r.getObject(1, UUID.class), r.getString(2)), requisicao);
        cliente.verificar(inicio.definicao(), "AssineAi", inicio.publicacao());
        confirmar(inicio, cliente.conferir(inicio.definicao(), requisicao.toString()), true);
    }

    private void confirmar(Inicio inicio, String externo, boolean reconciliado) {
        transacao.executeWithoutResult(status -> {
            int alteradas = banco.update("""
                UPDATE "RdnInstancias" SET "InstanciaExternaId" = ?, "Estado" = 'INICIADA',
                    "AtualizadaEm" = now() WHERE "RdnInstanciaId" = ? AND "Estado" = 'PENDENTE'
                """, externo, inicio.requisicao());
            if (alteradas != 1 || banco.update("""
                UPDATE "RdnComandos" SET "Estado" = 'CONFIRMADO', "Erro" = NULL,
                    "Resultado" = coalesce("Resultado", '{}'::jsonb) || jsonb_build_object('instancia', CAST(? AS text)),
                    "ReconciliadoEm" = CASE WHEN ? THEN now() END
                WHERE "ChaveIdempotencia" = ? AND "Estado" IN ('ENVIANDO', 'INCERTO')
                """, externo, reconciliado, inicio.requisicao()) != 1)
                throw new IllegalStateException("Confira o vínculo da instância antes de prosseguir.");
            UUID comando = banco.queryForObject("""
                SELECT "RdnComandoId" FROM "RdnComandos" WHERE "ChaveIdempotencia"=?
                """, UUID.class, inicio.requisicao());
            eventos.inicio(inicio.requisicao(), comando);
        });
    }
}
