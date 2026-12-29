package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

@Controller
class ControleDetalhesAssineAi {
    private final SessaoPasskey sessoes;
    private final JdbcTemplate banco;
    private final ArmazenamentoMinio arquivos;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final HistoricoAssineAi historico;
    private final TransicoesOperaton transicoes;

    ControleDetalhesAssineAi(SessaoPasskey sessoes, JdbcTemplate banco, ArmazenamentoMinio arquivos,
            ConfiguracaoPasskey.OrigemPasskey origem, HistoricoAssineAi historico, TransicoesOperaton transicoes) {
        this.transicoes = transicoes;
        this.sessoes = sessoes;
        this.banco = banco;
        this.arquivos = arquivos;
        this.origem = origem;
        this.historico = historico;
    }

    @GetMapping("/assineai/assinaturas/{id}")
    RedirectView voltarAoTrator() {
        return new RedirectView("/assineai/trator", true);
    }

    @GetMapping("/assineai/assinaturas/{id}/preparacao")
    ResponseEntity<Regra> preparacao(@PathVariable UUID id, HttpServletRequest pedido) {
        var acesso = exigirSessao(pedido);
        var regra = banco.query("""
            SELECT r."RdnBpmn", r."RdnVersao" FROM "RdnInstancias" i
            JOIN "RdnComandos" c USING ("RdnInstanciaId") JOIN "Rdn" r USING ("RdnId")
            WHERE i."NegocioId" IS NULL AND i."Estado"='INICIADA' AND i."TipoNegocio"='AssineAi'
              AND c."Tipo"='INICIAR' AND c."Resultado"->>'usuario'=? AND c."Resultado"->>'pedido'=?
            """, (linha, indice) -> new Regra(VinculosBpmn.semRegistros(linha.getString(1)), linha.getString(2)),
                Integer.toString(acesso.usuario()), id.toString())
                .stream().findFirst().orElseThrow(ControleDetalhesAssineAi::naoEncontrada);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(regra);
    }

