package com.afirma.assina;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.stream.Collectors;
import org.w3c.dom.Element;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
final class CatalogoBpmn {
    record Recurso(String id, int versao, String grupo, String tipo, String nome, String local,
                   String permissao, boolean disponivel, List<String> etapas) {
        Recurso { etapas = nos(id, etapas); }
    }
    private final List<Recurso> recursos = new ArrayList<>();
    private static final String PAGINA = "templates/paginas/assinaturas/preparar-assinaturas.html";
    private static final String SCRIPT = "static/js/preparar-assinaturas.js";

    CatalogoBpmn() {
        incluir("t01", "Telas", "Rota", "Nova Assinatura", "/preparar-assinaturas",
                ControlePaginaAssinatura.class, "Preparar");
        tela("t02", "Etapa", "Signatários", "step-1-signatarios");
        tela("t03", "Etapa", "Documentos", "step-2-documentos");
        tela("t04", "Etapa", "Campos", "step-3-campos");
        tela("t06", "Etapa", "Finalizar", "step-4-finalizar");
        script("c08", "Código", "Função", "Finalizar", "function avancarParaFinalizar(");
        tela("t05", "Componente", "Posição dos campos", "camada-campos");
        script("d01", "Dados", "Coleção", "Signatários", "const signatarios");
        script("d02", "Dados", "Coleção", "Documentos", "const documentos");
        script("d08", "Dados", "Coleção", "Campos por signatário", "signatario.campos.push");
        script("d03", "Dados", "Armazenamento", "sessionStorage", "assineai-preparacao");
        recursos.add(new Recurso("d07", 1, "Dados", "Coluna", "Campos",
                "AssineAiDocumentos.DocumentoColecaoDeDivArrastavel", "Engenharia",
                contem("db/estrutura-assineai.sql", "DocumentoColecaoDeDivArrastavel"), List.of("Preparar")));
        tabela("d04", "AssineAiDocumentos", "Preparar", "Aceitar", "Concluir");
        tabela("d05", "AssineAiSignatarios", "Preparar", "Coletar", "Aceitar");
        incluir("d06", "Dados", "Consulta", "Destinatários do convite", "ServicoPreparacaoAssineAi.convites",
                ServicoPreparacaoAssineAi.class, "Preparar", "Coletar");
        script("c01", "Código", "Função", "Campos", "function desenharCampos(");
        script("c02", "Código", "Função", "Documentos", "function atualizarDocumentos(");
        script("c03", "Código", "Função", "Signatários", "function atualizarSignatarios(");
        incluir("c04", "Código", "Serviço", "Gravar envelope", "ServicoPreparacaoAssineAi.criar",
                ServicoPreparacaoAssineAi.class, "Preparar");
        incluir("c05", "Código", "Serviço", "Convites", "FilaConvites", FilaConvites.class, "Coletar");
        incluir("c06", "Código", "Serviço", "Acesso ao convite", "AcessoConviteAssineAi",
                AcessoConviteAssineAi.class, "Aceitar");
        incluir("c07", "Código", "Serviço", "PDF", "ServicoCamposPdf", ServicoCamposPdf.class, "Concluir");
        for (var servico : ServicoInstalacao.CATALOGO) {
            if (servico.id().equals("operaton") || servico.id().equals("bpmn")) {
                recursos.add(new Recurso("s-" + servico.id(), 1, "Código", "Serviço", servico.nome(),
                        "Instalação / Serviços", "Engenharia", true, List.copyOf(ValidadorRegraBpmn.VINCULOS)));
            }
        }
    }

    private static List<String> nos(String id, List<String> originais) {
        var todos = new ArrayList<>(originais.stream().filter(ValidadorRegraBpmn.VINCULOS::contains).toList());
        todos.addAll(switch (id) {
            case "t01" -> List.of("Preparar");
            case "d01" -> List.of("Signatarios", "ChecarPessoas", "Campos", "Finalizar");
            case "t02", "c03" -> List.of("Signatarios", "ChecarPessoas", "ExibirErros");
            case "d02" -> List.of("Documentos", "ChecarPdf", "Campos", "Finalizar");
            case "t03", "c02" -> List.of("Documentos", "ChecarPdf", "IndicarPdf");
            case "d08" -> List.of("Campos", "ChecarCampos", "Finalizar");
            case "d07" -> List.of("Campos", "ChecarCampos", "Finalizar", "Criar");
            case "t04", "t05", "c01" -> List.of("Campos", "ChecarCampos", "IndicarCampo");
            case "t06", "c08", "d03" -> List.of("Finalizar", "Revisar", "IndicarRevisao");
            case "d04" -> List.of("Criar", "Documentos", "Campos", "Ler", "Concluir");
            case "d05" -> List.of("Criar", "Signatarios", "Acessar", "Aceitar", "Recusar");
            case "c04", "d06" -> List.of("Criar", "Repetir", "Finalizar", "Revisar");
            case "c05" -> List.of("Email", "Reenviar");
            case "c06" -> List.of("Acessar", "ConferirCodigo");
            case "c07" -> List.of("Concluir", "ChecarPdf", "Aceitar");
            default -> List.of();
        });
        todos.addAll(switch (id) {
            case "d01", "c03" -> List.of("Lista", "ListaParaCampos", "ListaParaFinalizar");
            case "d02", "c02" -> List.of("ListaDocumentos", "ListaDocumentosParaCampos",
                    "ListaDocumentosParaFinalizar");
            case "d08", "c01" -> List.of("ListaCampos", "ListaCamposParaFinalizar");
            case "d03", "c08" -> List.of("Solicitacao", "PedidoRevisado");
            case "d04", "d05", "d07", "d06", "c05" -> List.of("Banco");
            case "c04" -> List.of("PedidoRevisado", "Banco");
            default -> List.of();
        });
        return todos.stream().distinct().toList();
    }

