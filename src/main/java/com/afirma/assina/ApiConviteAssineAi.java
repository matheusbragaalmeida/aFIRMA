package com.afirma.assina;

import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/assineai-convites/{token}")
class ApiConviteAssineAi {
    private static final String PRIVACIDADE =
            "Usamos o e-mail para confirmar o acesso. O aceite, a localização e os dados da conexão são registrados no histórico da assinatura.";
    private final JdbcTemplate banco;
    private final AcessoConviteAssineAi acesso;
    private final ServicoColetaAssineAi coleta;
    private final ColetaDadosAssinatura conexao;
    private final ArmazenamentoMinio arquivos;
    private final ServicoCamposPdf renderizador;
    private final ConfiguracaoPasskey.OrigemPasskey origem;
    private final ObjectMapper json;
    private final HistoricoAssineAi historico;

    ApiConviteAssineAi(JdbcTemplate banco, AcessoConviteAssineAi acesso, ServicoColetaAssineAi coleta,
            ColetaDadosAssinatura conexao, ArmazenamentoMinio arquivos, ServicoCamposPdf renderizador,
            ConfiguracaoPasskey.OrigemPasskey origem, ObjectMapper json, HistoricoAssineAi historico) {
        this.banco = banco;
        this.acesso = acesso;
        this.coleta = coleta;
        this.conexao = conexao;
        this.arquivos = arquivos;
        this.renderizador = renderizador;
        this.origem = origem;
        this.json = json;
        this.historico = historico;
    }

    @GetMapping("/acesso")
    ResponseEntity<Entrada> acesso(@PathVariable String token, HttpServletRequest pedido) {
        return resposta(entrada(convite(token), pedido));
    }

    @PostMapping("/codigo")
    ResponseEntity<Entrada> codigo(@PathVariable String token, HttpServletRequest pedido) {
        exigirOrigem(pedido);
        var convite = convite(token);
        acesso.enviar(convite.signatario(), token, convite.email());
        if (!convite.assinado() && convite.recusadoEm() == null)
            coleta.avancarConvite(convite.assinatura(), convite.signatario(), false);
        historico.registrar(convite.assinatura(), convite.signatario(), "CODIGO_EMAIL_ENVIADO", "ENVIO_REGISTRADO",
                null, null);
        return resposta(entrada(convite, pedido));
    }

    @PostMapping("/autenticar")
    ResponseEntity<Void> autenticar(@PathVariable String token, @RequestBody Codigo dados, HttpServletRequest pedido) {
        exigirOrigem(pedido);
        var convite = convite(token);
        var cookie = acesso.autenticar(convite.signatario(), token, dados.codigo());
        if (!convite.assinado() && convite.recusadoEm() == null)
            coleta.avancarConvite(convite.assinatura(), convite.signatario(), true);
        coleta.registrarAcesso(convite.assinatura(), convite.signatario(), conexao.conexao(pedido).endereco(), dispositivo(pedido));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }

