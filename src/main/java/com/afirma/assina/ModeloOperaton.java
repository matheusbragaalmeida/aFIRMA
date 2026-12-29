package com.afirma.assina;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.xml.XMLConstants;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Element;

final class ModeloOperaton {
    static final String RECURSO = "static/js/processos/AssineAi.bpmn";
    private static final String MOTOR = "http://operaton.org/schema/1.0/bpmn";
    private static final String BPMN = "http://www.omg.org/spec/BPMN/20100524/MODEL";
    private static final String DISPONIVEL = "disponiveis.contains(pessoas.split(',')[loopCounter])";
    private static final Set<String> IGNORADOS = Set.of("documentation", "incoming", "outgoing",
            "laneSet", "lane", "flowNodeRef", "textAnnotation", "text", "association");

    private ModeloOperaton() {}

    static String referencia() {
        try {
            return new ClassPathResource(RECURSO).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException erro) {
            throw new IllegalStateException("Modelo do AssineAi indisponível.", erro);
        }
    }

    // Desenho, rótulos e documentação podem mudar sem substituir o contrato executável.
    private static List<String> contrato(Element processo) {
        var partes = new ArrayList<String>();
        var lista = processo.getElementsByTagNameNS(BPMN, "*");
        for (int i = 0; i < lista.getLength(); i++) {
            var e = (Element) lista.item(i);
            String tipo = e.getLocalName();
            if (IGNORADOS.contains(tipo)) continue;
            String pai = ((Element) e.getParentNode()).getAttribute("id");
            String valor = switch (tipo) {
                case "conditionExpression", "timeDate", "sourceRef", "targetRef", "loopDataInputRef" ->
                    e.getTextContent().strip();
                default -> "";
            };
            partes.add(String.join("|", pai, tipo, e.getAttribute("id"), e.getAttribute("sourceRef"),
                    e.getAttribute("targetRef"), e.getAttribute("default"), e.getAttribute("attachedToRef"), e.getAttribute("messageRef"),
                    e.getAttribute("errorRef"), e.getAttribute("dataObjectRef"), e.getAttribute("dataStoreRef"),
                    Boolean.toString(Boolean.parseBoolean(e.getAttribute("isSequential"))), valor));
        }
        return partes.stream().sorted().toList();
    }

    record Caminho(String origem, String destino, String condicao, String funcao) {}

    // O contrato vem do modelo instalado. Nunca avaliar expressões recebidas do editor.
    static java.util.Map<String, Caminho> caminhos(Element processo) {
        var mapa = new java.util.HashMap<String, Caminho>();
        var linhas = processo.getElementsByTagNameNS(BPMN, "sequenceFlow");
        for (int i = 0; i < linhas.getLength(); i++) {
            var linha = (Element) linhas.item(i);
            var origem = linha.getAttribute("sourceRef");
            var destino = linha.getAttribute("targetRef");
            var expressao = linha.getElementsByTagNameNS(BPMN, "conditionExpression").item(0);
            var texto = expressao == null ? "" : expressao.getTextContent().strip();
            mapa.put(linha.getAttribute("id"), new Caminho(origem, destino, texto, ""));
        }
        return mapa;
    }

    static java.util.Map<String, Caminho> caminhosInstalados() {
        var mapa = caminhos(ValidadorRegraBpmn.validar(referencia(), false));
        mapa.replaceAll((id, c) -> new Caminho(c.origem(), c.destino(), c.condicao(),
                c.condicao().isBlank() ? "" : condicao(c.origem(), c.destino())));
        return mapa;
    }

    private static void conferirSaidas(Element processo, Element base) {
        var previstas = caminhos(base);
        var atuais = caminhos(processo);
        var condicoes = new java.util.HashMap<String, Set<String>>();
        for (var entrada : atuais.entrySet()) {
            var c = entrada.getValue();
            if (!c.condicao().isBlank() && !condicoes.computeIfAbsent(c.origem(),
                    chave -> new java.util.HashSet<>()).add(c.condicao()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Saídas ambíguas em " + c.origem() + ". Confira a condição de " + entrada.getKey());
        }
        for (var entrada : previstas.entrySet()) {
            var id = entrada.getKey();
            if (!atuais.containsKey(id))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caminho ausente em "
                        + entrada.getValue().origem() + ". Restaure " + id);
            if (!entrada.getValue().equals(atuais.get(id)))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "O motor não reconhece a origem, o destino ou a condição de " + id);
        }
    }

