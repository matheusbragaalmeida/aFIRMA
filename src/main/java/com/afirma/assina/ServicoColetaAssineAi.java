package com.afirma.assina;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
class ServicoColetaAssineAi {
    static final String ACEITE = "Li os documentos apresentados e concordo em assiná-los eletronicamente.";
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ServicoColetaAssineAi.class);
    private final JdbcTemplate banco;
    private final TransicoesOperaton transicoes;
    private final ArmazenamentoMinio arquivos;
    private final ServicoCamposPdf pdfs;
    private final HistoricoAssineAi historico;
    private final ObjectMapper json;
    private final CofreCertificadoEmpresa cofre;
    private final ServicoAssinaturaPdf assinador;

    ServicoColetaAssineAi(JdbcTemplate banco, TransicoesOperaton transicoes, ArmazenamentoMinio arquivos, ServicoCamposPdf pdfs,
            HistoricoAssineAi historico, ObjectMapper json, CofreCertificadoEmpresa cofre, ServicoAssinaturaPdf assinador) {
        this.banco = banco;
        this.transicoes = transicoes;
        this.arquivos = arquivos;
        this.pdfs = pdfs;
        this.historico = historico;
        this.json = json;
        this.cofre = cofre;
        this.assinador = assinador;
    }

    void avancarConvite(UUID assinatura, UUID signatario, boolean autenticado) {
        transicoes.acesso(assinatura, signatario, autenticado);
    }

    @Transactional
    void registrarAcesso(UUID assinatura, UUID signatario, String ip, String dispositivo) {
        banco.update("""
            UPDATE "AssineAiSignatarios" SET "SignatarioUltimoAcessoEm" = now(),
                "SignatarioQuantidadeAcessos" = "SignatarioQuantidadeAcessos" + 1
            WHERE "SignatarioId" = ?
            """, signatario);
        historico.registrar(assinatura, signatario, "CONVITE_ABERTO", null, null, ip, dispositivo, null);
    }

    @Transactional(rollbackFor = Exception.class)
    void assinar(String token, boolean aceitou, MultipartFile assinatura, MultipartFile rubrica,
            String versao, String ip, String dispositivo, Map<String, Object> localizacao) throws Exception {
        if (!aceitou) throw erro("Confirme que leu e aceita assinar os documentos.");
        if (!token.matches("[A-Za-z0-9_-]{43}")) throw indisponivel();
        var acesso = banco.query("""
            SELECT a."AssineAiId", s."SignatarioId", s."SignatarioAssinadoEm" IS NOT NULL, g."GlobalId"
            FROM "AssineAiSignatarios" s JOIN "AssineAi" a USING ("AssineAiId")
            LEFT JOIN "GLOBAL" g ON a."AssineAiCriador" = 'firma:' || g."GlobalId"
            WHERE s."SignatarioResumoConvite" = ? AND s."SignatarioConviteExpiraEm" > now()
                AND a."AssineAiExpiraEm" > now() AND a."AssineAiCanceladaEm" IS NULL
                AND a."AssineAiExcluidaEm" IS NULL AND s."SignatarioRecusadoEm" IS NULL
            FOR UPDATE OF a, s
            """, (linha, indice) -> new Acesso(linha.getObject(1, UUID.class), linha.getObject(2, UUID.class),
                linha.getBoolean(3), linha.getObject(4, Integer.class)), SegredosAssinatura.resumo(token))
                .stream().findFirst().orElseThrow(ServicoColetaAssineAi::indisponivel);
        if (acesso.assinado()) return;
        transicoes.registrar(acesso.assinatura(), "Ler", null, acesso.signatario());

        var documentos = banco.query("""
            SELECT "DocumentoId", COALESCE("DocumentoAtualChaveMinio", "DocumentoOriginalChaveMinio"),
                "DocumentoColecaoDeDivArrastavel", "DocumentoHashDoPDFOriginal"
            FROM "AssineAiDocumentos" WHERE "AssineAiId" = ? ORDER BY "DocumentoOrdem"
            """, (linha, indice) -> new Documento(linha.getObject(1, UUID.class),
                linha.getString(2), linha.getString(3), linha.getString(4)), acesso.assinatura());
        if (!resumoVersao(documentos.stream().map(Documento::chaveAtual).toList()).equals(versao)) throw versaoAlterada();
        var marcas = new HashMap<UUID, List<CampoAssinatura>>();
        for (var documento : documentos) {
            List<Campo> todos = json.readValue(documento.campos(), new TypeReference<List<Campo>>() {});
            var campos = todos.stream().filter(item -> acesso.signatario().equals(item.signatario())).map(item -> {
                var campo = item.campo();
                var posicao = new CampoAssinatura(UUID.randomUUID(), acesso.signatario(), campo.tipo(), campo.pagina(),
                        campo.posicaoX(), campo.posicaoY(), campo.largura(), campo.altura());
                posicao.setRotacao(campo.rotacao());
                return posicao;
            }).toList();
            if (!campos.isEmpty()) marcas.put(documento.id(), campos);
        }
        if (marcas.isEmpty()) throw erro("Não há campos atribuídos a este convite.");
        boolean usaRubrica = usaTipo(marcas, CampoAssinatura.Tipo.RUBRICA);
        boolean usaAssinatura = usaTipo(marcas, CampoAssinatura.Tipo.ASSINATURA);
        byte[] desenho = usaAssinatura ? desenho(assinatura, "assinatura") : null;
        byte[] desenhoRubrica = usaRubrica ? desenho(rubrica, "rubrica") : null;

        var gravados = new ArrayList<String>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) return;
                for (String chave : gravados) {
                    try { arquivos.remover(chave); }
                    catch (IllegalStateException erro) { LOG.warn("Falha ao limpar arquivo de coleta revertida", erro); }
                }
            }
        });
        String chaveAssinatura = guardarDesenho(acesso.assinatura(), "traco-assinatura", desenho, gravados);
        String chaveRubrica = guardarDesenho(acesso.assinatura(), "traco-rubrica", desenhoRubrica, gravados);
        var dadosDocumentos = new ArrayList<Map<String, String>>();
        for (var documento : documentos) {
            var campos = marcas.get(documento.id());
            if (campos == null) continue;
            var marcasPdf = campos.stream().map(campo -> new ServicoCamposPdf.Marca(campo, null,
                    campo.getTipo() == CampoAssinatura.Tipo.RUBRICA ? desenhoRubrica : desenho)).toList();
            byte[] resultado = pdfs.aplicar(arquivos.ler(documento.chaveAtual()), marcasPdf);
            String chave = arquivos.guardar(acesso.assinatura(), "assinado", resultado);
            gravados.add(chave);
            banco.update("""
                UPDATE "AssineAiDocumentos" SET "DocumentoAtualChaveMinio" = ? WHERE "DocumentoId" = ?
                """, chave, documento.id());
            dadosDocumentos.add(Map.of("id", documento.id().toString(), "sha256", SegredosAssinatura.resumo(resultado)));
        }

        String originais = String.join(",", documentos.stream().map(Documento::hashOriginal).toList());
        String resumo = documentos.size() == 1 ? originais : SegredosAssinatura.resumo(originais);
        banco.update("""
            UPDATE "AssineAiSignatarios"
            SET "SignatarioAssinadoEm" = now(), "SignatarioAutenticadoEm" = now(), "SignatarioStatus" = 'ASSINADO',
                "SignatarioAutenticadoVia" = 'EMAIL', "SignatarioTextoAceite" = ?,
                "SignatarioIp" = ?, "SignatarioDispositivo" = ?, "SignatarioResumoDocumentoAceito" = ?,
                "SignatarioAssinaturaChaveMinio" = ?, "SignatarioRubricaChaveMinio" = ?
            WHERE "SignatarioId" = ?
            """, ACEITE, ip, dispositivo, versao, chaveAssinatura, chaveRubrica, acesso.signatario());
        historico.registrar(acesso.assinatura(), acesso.signatario(), "ASSINATURA_REGISTRADA", "ASSINADO",
                null, ip, dispositivo, Map.of("aceite", ACEITE, "hashOriginais", resumo, "versaoApresentada", versao,
                    "documentos", dadosDocumentos, "localizacao", localizacao));

        boolean pendente = Boolean.TRUE.equals(banco.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM "AssineAiSignatarios"
                WHERE "AssineAiId" = ? AND "SignatarioAssinadoEm" IS NULL)
            """, Boolean.class, acesso.assinatura()));
        transicoes.registrar(acesso.assinatura(), "Ler", pendente ? "ASSINADO" : "FINALIZADO", acesso.signatario());
        if (!pendente) {
            concluirDocumentos(acesso, gravados);
            banco.update("""
                UPDATE "AssineAi"
                SET "AssineAiFinalizadaEm" = now(), "AssineAiStatus" = 'FINALIZADO',
                    "AssineAiQuantidadeDocumentoAssinado" = ?
                WHERE "AssineAiId" = ?
                """, documentos.size(), acesso.assinatura());
            historico.registrar(acesso.assinatura(), null, "ASSINATURA_FINALIZADA", "FINALIZADO",
                    null, Map.of("documentos", documentos.size()));
        }
    }

    private void concluirDocumentos(Acesso acesso, List<String> gravados) throws Exception {
        var encontrado = acesso.criador() == null
                ? java.util.Optional.<CertificadoConfiguradoEmpresa.Material>empty() : cofre.carregarGlobal(acesso.criador());
        if (encontrado.isEmpty()) {
            banco.update("""
                    UPDATE "AssineAiDocumentos" SET "DocumentoAssinadoChaveMinio" = "DocumentoAtualChaveMinio"
                    WHERE "AssineAiId" = ?
                    """, acesso.assinatura());
            return;
        }
        try (var material = encontrado.orElseThrow()) {
            var documentos = banco.query("""
                    SELECT "DocumentoId", "DocumentoAtualChaveMinio"
                    FROM "AssineAiDocumentos" WHERE "AssineAiId" = ? ORDER BY "DocumentoOrdem"
                    """, (linha, indice) -> new DocumentoFinal(linha.getObject(1, UUID.class), linha.getString(2)),
                    acesso.assinatura());
            for (var documento : documentos) {
                byte[] pdf = assinador.assinar(arquivos.ler(documento.chave()), material.dados(), material.senha(),
                        material.permitirVencido());
                String chave = arquivos.guardar(acesso.assinatura(), "certificado", pdf);
                gravados.add(chave);
                banco.update("""
                        UPDATE "AssineAiDocumentos" SET "DocumentoAssinadoChaveMinio" = ? WHERE "DocumentoId" = ?
                        """, chave, documento.id());
                historico.registrar(acesso.assinatura(), null, "SELO_CERTIFICADO_APLICADO", "ASSINADO",
                        "firma:" + acesso.criador(), Map.of("documento", documento.id().toString(),
                                "titular", material.titular().titular(), "numeroSerie", material.titular().numeroSerie(),
                                "sha256", SegredosAssinatura.resumo(pdf)));
            }
        }
    }

    private record DocumentoFinal(UUID id, String chave) {}

    @Transactional
    void recusar(UUID assinatura, UUID signatario, String motivo, String ip, String dispositivo) {
        String texto = motivo == null ? "" : motivo.strip();
        if (texto.length() > 500) throw erro("O motivo deve ter até 500 caracteres.");
        int fechadas = banco.update("""
            UPDATE "AssineAi" a SET "AssineAiStatus" = 'RECUSADO', "AssineAiCanceladaEm" = now()
            WHERE a."AssineAiId" = ? AND a."AssineAiCanceladaEm" IS NULL AND a."AssineAiFinalizadaEm" IS NULL
                AND a."AssineAiExcluidaEm" IS NULL AND a."AssineAiExpiraEm" > now()
                AND EXISTS (SELECT 1 FROM "AssineAiSignatarios" s WHERE s."SignatarioId" = ?
                    AND s."AssineAiId" = a."AssineAiId" AND s."SignatarioAssinadoEm" IS NULL)
            """, assinatura, signatario);
        if (fechadas == 0) throw indisponivel();
        transicoes.registrar(assinatura, "Ler", "RECUSADO", signatario);
        int recusadas = banco.update("""
            UPDATE "AssineAiSignatarios" SET "SignatarioRecusadoEm" = now(), "SignatarioMotivoRecusa" = ?,
                "SignatarioStatus" = 'RECUSADO' WHERE "SignatarioId" = ? AND "SignatarioAssinadoEm" IS NULL
            """, texto, signatario);
        if (recusadas == 0) throw indisponivel();
        historico.registrar(assinatura, signatario, "ASSINATURA_RECUSADA", "RECUSADO", null, ip, dispositivo,
                Map.of("motivo", texto));
    }

    static String resumoVersao(List<String> chaves) {
        return SegredosAssinatura.resumo(String.join("\n", chaves));
    }

    static ResponseStatusException versaoAlterada() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "O documento foi atualizado. Recarregue e confira a nova versão.");
    }

    private String guardarDesenho(UUID assinatura, String tipo, byte[] desenho, List<String> gravados) {
        if (desenho == null) return null;
        String chave = arquivos.guardarImagem(assinatura, tipo, desenho);
        gravados.add(chave);
        return chave;
    }

    private static boolean usaTipo(Map<UUID, List<CampoAssinatura>> marcas, CampoAssinatura.Tipo tipo) {
        return marcas.values().stream().flatMap(List::stream).anyMatch(campo -> campo.getTipo() == tipo);
    }

    private static byte[] desenho(MultipartFile arquivo, String nome) throws IOException {
        if (arquivo == null || arquivo.isEmpty() || arquivo.getSize() > 512 * 1024) {
            throw erro("Informe uma " + nome + " em PNG de até 512 KB.");
        }
        byte[] dados = arquivo.getBytes();
        try (var entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(dados))) {
            var leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) throw erro("Desenho inválido.");
            var leitor = leitores.next();
            try {
                leitor.setInput(entrada);
                int largura = leitor.getWidth(0);
                int altura = leitor.getHeight(0);
                if (!"png".equalsIgnoreCase(leitor.getFormatName()) || largura > 1200 || altura > 600) {
                    throw erro("Use PNG com até 1200 por 600 pixels.");
                }
                var imagem = leitor.read(0);
                for (int y = 0; y < altura; y++) for (int x = 0; x < largura; x++) {
                    int pixel = imagem.getRGB(x, y);
                    if ((pixel >>> 24) > 0 && (pixel & 0xffffff) < 0xf0f0f0) return dados;
                }
                throw erro("O desenho está vazio.");
            } finally {
                leitor.dispose();
            }
        }
    }

    private static ResponseStatusException erro(String mensagem) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Convite indisponível.");
    }

    private record Acesso(UUID assinatura, UUID signatario, boolean assinado, Integer criador) {}
    private record Documento(UUID id, String chaveAtual, String campos, String hashOriginal) {}
    private record Campo(UUID signatario, ServicoEnvelopes.CampoNovo campo) {}
}