    @PostMapping("/sair")
    ResponseEntity<Void> sair(@PathVariable String token, HttpServletRequest pedido) {
        exigirOrigem(pedido);
        var convite = convite(token);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, acesso.sair(convite.signatario(), token, pedido).toString()).build();
    }

    @GetMapping
    ResponseEntity<Leitura> leitura(@PathVariable String token, HttpServletRequest pedido) {
        var convite = autorizado(token, pedido);
        var documentos = documentos(convite.assinatura());
        var campos = banco.query("""
            SELECT (campo->'campo'->>'pagina')::integer + d."DocumentoPaginaInicio" - 1,
                campo->'campo'->>'tipo', (campo->'campo'->>'posicaoX')::float8, (campo->'campo'->>'posicaoY')::float8,
                (campo->'campo'->>'largura')::float8, (campo->'campo'->>'altura')::float8,
                COALESCE((campo->'campo'->>'obrigatorio')::boolean, true)
            FROM "AssineAiDocumentos" d CROSS JOIN LATERAL jsonb_array_elements(d."DocumentoColecaoDeDivArrastavel") AS campo
            WHERE d."AssineAiId" = ? AND campo->>'signatario' = ?
            """, (linha, indice) -> new Campo(linha.getInt(1), linha.getString(2), linha.getDouble(3),
                linha.getDouble(4), linha.getDouble(5), linha.getDouble(6), linha.getBoolean(7)),
                convite.assinatura(), convite.signatario().toString());
        return resposta(new Leitura(convite.empresa(), convite.titulo(), convite.nome(), convite.email(),
                convite.papel(), convite.representado(), convite.fundamento(), convite.assinado(), convite.finalizado(),
                convite.recusadoEm(), documentos.getLast().fim(), resumo(documentos), ServicoColetaAssineAi.ACEITE,
                PRIVACIDADE, campos, documentos.stream().map(d -> new Faixa(d.nome(), d.inicio(), d.fim())).toList()));
    }

    @GetMapping("/paginas/{pagina}")
    ResponseEntity<byte[]> pagina(@PathVariable String token, @PathVariable int pagina,
            @RequestParam String resumoDocumento, HttpServletRequest pedido) throws Exception {
        var convite = autorizarPdf(token, pedido);
        var documentos = documentos(convite.assinatura());
        exigirVersao(documentos, resumoDocumento);
        var documento = documentos.stream().filter(d -> pagina >= d.inicio() && pagina <= d.fim()).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Página indisponível."));
        return arquivo(MediaType.IMAGE_PNG, renderizador.previsualizar(arquivos.ler(documento.chave()), pagina - documento.inicio() + 1));
    }

    @GetMapping("/pdf")
    ResponseEntity<byte[]> pdf(@PathVariable String token, @RequestParam String resumoDocumento,
            HttpServletRequest pedido) throws Exception {
        var documentos = documentos(autorizarPdf(token, pedido).assinatura());
        exigirVersao(documentos, resumoDocumento);
        return arquivo(MediaType.APPLICATION_PDF, juntar(documentos));
    }

    @GetMapping("/final")
    ResponseEntity<byte[]> finalizado(@PathVariable String token, HttpServletRequest pedido) throws Exception {
        var convite = autorizarPdf(token, pedido);
        if (!convite.assinado()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "PDF assinado indisponível.");
        try {
            if (!convite.finalizado()) {
                return download("documento-parcial.pdf", MediaType.APPLICATION_PDF, juntar(documentos(convite.assinatura())));
            }
            var finais = banco.query("""
                SELECT d."DocumentoAssinadoChaveMinio", a."AssineAiQuantidadeDocumentoAssinado"
                FROM "AssineAiDocumentos" d JOIN "AssineAi" a USING ("AssineAiId")
                WHERE d."AssineAiId" = ? AND a."AssineAiFinalizadaEm" IS NOT NULL
                ORDER BY d."DocumentoOrdem"
                """, (linha, indice) -> new DocumentoFinal(linha.getString(1), linha.getObject(2, Integer.class)), convite.assinatura());
            if (finais.isEmpty() || finais.stream().anyMatch(f -> f.chave() == null || f.chave().isBlank()
                    || (f.quantidade() != null && f.quantidade() != finais.size()))) throw entregaIndisponivel();
            if (finais.size() == 1) {
                return download("documento-assinado.pdf", MediaType.APPLICATION_PDF, lerFinal(finais.getFirst()));
            }
            // Cada PDF deve conservar os bytes do arquivo final, inclusive o selo quando houver.
            var saida = new ByteArrayOutputStream();
            try (var zip = new ZipOutputStream(saida)) {
                for (int i = 0; i < finais.size(); i++) {
                    zip.putNextEntry(new ZipEntry("documento-%02d.pdf".formatted(i + 1)));
                    zip.write(lerFinal(finais.get(i)));
                    zip.closeEntry();
                }
            }
            return download("documentos-assinados.zip", MediaType.parseMediaType("application/zip"), saida.toByteArray());
        } catch (IllegalStateException erro) {
            throw entregaIndisponivel();
        }
    }

    private record DocumentoFinal(String chave, Integer quantidade) {}

    private byte[] lerFinal(DocumentoFinal documento) {
        byte[] pdf = arquivos.ler(documento.chave());
        if (pdf.length == 0) throw entregaIndisponivel();
        return pdf;
    }

    private static ResponseStatusException entregaIndisponivel() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Não foi possível baixar todos os documentos. Tente novamente.");
    }

    private static ResponseEntity<byte[]> download(String nome, MediaType tipo, byte[] dados) {
        return ResponseEntity.ok().contentType(tipo).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + nome)
                .header("Referrer-Policy", "no-referrer").body(dados);
    }

    @GetMapping("/coleta")
    ResponseEntity<ColetaDadosAssinatura.Conexao> coleta(@PathVariable String token, HttpServletRequest pedido) {
        autorizarPdf(token, pedido);
        return resposta(conexao.conexao(pedido));
    }

    @PostMapping(value = "/assinar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<Void> assinar(@PathVariable String token, HttpServletRequest pedido, @RequestParam boolean aceite,
            @RequestParam String resumoDocumento, @RequestParam String textoAceite, @RequestParam String localizacao,
            @RequestParam(required = false) String ipNavegador,
            @RequestParam(required = false) MultipartFile assinatura, @RequestParam(required = false) MultipartFile rubrica)
            throws Exception {
        exigirOrigem(pedido);
        autorizarPdf(token, pedido);
        if (!ServicoColetaAssineAi.ACEITE.equals(textoAceite) || localizacao.length() > 2000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o aceite e a localização.");
        var dados = conexao.receber(pedido, json.readValue(localizacao, Map.class), ipNavegador);
        coleta.assinar(token, aceite, assinatura, rubrica, resumoDocumento, dados.endereco(), dispositivo(pedido), dados.localizacao());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/recusar")
    ResponseEntity<Void> recusar(@PathVariable String token, @RequestBody Recusa dados, HttpServletRequest pedido) {
        exigirOrigem(pedido);
        var convite = autorizado(token, pedido);
        coleta.recusar(convite.assinatura(), convite.signatario(), dados.motivo(),
                conexao.conexao(pedido).endereco(), dispositivo(pedido));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private Convite autorizado(String token, HttpServletRequest pedido) {
        var convite = convite(token);
        if (acesso.expira(convite.signatario(), pedido) == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Confirme o código recebido por e-mail.");
        return convite;
    }

    private Convite autorizarPdf(String token, HttpServletRequest pedido) {
        var convite = autorizado(token, pedido);
        if (convite.recusadoEm() != null) throw indisponivel();
        return convite;
    }

    private Convite convite(String token) {
        if (!token.matches("[A-Za-z0-9_-]{43}")) throw indisponivel();
        return banco.query("""
            SELECT a."AssineAiId", a."AssineAiNome", a."AssineAiNomeEmpresa", s."SignatarioId", s."SignatarioNome",
                s."SignatarioEmail", s."SignatarioPapel", s."SignatarioRepresentado", s."SignatarioFundamentoRepresentacao",
                s."SignatarioAssinadoEm" IS NOT NULL, a."AssineAiFinalizadaEm" IS NOT NULL, s."SignatarioRecusadoEm"
            FROM "AssineAiSignatarios" s JOIN "AssineAi" a USING ("AssineAiId")
            WHERE s."SignatarioResumoConvite" = ? AND s."SignatarioConviteExpiraEm" > now()
                AND a."AssineAiExpiraEm" > now() AND a."AssineAiExcluidaEm" IS NULL
                AND (a."AssineAiCanceladaEm" IS NULL OR s."SignatarioRecusadoEm" IS NOT NULL)
            """, (linha, indice) -> new Convite(linha.getObject(1, UUID.class), linha.getString(2),
                linha.getString(3), linha.getObject(4, UUID.class), linha.getString(5), linha.getString(6),
                linha.getString(7), linha.getString(8), linha.getString(9), linha.getBoolean(10),
                linha.getBoolean(11), linha.getString(12)), SegredosAssinatura.resumo(token))
                .stream().findFirst().orElseThrow(ApiConviteAssineAi::indisponivel);
    }

    private List<Documento> documentos(UUID assinatura) {
        var itens = banco.query("""
            SELECT "DocumentoTitulo", "DocumentoPaginaInicio", "DocumentoPaginaFim",
                COALESCE("DocumentoAtualChaveMinio", "DocumentoOriginalChaveMinio")
            FROM "AssineAiDocumentos" WHERE "AssineAiId" = ? ORDER BY "DocumentoOrdem"
            """, (linha, indice) -> new Documento(linha.getString(1), linha.getInt(2), linha.getInt(3), linha.getString(4)),
                assinatura);
        if (itens.isEmpty()) throw indisponivel();
        return itens;
    }

    private byte[] juntar(List<Documento> documentos) throws Exception {
        if (documentos.size() == 1) return arquivos.ler(documentos.getFirst().chave());
        try (var pdf = new PDDocument(); var saida = new ByteArrayOutputStream()) {
            var juntar = new PDFMergerUtility();
            for (var documento : documentos) {
                try (var fonte = Loader.loadPDF(arquivos.ler(documento.chave()))) { juntar.appendDocument(pdf, fonte); }
            }
            pdf.save(saida);
            return saida.toByteArray();
        }
    }

    private Entrada entrada(Convite convite, HttpServletRequest pedido) {
        String expira = acesso.expira(convite.signatario(), pedido);
        String[] email = convite.email().split("@", 2);
        return new Entrada(convite.empresa(), email[0].charAt(0) + "•••@" + email[1],
                acesso.envioDisponivel(), acesso.segundosParaReenvio(convite.signatario()), expira != null, expira, PRIVACIDADE);
    }

    private void exigirOrigem(HttpServletRequest pedido) {
        if (!origem.aceita(pedido.getHeader("Origin"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private static void exigirVersao(List<Documento> documentos, String esperada) {
        if (!resumo(documentos).equals(esperada)) throw ServicoColetaAssineAi.versaoAlterada();
    }

    private static String resumo(List<Documento> documentos) {
        return ServicoColetaAssineAi.resumoVersao(documentos.stream().map(Documento::chave).toList());
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Convite indisponível.");
    }

    private static String dispositivo(HttpServletRequest pedido) {
        String valor = pedido.getHeader("User-Agent");
        return valor != null && valor.length() > 512 ? valor.substring(0, 512) : valor;
    }

    private static <T> ResponseEntity<T> resposta(T dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }

    private static ResponseEntity<byte[]> arquivo(MediaType tipo, byte[] dados) {
        return ResponseEntity.ok().contentType(tipo).cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer").body(dados);
    }

    private record Convite(UUID assinatura, String titulo, String empresa, UUID signatario, String nome, String email,
            String papel, String representado, String fundamento, boolean assinado, boolean finalizado, String recusadoEm) {}
    private record Documento(String nome, int inicio, int fim, String chave) {}
    record Codigo(String codigo) {}
    record Recusa(String motivo) {}
    record Entrada(String nomeEmpresa, String emailMascarado, boolean envioDisponivel, long segundosParaReenvio,
            boolean autenticado, String expiraEm, String avisoPrivacidade) {}
    record Campo(int pagina, String tipo, double posicaoX, double posicaoY, double largura, double altura, boolean obrigatorio) {}
    record Faixa(String nome, int paginaInicio, int paginaFim) {}
    record Leitura(String nomeEmpresa, String nomeDocumento, String nomeSignatario, String emailSignatario,
            String papel, String representado, String fundamentoRepresentacao, boolean assinado, boolean finalizado,
            String recusadoEm, int paginas, String resumoDocumento, String textoAceite, String avisoPrivacidade,
            List<Campo> campos, List<Faixa> documentos) {}
}
