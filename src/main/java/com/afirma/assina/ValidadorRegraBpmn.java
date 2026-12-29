package com.afirma.assina;

import java.io.StringReader;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

final class ValidadorRegraBpmn {
  private static final String BPMN = "http://www.omg.org/spec/BPMN/20100524/MODEL";
  private static final String DIAGRAMA = "http://www.omg.org/spec/BPMN/20100524/DI";
  static final Set<String> VINCULOS = Set.of("inicio", "Preparar", "Signatarios", "ChecarPessoas",
      "Documentos", "ChecarPdf", "Campos", "ChecarCampos", "Finalizar", "Revisar", "Criar", "Coletar",
      "Email", "WhatsApp", "Acessar", "Codigo", "Informar", "Ler", "AssinarTela", "Aceitar", "Recusar",
      "Concluir", "fim", "Lista", "ListaParaCampos", "ListaParaFinalizar",
      "ListaDocumentos", "ListaDocumentosParaCampos", "ListaDocumentosParaFinalizar",
      "ListaCampos", "ListaCamposParaFinalizar", "Solicitacao", "PedidoRevisado", "Banco");

  private ValidadorRegraBpmn() {}

  static Element validar(String xml, boolean publicar) {
    if (xml == null || xml.isBlank() || xml.length() > 250_000) {
      throw invalido("Informe um BPMN de até 250 mil caracteres.");
    }
    try {
      var fabrica = DocumentBuilderFactory.newInstance();
      fabrica.setNamespaceAware(true);
      fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      var documento = fabrica.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
      var raiz = documento.getDocumentElement();
      var processos = raiz.getElementsByTagNameNS(BPMN, "process");
      if (!BPMN.equals(raiz.getNamespaceURI()) || !"definitions".equals(raiz.getLocalName())
          || processos.getLength() != 1 || raiz.getElementsByTagNameNS(DIAGRAMA, "BPMNPlane").getLength() != 1) {
        throw invalido("O diagrama precisa conter um processo BPMN e seu plano visual.");
      }
      var processo = (Element) processos.item(0);
      if (publicar) ModeloOperaton.validar(processo);
      return processo;
    } catch (ParserConfigurationException erro) {
      throw new IllegalStateException("Não foi possível configurar o leitor de BPMN.", erro);
    } catch (SAXException | java.io.IOException erro) {
      throw invalido("O XML do diagrama BPMN é inválido.");
    }
  }

  private static ResponseStatusException invalido(String mensagem) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
  }
}
