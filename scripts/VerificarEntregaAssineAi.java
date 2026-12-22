package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.UUID;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.web.server.ResponseStatusException;

// Usar somente no contêiner descartável descrito em MANUTENCAO.md.
public class VerificarEntregaAssineAi {
    private static final String TOKEN = "A".repeat(43);
    private static final UUID ID = UUID.randomUUID();
    private static final UUID PRIMEIRO = UUID.randomUUID();
    private static final UUID SEGUNDO = UUID.randomUUID();

    static class Sessao extends AcessoConviteAssineAi {
        boolean ativa;
        Sessao() { super(null, null, null); }
        @Override String expira(UUID id, HttpServletRequest pedido) { return ativa ? Instant.MAX.toString() : null; }
    }

    private static void conferir(boolean ok, String motivo) {
        if (!ok) throw new AssertionError(motivo);
    }

    private static void recusar(ApiConviteAssineAi api, int status) throws Exception {
        try {
            api.finalizado(TOKEN, null);
            throw new AssertionError("A entrega deveria retornar " + status);
        } catch (ResponseStatusException erro) {
            conferir(erro.getStatusCode().value() == status, "Resposta inesperada " + erro.getStatusCode());
        }
    }

    private static void incluir(JdbcTemplate banco, UUID documento, int ordem) {
        banco.update("""
            INSERT INTO "AssineAiDocumentos" ("DocumentoId","AssineAiId","DocumentoTitulo","DocumentoOrdem",
            "DocumentoOriginalChaveMinio","DocumentoAtualChaveMinio","DocumentoAssinadoChaveMinio","DocumentoHashDoPDFOriginal","DocumentoCriadoEm")
            VALUES (?, ?, '../repetido.pdf', ?, 'original', 'atual', ?, repeat('0',64), now())
            """, documento, ID, ordem, "final" + ordem);
    }

    public static void main(String[] args) throws Exception {
        var fonte = new SingleConnectionDataSource("jdbc:postgresql://127.0.0.1/qa442", "postgres", "", true);
        try (fonte) {
            fonte.getConnection().setAutoCommit(false);
            try { ensaiar(new JdbcTemplate(fonte)); }
            finally { fonte.getConnection().rollback(); }
        }
    }