    @GetMapping("/assineai/assinaturas/{id}/historico")
    ResponseEntity<Historico> historico(@PathVariable UUID id, HttpServletRequest pedido) {
        exigirSessao(pedido);
        var assinatura = banco.query("""
            SELECT a."AssineAiNome", a."AssineAiStatus", a."AssineAiNomeEmpresa",
                   a."AssineAiCriadaEm", a."AssineAiExpiraEm", a."AssineAiFinalizadaEm",
                   COALESCE(NULLIF(concat_ws(' ', g."GlobalNomeUsuario", g."GlobalSobrenomeUsuario"), ''),
                            a."AssineAiCriador")
            FROM "AssineAi" a LEFT JOIN "GLOBAL" g ON a."AssineAiCriador" = concat('firma:', g."GlobalId")
            WHERE a."AssineAiId" = ? AND a."AssineAiExcluidaEm" IS NULL
            """, (linha, indice) -> new Assinatura(linha.getString(1), linha.getString(2), linha.getString(3),
                data(linha, 4), data(linha, 5), data(linha, 6), linha.getString(7)), id)
                .stream().findFirst().orElseThrow(ControleDetalhesAssineAi::naoEncontrada);
        var documentos = banco.query("""
            SELECT "DocumentoId", "DocumentoTitulo", "DocumentoAssinadoChaveMinio" IS NOT NULL
            FROM "AssineAiDocumentos" WHERE "AssineAiId" = ? ORDER BY "DocumentoOrdem"
            """, (linha, indice) -> new Documento(linha.getObject(1, UUID.class), linha.getString(2),
                linha.getBoolean(3)), id);
        var signatarios = banco.query("""
            SELECT "SignatarioNome", "SignatarioEmail", "SignatarioStatus", "SignatarioPapel"
            FROM "AssineAiSignatarios" WHERE "AssineAiId" = ? ORDER BY "SignatarioCriadoEm", "SignatarioNome"
            """, (linha, indice) -> new Signatario(linha.getString(1), linha.getString(2), linha.getString(3),
                linha.getString(4)), id);
        var eventos = banco.query("""
            SELECT h."HistoricoAcao", h."HistoricoOcorridoEm",
                   COALESCE(NULLIF(concat_ws(' ', g."GlobalNomeUsuario", g."GlobalSobrenomeUsuario"), ''),
                            h."HistoricoAutor",
                            CASE WHEN h."HistoricoAcao" <> 'CODIGO_EMAIL_ENVIADO' THEN s."SignatarioNome" END,
                            'Sistema'),
                   s."SignatarioNome", h."HistoricoStatus",
                   CASE h."HistoricoAcao"
                     WHEN 'ASSINATURA_REGISTRADA' THEN jsonb_strip_nulls(jsonb_build_object(
                       'Aceite', h."HistoricoDados"->'aceite',
                       'Resumos dos PDFs originais', h."HistoricoDados"->'hashOriginais',
                       'Versão apresentada', h."HistoricoDados"->'versaoApresentada'))
                     WHEN 'ASSINATURA_FINALIZADA' THEN jsonb_build_object('Documentos', h."HistoricoDados"->'documentos')
                     WHEN 'SELO_CERTIFICADO_APLICADO' THEN jsonb_build_object(
                       'Titular', h."HistoricoDados"->'titular', 'Número de série', h."HistoricoDados"->'numeroSerie',
                       'Resumo do PDF', h."HistoricoDados"->'sha256')
                     WHEN 'ASSINATURA_RECUSADA' THEN jsonb_build_object('Motivo', h."HistoricoDados"->'motivo')
                     WHEN 'TITULO_EDITADO' THEN jsonb_build_object('Título', h."HistoricoDados"->'titulo')
                   END::text
            FROM "AssineAiHistoricos" h LEFT JOIN "AssineAiSignatarios" s USING ("SignatarioId")
            LEFT JOIN "GLOBAL" g ON h."HistoricoAutor" = concat('firma:', g."GlobalId")
            WHERE h."AssineAiId" = ? ORDER BY h."HistoricoOcorridoEm", h."HistoricoId"
            """, (linha, indice) -> new Evento(linha.getString(1), data(linha, 2), linha.getString(3),
                linha.getString(4), linha.getString(5), linha.getString(6)), id);
        var regra = banco.query("""
            SELECT "HistoricoDados"->>'bpmn', "HistoricoDados"->>'versaoRegra'
            FROM "AssineAiHistoricos"
            WHERE "AssineAiId" = ? AND "HistoricoAcao" = 'ASSINATURA_CRIADA' AND "HistoricoDados"->>'bpmn' IS NOT NULL
            ORDER BY "HistoricoOcorridoEm" LIMIT 1
            """,
            (linha, indice) -> new Regra(linha.getString(1), linha.getString(2)), id).stream().findFirst().orElse(null);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Historico(assinatura, documentos, signatarios, eventos, regra));
    }

    private static java.time.OffsetDateTime data(java.sql.ResultSet linha, int coluna) throws java.sql.SQLException {
        return linha.getObject(coluna, java.time.OffsetDateTime.class);
    }

    @PatchMapping("/assineai/assinaturas/{id}")
    @Transactional
    ResponseEntity<Void> renomear(@PathVariable UUID id, @RequestBody Titulo dados, HttpServletRequest pedido) {
        var acesso = exigirOrigem(pedido);
        if (dados == null || dados.titulo() == null || dados.titulo().isBlank() || dados.titulo().strip().length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um título de até 255 caracteres.");
        String titulo = dados.titulo().strip();
        int alteradas = banco.update("""
            UPDATE "AssineAi" SET "AssineAiNome" = ? WHERE "AssineAiId" = ? AND "AssineAiExcluidaEm" IS NULL
            """, titulo, id);
        if (alteradas == 0) throw naoEncontrada();
        historico.registrar(id, null, "TITULO_EDITADO", null, acesso.identidade(), Map.of("titulo", titulo));
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.PostMapping("/assineai/assinaturas/{id}/cancelar")
    @Transactional
    ResponseEntity<Void> cancelar(@PathVariable UUID id, HttpServletRequest pedido) {
        var acesso = exigirOrigem(pedido);
        int alteradas = banco.update("""
            UPDATE "AssineAi" SET "AssineAiStatus"='CANCELADO', "AssineAiCanceladaEm"=now()
            WHERE "AssineAiId"=? AND "AssineAiCriador"=? AND "AssineAiExcluidaEm" IS NULL
                AND "AssineAiCanceladaEm" IS NULL AND "AssineAiFinalizadaEm" IS NULL AND "AssineAiExpiraEm">now()
            """, id, acesso.identidade());
        if (alteradas != 1) throw naoEncontrada();
        transicoes.registrar(id, "Cancelamento", "CANCELADO", null);
        historico.registrar(id, null, "ASSINATURA_CANCELADA", "CANCELADO", acesso.identidade(), null);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/assineai/assinaturas/{id}")
    @Transactional
    ResponseEntity<Void> excluir(@PathVariable UUID id, HttpServletRequest pedido) {
        var acesso = exigirOrigem(pedido);
        int alteradas = banco.update("""
            UPDATE "AssineAi" SET "AssineAiExcluidaEm" = now()
            WHERE "AssineAiId" = ? AND "AssineAiExcluidaEm" IS NULL
            """, id);
        if (alteradas > 0) historico.registrar(id, null, "ASSINATURA_EXCLUIDA", null, acesso.identidade(), null);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/assineai/assinaturas/{id}/documentos/{documento}")
    ResponseEntity<byte[]> documento(@PathVariable UUID id, @PathVariable UUID documento, HttpServletRequest pedido) {
        exigirSessao(pedido);
        String chave = banco.query("""
            SELECT d."DocumentoAssinadoChaveMinio"
            FROM "AssineAiDocumentos" d JOIN "AssineAi" a USING ("AssineAiId")
            WHERE a."AssineAiId" = ? AND d."DocumentoId" = ? AND a."AssineAiExcluidaEm" IS NULL
                AND d."DocumentoAssinadoChaveMinio" IS NOT NULL
            """, (linha, indice) -> linha.getString(1), id, documento)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF).body(arquivos.ler(chave));
    }

    private SessaoPasskey.Acesso exigirSessao(HttpServletRequest pedido) {
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return acesso;
    }

    private SessaoPasskey.Acesso exigirOrigem(HttpServletRequest pedido) {
        var acesso = exigirSessao(pedido);
        if (!origem.aceita(pedido.getHeader("Origin"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return acesso;
    }

    private static ResponseStatusException naoEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    record Titulo(String titulo) {}
    record Historico(Assinatura assinatura, List<Documento> documentos, List<Signatario> signatarios,
            List<Evento> eventos, Regra regra) {}
    record Assinatura(String nome, String estado, String empresa, java.time.OffsetDateTime criadaEm,
            java.time.OffsetDateTime expiraEm, java.time.OffsetDateTime finalizadaEm, String responsavel) {}
    record Documento(UUID id, String titulo, boolean finalizado) {}
    record Signatario(String nome, String email, String estado, String papel) {}
    record Evento(String acao, java.time.OffsetDateTime quando, String responsavel, String signatario,
            String estado, String dados) {}
    record Regra(String bpmn, String versao) {}
}
