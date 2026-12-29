package com.afirma.assina;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegrasNegocio {
    private static final String CHAVE_ASSINATURA = "assinatura";
    private static final String CONTEUDO_INICIAL_ANTERIOR = "840479c3185bf06cb2cb03ad7e5d6a8c";
    private final JdbcTemplate banco;
    private final String referencia;
    private final CatalogoBpmn catalogo;

    private final ClienteOperaton cliente;
    private final DestinosInstalacao destinos;

    public RegrasNegocio(JdbcTemplate banco, CatalogoBpmn catalogo, ClienteOperaton cliente,
                         DestinosInstalacao destinos) {
        this.cliente = cliente;
        this.destinos = destinos;
        this.catalogo = catalogo;
        this.banco = banco;
        this.referencia = ModeloOperaton.referencia();
    }

    @Transactional
    public List<Resumo> listar() {
        banco.update("""
                INSERT INTO "Rdn" ("RdnId", "RdnChave", "RdnNome", "RdnVersao", "RdnBpmn")
                VALUES (?, ?, '+ Assinatura', 0, ?) ON CONFLICT ("RdnChave", "RdnVersao") DO NOTHING
                """, UUID.randomUUID(), CHAVE_ASSINATURA, referencia);
        banco.update("""
                UPDATE "Rdn" SET "RdnBpmn" = ?, "RdnRevisao" = "RdnRevisao" + 1,
                    "RdnAtualizadaEm" = clock_timestamp()
                WHERE "RdnChave" = ? AND "RdnVersao" = 0 AND "RdnRevisao" = 1
                  AND md5("RdnBpmn") = ?
                """, referencia, CHAVE_ASSINATURA, CONTEUDO_INICIAL_ANTERIOR);
        return banco.query("""
                SELECT r."RdnId", r."RdnNome", p."RdnVersao", p."RdnPublicadaEm",
                       g."GlobalNomeUsuario" || ' ' || g."GlobalSobrenomeUsuario"
                  FROM "Rdn" r
                  LEFT JOIN LATERAL (
                      SELECT "RdnVersao", "RdnPublicadaEm", "RdnPublicadaPor"
                        FROM "Rdn" WHERE "RdnChave" = r."RdnChave" AND "RdnVersao" > 0
                          AND ("RdnChave" <> 'assinatura' OR md5("RdnBpmn") <> ?)
                       ORDER BY "RdnVersao" DESC LIMIT 1
                  ) p ON true
                  LEFT JOIN "GLOBAL" g ON g."GlobalId" = p."RdnPublicadaPor"
                 WHERE r."RdnVersao" = 0 ORDER BY r."RdnNome", r."RdnId"
                """, (linha, indice) -> new Resumo(linha.getObject(1, UUID.class), linha.getString(2),
                linha.getObject(3, Integer.class), linha.getObject(4, OffsetDateTime.class), linha.getString(5)), CONTEUDO_INICIAL_ANTERIOR);
    }

    public Rascunho obter(UUID id) {
        return rascunho(id, false);
    }

    public Rascunho publicada(UUID id) {
        return banco.query("""
                SELECT p."RdnId", p."RdnNome", p."RdnChave", p."RdnBpmn", p."RdnRevisao"
                  FROM "Rdn" r JOIN "Rdn" p ON p."RdnChave" = r."RdnChave"
                 WHERE r."RdnId" = ? AND r."RdnVersao" = 0 AND p."RdnVersao" > 0
                   AND (p."RdnChave" <> 'assinatura' OR md5(p."RdnBpmn") <> ?)
                 ORDER BY p."RdnVersao" DESC LIMIT 1
                """, (linha, indice) -> new Rascunho(linha.getObject(1, UUID.class), linha.getString(2),
                linha.getString(3), linha.getString(4), linha.getLong(5)), id, CONTEUDO_INICIAL_ANTERIOR)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Esta regra ainda não tem publicação."));
    }

    public Rascunho criar(String nome) {
        if (nome == null || nome.isBlank() || nome.strip().length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um nome de até 120 caracteres.");
        }
        UUID id = UUID.randomUUID();
        banco.update("""
                INSERT INTO "Rdn" ("RdnId", "RdnChave", "RdnNome", "RdnVersao", "RdnBpmn")
                VALUES (?, ?, ?, 0, ?)
                """, id, id.toString(), nome.strip(), referencia);
        return obter(id);
    }

    @Transactional
    public Rascunho salvar(UUID id, long revisao, String bpmn, List<VinculosBpmn.Alteracao> pedidos,
                           int autor, boolean engenharia) {
        Rascunho regra = rascunho(id, true);
        exigirRevisao(regra, revisao);
        if ((pedidos == null || pedidos.isEmpty()) && VinculosBpmn.semRegistros(regra.bpmn()).equals(bpmn))
            return regra;
        bpmn = VinculosBpmn.aplicar(regra.bpmn(), bpmn, pedidos, autor, engenharia, catalogo);
        if (regra.bpmn().equals(bpmn)) return regra;

        banco.update("""
                UPDATE "Rdn" SET "RdnBpmn" = ?, "RdnRevisao" = "RdnRevisao" + 1,
                       "RdnAtualizadaEm" = clock_timestamp()
                 WHERE "RdnId" = ?
                """, bpmn, id);
        return obter(id);
    }

    @Transactional
    public Publicacao publicar(UUID id, long revisao, int usuario) {
        Rascunho regra = rascunho(id, true);
        exigirRevisao(regra, revisao);
        VinculosBpmn.validar(ValidadorRegraBpmn.validar(regra.bpmn(), true), catalogo);
        return banco.query("""
                SELECT "RdnId", "RdnVersao", "RdnPublicadaEm"
                  FROM "Rdn" WHERE "RdnChave" = ? AND "RdnVersao" > 0 AND "RdnRevisao" = ?
                """, (linha, indice) -> new Publicacao(linha.getObject(1, UUID.class),
                linha.getInt(2), linha.getObject(3, OffsetDateTime.class)), regra.chave(), regra.revisao())
                .stream().findFirst().orElseGet(() -> inserirPublicacao(regra, usuario));
    }

    private Publicacao inserirPublicacao(Rascunho regra, int usuario) {
        UUID id = UUID.nameUUIDFromBytes((regra.id() + ":" + regra.revisao()).getBytes(StandardCharsets.UTF_8));
        if (CHAVE_ASSINATURA.equals(regra.chave())) {
            var destino = destinos.atuais().get("operaton");
            try {
                if (destino == null) throw new IOException("Destino ausente.");
                cliente.implantar(destino.base(), id, regra.bpmn());
            } catch (IOException erro) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "O Operaton não confirmou a implantação. O rascunho foi preservado.");
            }
        }
        return banco.queryForObject("""
                INSERT INTO "Rdn" ("RdnId", "RdnChave", "RdnNome", "RdnVersao", "RdnBpmn",
                                   "RdnRevisao", "RdnPublicadaPor", "RdnPublicadaEm")
                SELECT ?, ?, ?, MAX("RdnVersao") + 1, ?, ?, ?, clock_timestamp()
                  FROM "Rdn" WHERE "RdnChave" = ?
                RETURNING "RdnId", "RdnVersao", "RdnPublicadaEm"
                """, (linha, indice) -> new Publicacao(linha.getObject(1, UUID.class),
                linha.getInt(2), linha.getObject(3, OffsetDateTime.class)), id, regra.chave(),
                regra.nome(), regra.bpmn(), regra.revisao(), usuario, regra.chave());
    }

    ModeloAssinatura modeloAssinatura() {
        return banco.query("""
                SELECT "RdnId", "RdnVersao", "RdnBpmn" FROM "Rdn"
                 WHERE "RdnChave" = ? AND "RdnVersao" > 0
                   AND md5("RdnBpmn") <> ?
                 ORDER BY "RdnVersao" DESC LIMIT 1
                """, (linha, indice) -> new ModeloAssinatura(linha.getObject(1, UUID.class),
                Integer.toString(linha.getInt(2)), linha.getString(3)), CHAVE_ASSINATURA, CONTEUDO_INICIAL_ANTERIOR)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Publique a regra e vincule a definição do Operaton antes de iniciar."));
    }

    private Rascunho rascunho(UUID id, boolean bloquear) {
        String consulta = """
                SELECT "RdnId", "RdnNome", "RdnChave", "RdnBpmn", "RdnRevisao" FROM "Rdn"
                 WHERE "RdnId" = ? AND "RdnVersao" = 0
                """;
        if (bloquear) consulta += " FOR UPDATE";
        return banco.query(consulta, (linha, indice) -> new Rascunho(linha.getObject(1, UUID.class),
                linha.getString(2), linha.getString(3), linha.getString(4), linha.getLong(5)), id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Regra de negócio não encontrada."));
    }

    private void exigirRevisao(Rascunho regra, long revisao) {
        if (regra.revisao() != revisao) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "O rascunho mudou. Reabra a regra antes de salvar ou publicar.");
    }

    public record Resumo(UUID id, String nome, Integer versao, OffsetDateTime publicadoEm, String publicadoPor) {}
    public record Rascunho(UUID id, String nome, String chave, String bpmn, long revisao) {}
    public record Publicacao(UUID id, int versao, OffsetDateTime publicadoEm) {}
    record ModeloAssinatura(UUID id, String versao, String bpmn) {}
}