    private static void ensaiar(JdbcTemplate banco) throws Exception {
        conferir(banco.queryForObject("SELECT count(*) FROM \"AssineAi\"", Integer.class) == 0, "Exige base vazia");
        var objetos = new HashMap<String, byte[]>();
        var arquivos = new ArmazenamentoMinio(new StandardEnvironment()) {
            @Override public byte[] ler(String chave) {
                if (!objetos.containsKey(chave)) throw new IllegalStateException("Objeto ausente");
                return objetos.get(chave);
            }
        };
        var acesso = new Sessao();
        var api = new ApiConviteAssineAi(banco, acesso, null, null, arquivos, null, null, null, null);
        var sessoes = new SessaoPasskey(null, null) {
            @Override Acesso buscar(HttpServletRequest pedido) { return new Acesso(1, Instant.MAX); }
        };
        var trator = new ControleDetalhesAssineAi(sessoes, banco, arquivos, null, null);
        var assinador = new ServicoAssinaturaPdf();
        var certificado = Files.readAllBytes(Path.of("/build/qa442", System.getenv("P12")));
        for (int i = 1; i <= 2; i++) {
            try (var pdf = new PDDocument(); var saida = new ByteArrayOutputStream()) {
                for (int pagina = 0; pagina < i; pagina++) pdf.addPage(new PDPage());
                pdf.save(saida);
                objetos.put("atual", saida.toByteArray());
                objetos.put("final" + i, assinador.assinar(saida.toByteArray(), certificado,
                    System.getenv("SENHA_ENSAIO").toCharArray(), false));
            }
        }
        banco.update("""
            INSERT INTO "AssineAi" ("AssineAiId","AssineAiNomeEmpresa","AssineAiNomeDocumento","AssineAiCriador",
                "AssineAiCriadaEm","AssineAiExpiraEm") VALUES (?, 'QA', 'Teste', 'QA', now(), now()+interval '1 day')
            """, ID);
        banco.update("""
            INSERT INTO "AssineAiSignatarios" ("SignatarioId","AssineAiId","SignatarioNome","SignatarioEmail",
                "SignatarioResumoConvite","SignatarioConviteExpiraEm","SignatarioCriadoEm")
            VALUES (?, ?, 'Teste', 'qa@example.invalid', ?, now()+interval '1 day', now())
            """, UUID.randomUUID(), ID, SegredosAssinatura.resumo(TOKEN));
        incluir(banco, PRIMEIRO, 1);
        recusar(api, 401);
        acesso.ativa = true;
        recusar(api, 404);
        banco.update("UPDATE \"AssineAiSignatarios\" SET \"SignatarioAssinadoEm\"=now()");
        var parcial = api.finalizado(TOKEN, null);
        conferir(Arrays.equals(parcial.getBody(), objetos.get("atual"))
            && "documento-parcial.pdf".equals(parcial.getHeaders().getContentDisposition().getFilename()), "Parcial");
        banco.update("UPDATE \"AssineAi\" SET \"AssineAiFinalizadaEm\"=now(), \"AssineAiQuantidadeDocumentoAssinado\"=1");
        var unico = api.finalizado(TOKEN, null);
        conferir(Arrays.equals(unico.getBody(), trator.documento(ID, PRIMEIRO, null).getBody())
            && assinador.verificarDocumento(unico.getBody()).integridadeConfirmada(), "PDF único");
        banco.update("UPDATE \"AssineAi\" SET \"AssineAiQuantidadeDocumentoAssinado\"=2");
        recusar(api, 503);
        incluir(banco, SEGUNDO, 2);
        var resposta = api.finalizado(TOKEN, null);
        conferir("documentos-assinados.zip".equals(resposta.getHeaders().getContentDisposition().getFilename())
            && "application/zip".equals(resposta.getHeaders().getContentType().toString())
            && "no-store".equals(resposta.getHeaders().getCacheControl()), "Cabeçalhos");
        try (var zip = new ZipInputStream(new ByteArrayInputStream(resposta.getBody()))) {
            int ordem = 0;
            for (var doc : new UUID[]{PRIMEIRO, SEGUNDO}) {
                conferir(zip.getNextEntry().getName().equals("documento-0" + (++ordem) + ".pdf"), "Nome ou ordem");
                var bytes = zip.readAllBytes();
                conferir(Arrays.equals(bytes, trator.documento(ID, doc, null).getBody())
                    && assinador.verificarDocumento(bytes).integridadeConfirmada(), "Conteúdo ou selo");
            }
            conferir(zip.getNextEntry() == null, "Entrada extra");
        }
        objetos.remove("final2");
        recusar(api, 503);
        banco.update("UPDATE \"AssineAiDocumentos\" SET \"DocumentoAssinadoChaveMinio\"=null");
        recusar(api, 503);
        banco.update("UPDATE \"AssineAiDocumentos\" SET \"DocumentoAssinadoChaveMinio\"='atual'");
        try (var zip = new ZipInputStream(new ByteArrayInputStream(api.finalizado(TOKEN, null).getBody()))) {
            conferir(zip.getNextEntry() != null && Arrays.equals(zip.readAllBytes(), objetos.get("atual")), "Sem selo");
        }
        banco.update("UPDATE \"AssineAiSignatarios\" SET \"SignatarioRecusadoEm\"=now()");
        recusar(api, 404);
        banco.update("UPDATE \"AssineAiSignatarios\" SET \"SignatarioRecusadoEm\"=null, \"SignatarioConviteExpiraEm\"=now()");
        recusar(api, 404);
        System.out.println("Entrega conferida com e sem certificado de teste.");
    }
}
