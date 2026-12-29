package com.afirma.assina;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class FontesBpmn implements WebMvcConfigurer {
    private record Entrada(String arquivo, String trecho) {}
    record Fonte(String arquivo, String conteudo, int linha, String trecho) {}

    private static final String WIZARD = "static/js/preparar-assinaturas.js";
    private static final String SERVICO = "fontes-bpmn/ServicoPreparacaoAssineAi.java";
    private static final String SQL = "db/estrutura-assineai.sql";
    private static final Map<String, Entrada> FONTES = Map.ofEntries(
            Map.entry("c01", new Entrada(WIZARD, "function desenharCampos(")),
            Map.entry("c02", new Entrada(WIZARD, "function atualizarDocumentos(")),
            Map.entry("c03", new Entrada(WIZARD, "function atualizarSignatarios(")),
            Map.entry("c08", new Entrada(WIZARD, "function avancarParaFinalizar(")),
            Map.entry("c04", new Entrada(SERVICO, "Criado criar(")),
            Map.entry("c05", new Entrada("fontes-bpmn/FilaConvites.java", "void solicitar(")),
            Map.entry("c06", new Entrada("fontes-bpmn/AcessoConviteAssineAi.java", "class AcessoConviteAssineAi")),
            Map.entry("c07", new Entrada("fontes-bpmn/ServicoCamposPdf.java", "class ServicoCamposPdf")),
            Map.entry("d01", new Entrada(WIZARD, "const signatarios =")),
            Map.entry("d02", new Entrada(WIZARD, "const documentos =")),
            Map.entry("d03", new Entrada(WIZARD, "assineai-preparacao")),
            Map.entry("d04", new Entrada(SQL, "AssineAiDocumentos")),
            Map.entry("d05", new Entrada(SQL, "AssineAiSignatarios")),
            Map.entry("d06", new Entrada(SERVICO, "Criado convites(")),
            Map.entry("d08", new Entrada(WIZARD, "signatario.campos.push")),
            Map.entry("d07", new Entrada(SQL, "DocumentoColecaoDeDivArrastavel")));

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registro) {
        registro.addResourceHandler("/js/monaco/vs/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/monaco-editor/0.52.2/min/vs/");
    }

    static Fonte ler(String etapa, String recurso, CatalogoBpmn catalogo) {
        Entrada entrada = FONTES.get(recurso);
        if (entrada == null || !catalogo.valido(etapa, recurso, 1))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        try {
            String codigo = new ClassPathResource(entrada.arquivo()).getContentAsString(StandardCharsets.UTF_8);
            int indice = codigo.indexOf(entrada.trecho());
            if (indice < 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Referência indisponível.");
            int linha = 1 + (int) codigo.substring(0, indice).chars().filter(c -> c == 10).count();
            String caminho = entrada.arquivo().startsWith("fontes-bpmn/")
                    ? "src/main/java/com/afirma/assina/" + entrada.arquivo().substring("fontes-bpmn/".length())
                    : "src/main/resources/" + entrada.arquivo();
            return new Fonte(caminho, codigo, linha, entrada.trecho());
        } catch (IOException falha) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fonte ausente nesta instalação.");
        }
    }
}
