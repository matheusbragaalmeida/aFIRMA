package com.afirma.assina;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
class ServicoPreparacaoAssineAi {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ServicoPreparacaoAssineAi.class);
    private static final long LIMITE_LOTE = 20L * 1024 * 1024;
    private final FilaConvites fila;
    private final JdbcTemplate banco;
    private final TransicoesOperaton transicoes;
    private final ValidadorPedidoAssinatura validador;
    private final ServicoCamposPdf pdfs;
    private final ArmazenamentoMinio arquivos;
    private final ObjectMapper json;
    private final HistoricoAssineAi historico;
    private final RegrasNegocio regras;
    private final ExecucaoOperaton motor;
    private final RepositorioPreparacaoAssineAi repositorio;

    ServicoPreparacaoAssineAi(JdbcTemplate banco, TransicoesOperaton transicoes, ValidadorPedidoAssinatura validador, ServicoCamposPdf pdfs,
            ArmazenamentoMinio arquivos, ObjectMapper json, HistoricoAssineAi historico, RegrasNegocio regras,
            RepositorioPreparacaoAssineAi repositorio, FilaConvites fila, ExecucaoOperaton motor) {
        this.motor = motor;
        this.fila = fila;
        this.banco = banco;
        this.transicoes = transicoes;
        this.validador = validador;
        this.pdfs = pdfs;
        this.arquivos = arquivos;
        this.json = json;
        this.historico = historico;
        this.regras = regras;
        this.repositorio = repositorio;
    }

    void descartar(UUID id, SessaoPasskey.Acesso acesso) {
        motor.descartar(id, acesso.usuario());
    }

    void passo(UUID id, SessaoPasskey.Acesso acesso, int de, int para) {
        motor.passo(id, acesso.usuario(), de, para);
    }

    void iniciar(UUID id, SessaoPasskey.Acesso acesso) {
        motor.abrir(id, acesso.usuario(), regras.modeloAssinatura().id());
    }

    Map<String, Object> recursos(SessaoPasskey.Acesso acesso) {
        var cadastro = repositorio.buscarCadastro(acesso.usuario());
        var empresa = Map.of("EmpresaNome", "aFIRMA", "EmpresaEmail", cadastro.email(),
                "EmpresaResponsavelNome", cadastro.nome() + " " + cadastro.sobrenome());
        return Map.of("empresa", empresa, "usuario", cadastro.email(),
                "entregaDisponivel", fila.impedimento().isEmpty(), "motivoEmail", fila.impedimento(), "whatsappDisponivel", false, "smsDisponivel", false);
    }

    @Transactional(rollbackFor = Exception.class)
    Criado criar(ServicoLoteAssinatura.Pedido pedido, List<MultipartFile> uploads, List<String> chaves,
            SessaoPasskey.Acesso acesso) throws Exception {
        if (pedido == null || pedido.idRequisicao() == null || pedido.empresaParticipante() || uploads.isEmpty() || uploads.size() > 10
                || pedido.documentos() == null || pedido.documentos().size() != uploads.size()
                || pedido.documentos().stream().anyMatch(java.util.Objects::isNull)
                || pedido.signatarios() == null || pedido.signatarios().isEmpty() || pedido.signatarios().size() > 100
                || pedido.signatarios().size() != chaves.size()) {
            throw erro("Informe de 1 a 10 PDFs e de 1 a 100 signatários.");
        }
        if (chaves.stream().anyMatch(chave -> chave == null || !chave.matches("[A-Za-z0-9_-]{43}"))
                || new HashSet<>(chaves).size() != chaves.size()) throw erro("Chaves de convite inválidas.");

        UUID id = pedido.idRequisicao();
        String criador = acesso.identidade();
        var documentos = new ArrayList<Documento>();
        long bytes = 0;
        int fim = 0;
        for (var upload : uploads) {
            byte[] pdf = validador.validarPdfParaPreparacao(upload);
            bytes += pdf.length;
            int paginas = pdfs.paginas(pdf);
            if (bytes > LIMITE_LOTE || fim + paginas > 100) throw erro("O conjunto deve ter até 20 MB e 100 páginas.");
            documentos.add(new Documento(pdf, fim + 1, fim + paginas, new ArrayList<>()));
            fim += paginas;
        }

        var originais = documentos.stream().map(doc -> SegredosAssinatura.resumo(doc.pdf())).toList();
        var convitesRecebidos = chaves.stream().map(SegredosAssinatura::resumo).toList();
        String resumo = SegredosAssinatura.resumo(json.writeValueAsBytes(List.of(pedido, originais, convitesRecebidos)));
        var agora = OffsetDateTime.now(ZoneOffset.UTC);
        var expira = agora.plusDays(7);
        var regra = motor.vincular(id, acesso.usuario());
        int incluido = banco.update("""
            INSERT INTO "AssineAi" ("AssineAiId", "AssineAiNome", "AssineAiNomeEmpresa", "AssineAiNomeDocumento",
                "AssineAiCriador", "AssineAiCriadaEm", "AssineAiExpiraEm", "AssineAiStatus",
                "AssineAiQuantidadeDocumentoAssinado", "AssineAiRegraPublicacaoId")
            VALUES (?, ?, ?, ?, ?, ?, ?, 'AGUARDANDO_ASSINATURA', 0, ?) ON CONFLICT ("AssineAiId") DO NOTHING
            """, id, texto(pedido.nomeAssinatura(), 255), texto(pedido.nomeEmpresa(), 120),
                texto(pedido.documentos().getFirst().nome(), 255), criador, agora, expira, regra.id());
        if (incluido == 0) {
            repositorio.conferirRepeticao(pedido, criador, originais, convitesRecebidos, resumo, json);
            return convites(id, criador, chaves);
        }

        historico.registrar(id, null, "ASSINATURA_CRIADA", "AGUARDANDO_ASSINATURA", criador,
                Map.of("bpmn", regra.bpmn(), "versaoRegra", regra.versao(), "resumoPedidoV1", resumo));
        if (!arquivos.ativo()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MinIO indisponível.");
        int totalCampos = 0;
        for (int i = 0; i < pedido.signatarios().size(); i++) {
            var pessoa = pedido.signatarios().get(i);
            boolean enviar = pessoa != null && List.of("email").equals(pessoa.formaDeNotificacao());
            if (enviar && !fila.impedimento().isEmpty()) throw erro(fila.impedimento());
            if (pessoa == null || pessoa.campos() == null || pessoa.campos().isEmpty()
                    || !List.of("tela").equals(pessoa.formaDeAutenticacao())
                    || (!enviar && pessoa.formaDeNotificacao() != null && !pessoa.formaDeNotificacao().isEmpty())
                    || (pessoa.observadores() != null && !pessoa.observadores().isEmpty())) {
                throw erro("Informe os campos e selecione assinatura na tela com link manual ou e-mail.");
            }
            totalCampos += pessoa.campos().size();
            if (totalCampos > 100) throw erro("Limite de 100 campos por assinatura.");
            UUID signatario = UUID.randomUUID();
            for (var campo : pessoa.campos()) {
                if (campo == null || campo.tipo() == null || campo.documento() == null
                        || campo.documento() < 0 || campo.documento() >= documentos.size()) {
                    throw erro("Documento ou campo de assinatura inválido.");
                }
                if (campo.tipo() != CampoAssinatura.Tipo.ASSINATURA && campo.tipo() != CampoAssinatura.Tipo.RUBRICA)
                    throw erro("Use assinatura ou rubrica neste fluxo de convite manual.");
                var documento = documentos.get(campo.documento());
                var posicao = new CampoAssinatura(UUID.randomUUID(), signatario, campo.tipo(), campo.pagina(),
                        campo.posicaoX(), campo.posicaoY(), campo.largura(), campo.altura());
                posicao.setRotacao(campo.rotacao());
                pdfs.validar(posicao, documento.fim() - documento.inicio() + 1);
                documento.campos().add(new Campo(signatario, campo));
            }
            String email = texto(pessoa.email(), 254);
            if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw erro("Informe um e-mail válido.");
            banco.update("""
                INSERT INTO "AssineAiSignatarios" ("SignatarioId", "AssineAiId", "SignatarioNome", "SignatarioEmail",
                    "SignatarioCPF", "SignatarioRG", "SignatarioWhatsApp", "SignatarioQualificacao", "SignatarioPapel",
                    "SignatarioRepresentado", "SignatarioFundamentoRepresentacao", "SignatarioFormasAutenticacao",
                    "SignatarioFormasNotificacao", "SignatarioResumoConvite", "SignatarioConviteExpiraEm",
                    "SignatarioStatus", "SignatarioCriadoEm")
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDENTE', ?)
                """, signatario, id, texto(pessoa.nome(), 255), email, pessoa.cpf(), pessoa.rg(), pessoa.whatsapp(),
                    pessoa.qualificacao(), pessoa.papel(), pessoa.representado(), pessoa.fundamentoRepresentacao(),
                    new SqlArrayValue("text", "tela"), enviar ? new SqlArrayValue("text", "email") : new SqlArrayValue("text"),
                    SegredosAssinatura.resumo(chaves.get(i)), expira, agora);
            historico.registrar(id, signatario, "CONVITE_GERADO", "PENDENTE", criador, null);
            if (enviar) {
                if (email.matches(".*[,;<>].*")) throw erro("Informe um único endereço por signatário.");
                fila.solicitar(id, signatario, email, chaves.get(i));
            }
        }
        if (documentos.stream().anyMatch(documento -> documento.campos().isEmpty())) {
            throw erro("Posicione ao menos um campo em cada documento.");
        }

        var chavesGravadas = new ArrayList<String>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) return;
                for (String chave : chavesGravadas) {
                    try { arquivos.remover(chave); }
                    catch (IllegalStateException erro) { LOG.warn("Falha ao limpar arquivo de assinatura revertida", erro); }
                }
            }
        });
        for (int i = 0; i < documentos.size(); i++) {
            var documento = documentos.get(i);
            String original = arquivos.guardar(id, "original", documento.pdf());
            chavesGravadas.add(original);
            banco.update("""
                INSERT INTO "AssineAiDocumentos" ("DocumentoId", "AssineAiId", "DocumentoTitulo", "DocumentoOrdem",
                    "DocumentoPaginaInicio", "DocumentoPaginaFim", "DocumentoOriginalChaveMinio",
                    "DocumentoColecaoDeDivArrastavel", "DocumentoHashDoPDFOriginal", "DocumentoCriadoEm")
                VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
                """, UUID.randomUUID(), id, texto(pedido.documentos().get(i).nome(), 255), i + 1,
                    documento.inicio(), documento.fim(), original, json.writeValueAsString(documento.campos()),
                    originais.get(i), agora);
        }
        transicoes.registrar(id, "Finalizar", "GRAVADO", null);
        return convites(id, criador, chaves);
    }

    private Criado convites(UUID id, String criador, List<String> chaves) {
        var convites = new ArrayList<Convite>();
        for (String chave : chaves) {
            var pessoas = banco.query("""
                SELECT s."SignatarioNome", s."SignatarioEmail", 'email'=ANY(s."SignatarioFormasNotificacao")
                FROM "AssineAiSignatarios" s JOIN "AssineAi" a USING ("AssineAiId")
                WHERE a."AssineAiId" = ? AND a."AssineAiCriador" = ? AND a."AssineAiExcluidaEm" IS NULL
                    AND s."SignatarioResumoConvite" = ?
                """, (linha, indice) -> new Convite(linha.getString(1), linha.getString(2), chave, linha.getBoolean(3)),
                    id, criador, SegredosAssinatura.resumo(chave));
            if (pessoas.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Pedido de assinatura já utilizado.");
            convites.add(pessoas.getFirst());
        }
        return new Criado(id, convites);
    }

    private static String texto(String valor, int limite) {
        if (valor == null || valor.isBlank() || valor.length() > limite)
            throw erro("Preencha os campos obrigatórios e confira o tamanho.");
        return valor.strip();
    }

    private static ResponseStatusException erro(String mensagem) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }

    private record Documento(byte[] pdf, int inicio, int fim, List<Campo> campos) {}
    record Campo(UUID signatario, ServicoEnvelopes.CampoNovo campo) {}
    record Convite(String nome, String email, String token, boolean envioSolicitado) {}
    record Criado(UUID identificador, List<Convite> convites) {}
}
