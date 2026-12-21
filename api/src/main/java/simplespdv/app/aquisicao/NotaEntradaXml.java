package simplespdv.app.aquisicao;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import simplespdv.infra.business.RegistroIncompativelException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A leitura do XML da NF-e de compra (nfeProc ou só a NFe): a chave, o emitente (o fornecedor), o destinatário, os
 * itens com o fiscal de entrada e o total. Sem DTD nem entidades externas (o XML vem de fora)
 */
public final class NotaEntradaXml {

    public record Nota(String chave, long numero, String serie, LocalDate emissao, String emitenteCnpj, String emitenteNome,
                       String destinatarioCnpj, double total, List<Item> itens) {
    }

    // um item: o produto como o fornecedor vende (cProd, cEAN, cEANTrib, xProd, uCom/qCom/vUnCom) e o fiscal de entrada
    public record Item(String codigo, String ean, String eanUnidade, String nome, String unidade, double quantidade,
                       double preco, double total, Map<String, Object> fiscal) {
    }

    private NotaEntradaXml() {
    }

    public static Nota ler(String xml) {
        Document doc = documento(xml);
        Element infNFe = primeiro(doc.getDocumentElement(), "infNFe");
        if (infNFe == null)
            throw new RegistroIncompativelException("Este arquivo não é o XML de uma NF-e");
        String chave = texto(doc.getDocumentElement(), "chNFe");
        if (chave.isEmpty())
            chave = infNFe.getAttribute("Id").replaceFirst("^NFe", "");
        if (!chave.matches("\\d{44}"))
            throw new RegistroIncompativelException("A chave de acesso da nota não foi encontrada no XML");
        Element ide = primeiro(infNFe, "ide");
        Element emit = primeiro(infNFe, "emit");
        Element dest = primeiro(infNFe, "dest");
        String dhEmi = texto(ide, "dhEmi");
        if (dhEmi.isEmpty())
            dhEmi = texto(ide, "dEmi");

        List<Item> itens = new ArrayList<>();
        NodeList dets = infNFe.getElementsByTagName("det");
        for (int i = 0; i < dets.getLength(); i++) {
            Element det = (Element) dets.item(i);
            Element prod = primeiro(det, "prod");
            double qCom = numero(texto(prod, "qCom"));
            double qTrib = numero(texto(prod, "qTrib"));
            Map<String, Object> fiscal = new LinkedHashMap<>();
            fiscal.put("ncm", nulo(texto(prod, "NCM")));
            fiscal.put("cest", nulo(texto(prod, "CEST")));
            fiscal.put("cfop", nulo(texto(prod, "CFOP")));
            Element icms = primeiro(det, "ICMS");
            Element grupo = icms == null ? null : primeiroFilho(icms);
            if (grupo != null) {
                fiscal.put("origem", nulo(texto(grupo, "orig")));
                fiscal.put("cst", nulo(texto(grupo, "CST")));
                fiscal.put("csosn", nulo(texto(grupo, "CSOSN")));
            }
            fiscal.put("unidadeTributavel", nulo(texto(prod, "uTrib")));
            // quantas unidades tributáveis vêm em cada unidade comprada (1 CX = 27 UN): a sugestão do fator
            fiscal.put("fatorTributavel", qCom > 0 && qTrib > 0 ? Math.round(qTrib / qCom * 1000) / 1000.0 : null);
            itens.add(new Item(texto(prod, "cProd"), ean(texto(prod, "cEAN")), ean(texto(prod, "cEANTrib")), texto(prod, "xProd"),
                    texto(prod, "uCom"), qCom, numero(texto(prod, "vUnCom")), numero(texto(prod, "vProd")), fiscal));
        }
        if (itens.isEmpty())
            throw new RegistroIncompativelException("A nota não tem itens");
        return new Nota(chave, (long) numero(texto(ide, "nNF")), texto(ide, "serie"),
                LocalDate.parse(dhEmi.substring(0, 10)), texto(emit, "CNPJ"), texto(emit, "xNome"),
                dest == null ? "" : texto(dest, "CNPJ"), numero(texto(primeiro(infNFe, "ICMSTot"), "vNF")), itens);
    }

    private static Document documento(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            f.setNamespaceAware(false);
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.trim().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RegistroIncompativelException("Não foi possível ler o XML: confira se é o arquivo da nota");
        }
    }

    private static Element primeiro(Element pai, String nome) {
        if (pai == null)
            return null;
        NodeList lista = pai.getElementsByTagName(nome);
        return lista.getLength() == 0 ? null : (Element) lista.item(0);
    }

    private static Element primeiroFilho(Element pai) {
        for (Node n = pai.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element e)
                return e;
        return null;
    }

    private static String texto(Element pai, String nome) {
        Element e = primeiro(pai, nome);
        return e == null ? "" : e.getTextContent().trim();
    }

    private static String nulo(String texto) {
        return texto == null || texto.isEmpty() ? null : texto;
    }

    // "SEM GTIN" (ou vazio) não é código de barras
    private static String ean(String texto) {
        return texto.matches("\\d{8,14}") ? texto : null;
    }

    private static double numero(String texto) {
        try {
            return texto.isEmpty() ? 0 : Double.parseDouble(texto);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