    static void validar(Element processo) {
        var base = ValidadorRegraBpmn.validar(referencia(), false);
        conferirSaidas(processo, base);
        if (!"AssineAi".equals(processo.getAttribute("id")) || !contrato(base).equals(contrato(processo)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O caminho ou os dados mudaram. Salve o rascunho e revise a definição antes de publicar.");
    }

    private static String condicao(String origem, String destino) {
        return switch (origem) {
            case "Documentos", "Campos", "Finalizar" ->
                    Set.of("Signatarios", "Documentos", "Campos").contains(destino) ? "voltar" : "!voltar";
            case "PessoasOK", "PdfOK", "CamposOK", "PedidoOK" ->
                    destino.startsWith("Indicar") || destino.equals("ExibirErros") ? "!valido" : "valido";
            case "Igual" -> destino.equals("Repetir") ? "mesmoPedido" : "!mesmoPedido";
            case "CanaisEnvio" -> switch (destino) {
                case "Email" -> "canais.split(',')[loopCounter] == 'email'";
                case "WhatsApp" -> "canais.split(',')[loopCounter] == 'whatsapp'";
                default -> "canais.split(',')[loopCounter] == 'manual'";
            };
            case "EnvioOK" -> destino.equals("Acessar") ? DISPONIVEL : "!" + DISPONIVEL;
            case "CodigoOK" -> destino.equals("Ler") ? "codigoValido" : "!codigoValido";
            case "Reutilizar" -> destino.equals("Informar") ? "reutilizar" : "!reutilizar";
            case "Aceita" -> destino.equals("AssinarTela") ? "aceitou" : "!aceitou";
            case "VersaoOK" -> destino.equals("Aceitar") ? "mesmaVersao" : "!mesmaVersao";
            default -> throw new IllegalArgumentException("Condição sem contrato em " + origem);
        };
    }

    static String gerar(String xml, UUID publicacao) {
        Element revisado = ValidadorRegraBpmn.validar(xml, true);
        var processo = ValidadorRegraBpmn.validar(referencia(), false);
        var doc = processo.getOwnerDocument();
        var nomes = new java.util.HashMap<String, String>();
        var recebidos = revisado.getElementsByTagNameNS(BPMN, "*");
        for (int i = 0; i < recebidos.getLength(); i++) {
            var e = (Element) recebidos.item(i);
            String nome = e.getAttribute("name");
            if (e.hasAttribute("id") && !nome.isBlank() && !nome.contains("#{") && !nome.contains("$" + "{"))
                nomes.put(e.getAttribute("id"), nome);
        }
        processo.setAttribute("isExecutable", "true");
        processo.setAttributeNS(MOTOR, "operaton:versionTag", publicacao.toString());
        processo.setAttributeNS(MOTOR, "operaton:historyTimeToLive", "30");
        var elementos = processo.getElementsByTagNameNS(BPMN, "*");
        for (int i = 0; i < elementos.getLength(); i++) {
            var e = (Element) elementos.item(i);
            String id = e.getAttribute("id");
            if (nomes.containsKey(id) && e.hasAttribute("name")) e.setAttribute("name", nomes.get(id));
            switch (e.getLocalName()) {
                case "multiInstanceLoopCharacteristics" -> {
                    while (e.hasChildNodes()) e.removeChild(e.getFirstChild());
                    var total = doc.createElementNS(BPMN, "bpmn:loopCardinality");
                    total.setTextContent("${totalPessoas}");
                    e.appendChild(total);
                }
                case "timeDate" -> e.setTextContent("${vencimento}");
                case "conditionExpression" -> {
                    Element f = (Element) e.getParentNode();
                    e.setTextContent("${" + condicao(f.getAttribute("sourceRef"), f.getAttribute("targetRef")) + "}");
                }
                case "userTask" -> {
                    if (Set.of("Acessar", "Informar", "Ler", "AssinarTela", "Reenviar").contains(id))
                        e.setAttributeNS(MOTOR, "operaton:assignee", "${pessoas.split(',')[loopCounter]}");
                }
                case "serviceTask", "sendTask" -> {
                    String valor = switch (id) {
                        case "Criar" -> "preparacao";
                        case "Email", "WhatsApp" -> DISPONIVEL;
                        case "Codigo" -> "codigoEnviado";
                        case "ConferirCodigo" -> "codigoValido";
                        case "ConferirVersao", "Aceitar" -> "mesmaVersao";
                        case "Recusar" -> "!aceitou";
                        case "Concluir" -> "desfecho";
                        default -> "valido";
                    };
                    e.setAttributeNS(MOTOR, "operaton:expression", "${" + valor + "}");
                }
            }
        }
        try {
            var fabrica = TransformerFactory.newInstance();
            fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            var texto = new StringWriter();
            fabrica.newTransformer().transform(new DOMSource(doc), new StreamResult(texto));
            return texto.toString();
        } catch (javax.xml.transform.TransformerException erro) {
            throw new IllegalStateException("Falha ao preparar o processo.", erro);
        }
    }
}