    private void tela(String id, String tipo, String nome, String ancora) {
        recursos.add(new Recurso(id, 1, "Telas", tipo, nome, "/preparar-assinaturas#" + ancora,
                "Sessão", contem(PAGINA, "id=\"" + ancora + "\""), List.of("Preparar")));
    }

    private void script(String id, String grupo, String tipo, String nome, String trecho) {
        recursos.add(new Recurso(id, 1, grupo, tipo, nome, SCRIPT + " · " + trecho.replace("function ", "").replace("(", ""),
                "Engenharia", contem(SCRIPT, trecho), List.of("Preparar")));
    }

    private void tabela(String id, String nome, String... etapas) {
        recursos.add(new Recurso(id, 1, "Dados", "Tabela", nome, "db/estrutura-assineai.sql",
                "Engenharia", contem("db/estrutura-assineai.sql", "\"" + nome + "\" ("),
                List.of(etapas)));
    }

    private void incluir(String id, String grupo, String tipo, String nome, String local, Class<?> classe, String... etapas) {
        boolean existe = Arrays.stream(classe.getDeclaredMethods()).anyMatch(m -> {
            if (grupo.equals("Telas")) {
                var rota = m.getAnnotation(org.springframework.web.bind.annotation.GetMapping.class);
                return rota != null && Arrays.asList(rota.value()).contains(local);
            }
            return !local.contains(".") || local.endsWith("." + m.getName());
        });
        recursos.add(new Recurso(id, 1, grupo, tipo, nome, local,
                grupo.equals("Telas") ? "Sessão" : "Engenharia", existe, List.of(etapas)));
    }

    private static boolean contem(String arquivo, String trecho) {
        try {
            return new ClassPathResource(arquivo).getContentAsString(StandardCharsets.UTF_8).contains(trecho);
        } catch (IOException erro) {
            return false;
        }
    }

    List<Recurso> visiveis(boolean engenharia) {
        return recursos.stream().filter(r -> engenharia || r.permissao().equals("Sessão")).toList();
    }

    // Classificador local por vizinhos mais próximos. O corpus contém somente recursos instalados.
    Map<String, List<String>> sugerir(Element processo) {
        var resultado = new HashMap<String, List<String>>();
        var elementos = processo.getElementsByTagNameNS(processo.getNamespaceURI(), "*");
        for (int i = 0; i < elementos.getLength(); i++) {
            var e = (Element) elementos.item(i);
            String id = e.getAttribute("id");
            if (!ValidadorRegraBpmn.VINCULOS.contains(id)) continue;
            var consulta = termos(e.getAttribute("name") + " " + e.getTextContent());
            var candidatos = recursos.stream().filter(r -> r.disponivel() && r.etapas().contains(id))
                    .map(r -> Map.entry(r.id(), similaridade(consulta, termos(r.nome() + " " + r.local()))))
                    .filter(par -> par.getValue() > 0)
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .limit(5).map(Map.Entry::getKey).toList();
            resultado.put(id, candidatos);
        }
        return resultado;
    }

    private static Set<String> termos(String texto) {
        String normalizado = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(java.util.Locale.ROOT);
        return Arrays.stream(normalizado.split("[^a-z0-9]+")).filter(t -> t.length() >= 3)
                .map(t -> t.replaceFirst("s$", "")).collect(Collectors.toSet());
    }

    private static double similaridade(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        return a.stream().filter(b::contains).count() / Math.sqrt((double) a.size() * b.size());
    }

    boolean valido(String etapa, String id, int versao) {
        return recursos.stream().anyMatch(r -> r.id().equals(id) && r.versao() == versao
                && r.disponivel() && r.etapas().contains(etapa));
    }
}
