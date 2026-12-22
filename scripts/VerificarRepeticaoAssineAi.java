package com.afirma.assina;

import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

// Exclusivo para o banco descartável qa291. Execute com -ea e o mesmo diretório entre processos.
public class VerificarRepeticaoAssineAi {
    static final Path DIR = Path.of("/build/qa291");
    static final UUID ID = UUID.fromString("ace00000-0000-4000-8000-000000000291");
    static final List<String> CHAVES = List.of("A".repeat(43), "B".repeat(43));
    static final DriverManagerDataSource FONTE = new DriverManagerDataSource("jdbc:postgresql://127.0.0.1/qa291","postgres","");
    static final JdbcTemplate DB = new JdbcTemplate(FONTE);
    static final ObjectMapper JSON = new ObjectMapper();
    static ServicoPreparacaoAssineAi servico;

    record Pdf(byte[] dados) implements MultipartFile {
        public String getName() { return "pdfs"; }
        public String getOriginalFilename() { return "teste.pdf"; }
        public String getContentType() { return "application/pdf"; }
        public boolean isEmpty() { return false; }
        public long getSize() { return dados.length; }
        public byte[] getBytes() { return dados; }
        public InputStream getInputStream() { return new ByteArrayInputStream(dados); }
        public void transferTo(File destino) throws IOException { Files.write(destino.toPath(),dados); }
    }

    static ServicoEnvelopes.SignatarioNovo pessoa(String nome, int doc, double x) {
        var campo = new ServicoEnvelopes.CampoNovo(CampoAssinatura.Tipo.ASSINATURA,1,x,.2,.2,.1,doc,null,null);
        return new ServicoEnvelopes.SignatarioNovo(nome,nome+"@example.invalid",null,null,null,null,
                List.of(campo),List.of("tela"),doc==0 ? List.of("email") : List.of(),"EM_NOME_PROPRIO","","");
    }

    static void executar(String caso) throws Exception {
        var ana = pessoa(caso.equals("pessoa") ? "bia" : "ana",0,caso.equals("campo") ? .4 : .1);
        var leo = pessoa("leo",1,.1);
        var pedido = new ServicoLoteAssinatura.Pedido("QA","Ensaio",caso.equals("ordem") ? List.of(leo,ana) : List.of(ana,leo),
                List.of(new ServicoLoteAssinatura.DocumentoNovo("A"),new ServicoLoteAssinatura.DocumentoNovo("B")),null,null,ID);
        var a = new Pdf(Files.readAllBytes(DIR.resolve("a.pdf")));
        var b = new Pdf(Files.readAllBytes(DIR.resolve("b.pdf")));
        List<MultipartFile> pdfs = caso.equals("pdf") ? List.of(b,a) : List.of(a,b);
        var sessao = new SessaoPasskey.Acesso(caso.equals("criador") ? 2 : 1,Instant.MAX);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(FONTE));
        try {
            var resposta = tx.execute(s -> {
                try { return servico.criar(pedido,pdfs,caso.equals("chaves") ? CHAVES.reversed() : CHAVES,sessao); }
                catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new IllegalStateException(e); }
            });
            assert caso.equals("igual") && ID.equals(resposta.identificador()) : caso;
            assert resposta.convites().stream().map(ServicoPreparacaoAssineAi.Convite::token).toList().equals(CHAVES);
        } catch (ResponseStatusException erro) {
            if (caso.equals("igual") || erro.getStatusCode().value()!=409) throw erro;
        }
    }

    public static void main(String[] args) throws Exception {
        if (!VerificarRepeticaoAssineAi.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        if (args[0].equals("preparar")) {
            assert DB.queryForObject("SELECT count(*) FROM \"AssineAi\"",Integer.class)==0;
            for (String nome : List.of("a","b")) try (var pdf = new PDDocument()) {
                pdf.addPage(new PDPage());
                if (nome.equals("b")) pdf.addPage(new PDPage());
                pdf.save(DIR.resolve(nome+".pdf").toFile());
            }
            return;
        }
        var env = new StandardEnvironment();
        env.setActiveProfiles("local-test");
        var segredos = new SegredosAssinatura(env);
        var pedidos = new ServicoPedidosAssinatura(DB,segredos,JSON);
        var historico = new HistoricoAssineAi(DB,JSON);
        var canal = new CanalConvite() {
            public String impedimento(){ return ""; }
            public void enviar(String email,String chave){ throw new AssertionError(); }
        };
        var fila = new FilaConvites(new RepositorioEntregas(DB,historico),pedidos,segredos,Optional.of(canal));
        var arquivos = new ArmazenamentoMinio(env) {
            public boolean ativo(){ return true; }
            public String guardar(UUID id,String versao,byte[] pdf) {
                try { return Files.createTempFile(DIR,"objeto-",".bin").toString(); }
                catch (IOException e) { throw new UncheckedIOException(e); }
            }
        };
        var regras = new RegrasNegocio(DB) {
            ModeloAssinatura modeloAssinatura(){ return new ModeloAssinatura(ID,"1","teste"); }
        };
        servico = new ServicoPreparacaoAssineAi(DB,new ValidadorPedidoAssinatura(null),new ServicoCamposPdf(),
                arquivos,JSON,historico,regras,new RepositorioPreparacaoAssineAi(DB),fila);
        executar("igual");
        if (args[0].equals("conferir")) {
            for (String caso : List.of("pdf","campo","ordem","pessoa","criador","chaves")) executar(caso);
            for (var tabela : Map.of("AssineAi",1,"AssineAiDocumentos",2,"AssineAiSignatarios",2,"AssineAiEntregas",1).entrySet())
                assert DB.queryForObject("SELECT count(*) FROM \""+tabela.getKey()+"\"",Integer.class).equals(tabela.getValue());
            try (var itens = Files.list(DIR)) { assert itens.filter(p -> p.toString().endsWith(".bin")).count()==2; }
        }
        var dados = Map.of("tipoDocumento","PDF","formalidades","sim","nomeEmpresa","QA","nomeDocumento","A",
                "poderes","sim","paginaPersonalizada",false);
        byte[] pdf = Files.readAllBytes(DIR.resolve("a.pdf"));
        var resumo = pedidos.resumir(dados,pdf,null,null);
        var antigo = Map.of("dados",dados,"pdf",SegredosAssinatura.resumo(pdf),"certificado","","imagem","");
        String anterior = SegredosAssinatura.resumo(JSON.writeValueAsBytes(antigo));
        assert pedidos.corresponde(resumo,anterior);
        Path referencia = DIR.resolve("legado.txt");
        if (args[0].equals("legado")) {
            Files.write(referencia,List.of(anterior,resumo.valor()));
        } else if (args[0].equals("conferir")) {
            var original = Files.readAllLines(referencia);
            assert pedidos.corresponde(resumo,original.getFirst());
            assert resumo.valor().equals(original.getLast());
            var alterado = pedidos.resumir(dados,Files.readAllBytes(DIR.resolve("b.pdf")),null,null);
            assert !pedidos.corresponde(alterado,original.getFirst());
        }
        System.out.println("OK "+args[0]);
    }
}
