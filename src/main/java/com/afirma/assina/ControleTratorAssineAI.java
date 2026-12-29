package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class ControleTratorAssineAI {
    private static final String ID = "AssineAiId";
    private static final List<Coluna> COLUNAS = List.of(
            new Coluna(ID, "ID", false),
            new Coluna("AssineAiNome", "Nome", true),
            new Coluna("AssineAiNomeEmpresa", "Empresa", true),
            new Coluna("AssineAiNomeDocumento", "Documento", true),
            new Coluna("AssineAiResponsavel", "Responsável", true),
            new Coluna("AssineAiCriador", "Criador", false),
            new Coluna("AssineAiStatus", "Status", true),
            new Coluna("AssineAiQuantidadeDocumentoAssinado", "Documentos assinados", false, "numero"),
            new Coluna("AssineAiCriadaEm", "Criado em", true, "data"),
            new Coluna("AssineAiExpiraEm", "Vence em", false, "data"),
            new Coluna("AssineAiFinalizadaEm", "Concluído em", false, "data"),
            new Coluna("AssineAiCanceladaEm", "Cancelado em", false, "data"),
            new Coluna("AssineAiExcluidaEm", "Excluído em", false, "data"),
            new Coluna("AssineAiReterEvidenciasAte", "Guardar evidências até", false, "data"),
            new Coluna("AssineAiMotivoCancelamento", "Motivo do cancelamento", false),
            new Coluna("AssineAiRegraPublicacaoId", "ID da regra publicada", false),
            new Coluna("AssineAiConfiguracaoRegistro", "Configuração do registro", false),
            new Coluna("AssineAiEmpresaAssinouEm", "Empresa assinou em", false, "data"),
            new Coluna("AssineAiEmpresaTitularCertificado", "Titular do certificado", false),
            new Coluna("AssineAiEmpresaSerieCertificado", "Série do certificado", false));
    private static final String CONSULTA = "SELECT " + COLUNAS.stream().map(coluna -> "\"" + coluna.id() + "\"")
            .collect(Collectors.joining(", ")) + """
             FROM "AssineAi" WHERE "AssineAiExcluidaEm" IS NULL
             ORDER BY "AssineAiCriadaEm" DESC, "AssineAiId"
             """;

    private final SessaoPasskey sessoes;
    private final JdbcTemplate banco;

    ControleTratorAssineAI(SessaoPasskey sessoes, JdbcTemplate banco) {
        this.sessoes = sessoes;
        this.banco = banco;
    }

    @GetMapping("/assineai/trator")
    String pagina(HttpServletRequest pedido, HttpServletResponse resposta, Model modelo) {
        resposta.setHeader("Cache-Control", "no-store");
        var acesso = sessoes.buscar(pedido);
        if (acesso == null) return "redirect:/entrar";

        var registros = banco.query("""
            SELECT c."Resultado"->>'pedido', i."CriadaEm", (c."Resultado"->>'etapa')::int
            FROM "RdnInstancias" i JOIN "RdnComandos" c USING ("RdnInstanciaId")
            WHERE i."NegocioId" IS NULL AND i."Estado"='INICIADA' AND i."TipoNegocio"='AssineAi'
              AND c."Tipo"='INICIAR' AND c."Resultado"->>'usuario'=? AND c."Resultado"->>'pedido' IS NOT NULL
            ORDER BY i."CriadaEm" DESC
            """, (linha, indice) -> {
                var campos = new LinkedHashMap<String, String>();
                var id = linha.getString(1);
                int etapa = linha.getInt(3);
                campos.put(ID, id);
                campos.put("AssineAiNome", "Nova assinatura · " + id.substring(0, 8));
                campos.put("AssineAiStatus", "Em preparação · " +
                        List.of("Signatários", "Documentos", "Campos", "Finalizar").get(etapa));
                campos.put("AssineAiCriadaEm", linha.getObject(2, java.time.OffsetDateTime.class).toString());
                campos.put("etapaPreparacao", Integer.toString(etapa));
                return new Registro(id, campos);
            }, Integer.toString(acesso.usuario()));
        registros.addAll(banco.query(CONSULTA, (linha, indice) -> {
            var campos = new LinkedHashMap<String, String>();
            for (var coluna : COLUNAS) {
                var valor = "data".equals(coluna.tipo())
                        ? linha.getObject(coluna.id(), java.time.OffsetDateTime.class) : linha.getString(coluna.id());
                campos.put(coluna.id(), valor == null ? null : valor.toString());
            }
            return new Registro(campos.get(ID), campos);
        }));
        modelo.addAttribute("colunas", COLUNAS);
        modelo.addAttribute("registros", registros);
        return "paginas/assinaturas/trator-assineai";
    }

    record Coluna(String id, String nome, boolean visivel, String tipo) {
        Coluna(String id, String nome, boolean visivel) {
            this(id, nome, visivel, "texto");
        }
    }
    record Registro(String id, LinkedHashMap<String, String> campos) {}
}
