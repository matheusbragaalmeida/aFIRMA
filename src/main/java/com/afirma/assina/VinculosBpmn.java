package com.afirma.assina;

import java.io.StringWriter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Element;

final class VinculosBpmn {
    private static final String ATRIBUTO = "firmaVinculos";
    record Alteracao(String etapa, String recurso, int versao, boolean confirmar) {}
    record Registro(String etapa, String recurso, int versao, int autor, long instante) {
        String texto() {
            return etapa + ":" + recurso + ":" + versao + ":" + autor + ":" + instante;
        }
    }

    private VinculosBpmn() {}

    static List<Registro> ler(Element processo) {
        var registros = new ArrayList<Registro>();
        String texto = processo.getAttribute(ATRIBUTO);
        if (!texto.isBlank()) {
            for (String linha : texto.split(";")) {
                String[] partes = linha.split(":");
                registros.add(new Registro(partes[0], partes[1], Integer.parseInt(partes[2]),
                        Integer.parseInt(partes[3]), Long.parseLong(partes[4])));
            }
        }
        return registros;
    }

    static boolean existe(Element processo, String etapa) {
        var elementos = processo.getElementsByTagNameNS(processo.getNamespaceURI(), "*");
        for (int i = 0; i < elementos.getLength(); i++) {
            var elemento = (Element) elementos.item(i);
            if (etapa.equals(elemento.getAttribute("id"))) return true;
        }
        return false;
    }

    static String aplicar(String anterior, String xml, List<Alteracao> pedidos, int autor,
                          boolean engenharia, CatalogoBpmn catalogo) {
        var processo = ValidadorRegraBpmn.validar(xml, false);
        var registros = ler(ValidadorRegraBpmn.validar(anterior, false));
        if (pedidos != null && !pedidos.isEmpty()) {
            if (!engenharia) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            if (pedidos.size() > 200) throw invalido("Muitos vínculos em uma edição.");
            for (var pedido : pedidos) {
                if (pedido == null || pedido.etapa() == null || pedido.recurso() == null)
                    throw invalido("Informe a etapa e o recurso.");
                boolean removido = registros.removeIf(r -> r.etapa().equals(pedido.etapa())
                        && r.recurso().equals(pedido.recurso()));
                if (pedido.confirmar()) {
                    if (!existe(processo, pedido.etapa())
                            || !catalogo.valido(pedido.etapa(), pedido.recurso(), pedido.versao()))
                        throw invalido("O recurso não está disponível para essa etapa.");
                    registros.add(new Registro(pedido.etapa(), pedido.recurso(), pedido.versao(),
                            autor, Instant.now().toEpochMilli()));
                } else if (!removido) throw invalido("O vínculo já não existe.");
            }
        }
        // A lista vem do rascunho bloqueado. O XML do cliente nunca concede uma confirmação.
        String texto = String.join(";", registros.stream().map(Registro::texto).toList());
        if (texto.equals(processo.getAttribute(ATRIBUTO))) return xml;
        return escrever(processo, texto);
    }

    static String semRegistros(String xml) {
        if (!xml.contains(ATRIBUTO)) return xml;
        return escrever(ValidadorRegraBpmn.validar(xml, false), "");
    }

    private static String escrever(Element processo, String texto) {
        if (texto.isEmpty()) processo.removeAttribute(ATRIBUTO);
        else processo.setAttribute(ATRIBUTO, texto);
        try {
            var fabrica = TransformerFactory.newInstance();
            fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            var saida = new StringWriter();
            fabrica.newTransformer().transform(new DOMSource(processo.getOwnerDocument()), new StreamResult(saida));
            String resultado = saida.toString();
            ValidadorRegraBpmn.validar(resultado, false);
            return resultado;
        } catch (TransformerException erro) {
            throw new IllegalStateException("Não foi possível registrar os vínculos.", erro);
        }
    }

    static void validar(Element processo, CatalogoBpmn catalogo) {
        for (var registro : ler(processo)) {
            if (!existe(processo, registro.etapa())
                    || !catalogo.valido(registro.etapa(), registro.recurso(), registro.versao()))
                throw invalido("Vínculo quebrado em " + registro.etapa() + ". Revise o catálogo antes de publicar.");
        }
    }

    private static ResponseStatusException invalido(String texto) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, texto);
    }
}
