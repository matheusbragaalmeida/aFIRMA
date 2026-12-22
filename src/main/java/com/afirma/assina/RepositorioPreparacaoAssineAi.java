package com.afirma.assina;

import com.afirma.assina.ServicoPreparacaoAssineAi.Campo;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

@Repository
class RepositorioPreparacaoAssineAi {
    private final JdbcTemplate banco;

    RepositorioPreparacaoAssineAi(JdbcTemplate banco) {
        this.banco = banco;
    }

    Cadastro buscarCadastro(int usuario) {
        return banco.queryForObject("""
            SELECT "GlobalNomeUsuario", "GlobalSobrenomeUsuario", "GlobalEmailUsuario"
            FROM "GLOBAL" WHERE "GlobalId" = ?
            """, (linha, indice) -> new Cadastro(linha.getString(1), linha.getString(2), linha.getString(3)), usuario);
    }

    void conferirRepeticao(ServicoLoteAssinatura.Pedido pedido, String criador, List<String> originais,
            List<String> chaves, String resumo, ObjectMapper json) {
        UUID id = pedido.idRequisicao();
        var registros = banco.query("""
            SELECT h."HistoricoDados"->>'resumoPedidoV1'
            FROM "AssineAi" a JOIN "AssineAiHistoricos" h USING ("AssineAiId")
            WHERE a."AssineAiId"=? AND a."AssineAiCriador"=? AND a."AssineAiExcluidaEm" IS NULL
              AND h."HistoricoAcao"='ASSINATURA_CRIADA'
            """, (rs, i) -> rs.getString(1), id, criador);
        if (registros.size() != 1) throw conflito();
        if (registros.getFirst() != null) {
            if (!resumo.equals(registros.getFirst())) throw conflito();
            return;
        }

        // Antes do resumo, só é possível comparar os dados preservados na criação.
        if (!Boolean.TRUE.equals(banco.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM "AssineAi" WHERE "AssineAiId"=? AND "AssineAiNome"=?
              AND "AssineAiNomeEmpresa"=? AND (SELECT count(*) FROM "AssineAiSignatarios" WHERE "AssineAiId"=?)=?
              AND (SELECT count(*) FROM "AssineAiDocumentos" WHERE "AssineAiId"=?)=?)
            """, Boolean.class, id, pedido.nomeAssinatura().strip(), pedido.nomeEmpresa().strip(),
                id, chaves.size(), id, originais.size()))) throw conflito();
        var campos = new ArrayList<List<Campo>>();
        for (int i = 0; i < originais.size(); i++) campos.add(new ArrayList<>());
        for (int i = 0; i < chaves.size(); i++) {
            var pessoa = pedido.signatarios().get(i);
            if (pessoa == null || pessoa.nome() == null || pessoa.email() == null || pessoa.campos() == null || !List.of("tela").equals(pessoa.formaDeAutenticacao())
                    || (pessoa.observadores() != null && !pessoa.observadores().isEmpty())) throw conflito();
            var canais = pessoa.formaDeNotificacao() == null ? List.<String>of() : pessoa.formaDeNotificacao();
            var ids = banco.query("""
                SELECT "SignatarioId" FROM "AssineAiSignatarios"
                WHERE "AssineAiId"=? AND "SignatarioResumoConvite"=? AND "SignatarioNome"=? AND "SignatarioEmail"=?
                  AND "SignatarioCPF" IS NOT DISTINCT FROM ? AND "SignatarioRG" IS NOT DISTINCT FROM ?
                  AND "SignatarioWhatsApp" IS NOT DISTINCT FROM ? AND "SignatarioQualificacao" IS NOT DISTINCT FROM ?
                  AND "SignatarioPapel" IS NOT DISTINCT FROM ? AND "SignatarioRepresentado" IS NOT DISTINCT FROM ?
                  AND "SignatarioFundamentoRepresentacao" IS NOT DISTINCT FROM ? AND "SignatarioFormasNotificacao"=?
                """, (rs, n) -> rs.getObject(1, UUID.class), id, chaves.get(i), pessoa.nome().strip(),
                    pessoa.email().strip(), pessoa.cpf(), pessoa.rg(), pessoa.whatsapp(), pessoa.qualificacao(),
                    pessoa.papel(), pessoa.representado(), pessoa.fundamentoRepresentacao(),
                    new SqlArrayValue("text", canais.toArray()));
            if (ids.size() != 1) throw conflito();
            for (var campo : pessoa.campos()) {
                if (campo == null || campo.documento() == null || campo.documento() < 0
                        || campo.documento() >= campos.size()) throw conflito();
                campos.get(campo.documento()).add(new Campo(ids.getFirst(), campo));
            }
        }
        for (int i = 0; i < originais.size(); i++) {
            if (pedido.documentos().get(i).nome() == null) throw conflito();
            if (!Boolean.TRUE.equals(banco.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM "AssineAiDocumentos" WHERE "AssineAiId"=? AND "DocumentoOrdem"=?
                  AND "DocumentoTitulo"=? AND "DocumentoHashDoPDFOriginal"=?
                  AND "DocumentoColecaoDeDivArrastavel"=CAST(? AS jsonb))
                """, Boolean.class, id, i+1, pedido.documentos().get(i).nome().strip(), originais.get(i),
                    json.writeValueAsString(campos.get(i))))) throw conflito();
        }
    }

    private static ResponseStatusException conflito() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Pedido de assinatura já utilizado.");
    }

    record Cadastro(String nome, String sobrenome, String email) {}
}
