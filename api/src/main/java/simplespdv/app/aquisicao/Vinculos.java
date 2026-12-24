package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import simplespdv.app.comercializacao.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * O vínculo da mercadoria com o produto (a Conversao: produto + fator). Sem vínculo, o sistema procura se o produto já
 * existe e prepara o novo com o que veio na nota.
 *   já existe: o SKU é o código de barras da unidade (ou o da embalagem), ou outra mercadoria com o mesmo código já está
 *     vinculada. O código do item no fornecedor (cProd) não serve: cada fornecedor usa o seu
 *   fator: qTrib / qCom da nota. Embalagem (CX, FD...) com fator 1 = a nota não diz quantas unidades vêm: fica vazio
 */
@Component
@RequiredArgsConstructor
public class Vinculos {
    private static final Set<String> UNIDADES_SOLTAS = Set.of("UN", "UND", "UNID", "UNI", "PC", "KG", "L", "LT", "G", "GR", "LATA", "GF");
    // ICMS já recolhido por substituição tributária na compra: a venda sai com CSOSN 500 e CFOP 5405
    private static final Set<String> CST_ST = Set.of("10", "30", "60", "70");
    private static final Set<String> CSOSN_ST = Set.of("201", "202", "203", "500");

    private final MercadoriaRepository mercadoriaRepository;
    private final ProdutoRepository produtoRepository;
    private final ProdutoService produtoService;
    private final JsonMapper json;

    // na lista: o vinculado ou (sugerido) o que já existe com o mesmo código de barras
    public record Vinculo(Integer produto, String produtoNome, Double fator, boolean sugerido) {
    }

    // nomes: os já lidos na mesma lista
    public Vinculo de(MercadoriaEntity m, Map<Integer, String> nomes) {
        if (m.vinculada())
            return new Vinculo(m.getConversao().getProduto(), nome(m.getConversao().getProduto(), nomes), m.getConversao().getFator(), false);
        ProdutoEntity p = existente(m).orElse(null);
        return new Vinculo(p == null ? null : p.getId(), p == null ? null : p.getNome(), fatorSugerido(m), true);
    }

    public Map<Integer, String> cache() {
        return new HashMap<>();
    }

    public Optional<ProdutoEntity> existente(MercadoriaEntity m) {
        Optional<ProdutoEntity> produto = produtoService.porSku(m.getEmpresa(), m.getEanUnidade());
        if (produto.isEmpty())
            produto = produtoService.porSku(m.getEmpresa(), m.getEan());
        if (produto.isEmpty() && m.getEanUnidade() != null)
            produto = mercadoriaRepository.findFirstByEmpresaAndEanUnidadeAndConversaoProdutoNotNull(m.getEmpresa(), m.getEanUnidade())
                    .flatMap(outra -> produtoRepository.findById(outra.getConversao().getProduto()));
        return produto;
    }

    // o vínculo que dá para fazer sem ninguém conferir (produto ou, se ainda não existe, novo); quando não dá, o motivo
    public record Automatico(Integer produto, ProdutoRequest novo, Double fator, String motivo) {
        private static Automatico nao(String motivo) {
            return new Automatico(null, null, null, motivo);
        }
    }

    public Automatico automatico(MercadoriaEntity m) {
        if (m.getEan() == null && m.getEanUnidade() == null)
            return Automatico.nao("nota sem código de barras");
        ProdutoEntity p = existente(m).orElse(null);
        // sem o código da unidade, o produto nasceria sem SKU e se repetiria na próxima compra
        if (p == null && m.getEanUnidade() == null)
            return Automatico.nao("nota sem o código de barras da unidade");
        Double fator = fatorSugerido(m);
        if (fator == null)
            return Automatico.nao("a nota não diz o fator (1 " + m.getUnidade() + " = ?)");
        if (p == null)
            return new Automatico(null, novo(m), fator, null);
        // achou pelo código da embalagem: o produto pode ser a própria caixa, e o fator da nota conta as unidades de dentro
        if (fator != 1 && p.getSku() != null && p.getSku().equals(m.getEan()) && !p.getSku().equals(m.getEanUnidade()))
            return Automatico.nao("código da embalagem: confira o fator");
        if (!unidade(m).equals(p.getUnidade()))
            return Automatico.nao("nota em " + unidade(m) + ", produto em " + p.getUnidade());
        return new Automatico(p.getId(), null, fator, null);
    }

    // nulo = a nota não diz quantas unidades vêm na embalagem: quem vincula informa
    public Double fatorSugerido(MercadoriaEntity m) {
        JsonNode f = fiscal(m).get("fatorTributavel");
        double fator = f == null || f.isNull() ? 0 : f.asDouble();
        if (fator > 0 && fator != 1)
            return fator;
        return UNIDADES_SOLTAS.contains(m.getUnidade()) ? 1.0 : null;
    }

    // o produto novo já preenchido. Da nota: descrição, SKU, unidade, NCM, CEST e origem. O CSOSN, o CFOP, o PIS/COFINS e
    // o cClassTrib são da venda da loja (os da nota são da venda do fornecedor): sugestão, a validar com o contador.
    // O fiscal já nasce habilitado (com o NCM); o produto não: espera a revisão, uma vez só
    public ProdutoRequest novo(MercadoriaEntity m) {
        ProdutoFiscalRegistro f = new ProdutoFiscalRegistro();
        f.setNcm(valido(campo(m, "ncm"), "\\d{8}"));
        f.setCest(valido(campo(m, "cest"), "\\d{7}"));
        f.setOrigem(valido(origem(campo(m, "origem")), "[0-8]"));
        String cst = campo(m, "cst"), csosn = campo(m, "csosn");
        boolean st = (cst != null && CST_ST.contains(cst)) || (csosn != null && CSOSN_ST.contains(csosn));
        f.setCsosn(st ? "500" : "102");
        f.setCfop(st ? "5405" : "5102");
        f.setPisCst("99");
        f.setCofinsCst("99");
        f.setCclasstrib("000001");
        ProdutoRequest p = new ProdutoRequest();
        p.setNome(m.getNome());
        p.setSku(m.getEanUnidade());
        p.setUnidade(unidade(m));
        p.setPreco(0.0);
        p.setFiscal(f);
        p.setFiscalHabilitado(f.getNcm() != null);
        p.setHabilitado(false);
        return p;
    }

    // o que veio errado na nota fica de fora: vira pendência do produto, e a importação não para
    private static String valido(String texto, String formato) {
        return texto != null && texto.matches(formato) ? texto : null;
    }

    public String campo(MercadoriaEntity m, String nome) {
        JsonNode n = fiscal(m).get(nome);
        return n == null || n.isNull() ? null : n.asString();
    }

    private JsonNode fiscal(MercadoriaEntity m) {
        try {
            return json.readTree(m.getFiscal() == null ? "{}" : m.getFiscal());
        } catch (Exception e) {
            return json.createObjectNode();
        }
    }

    // a unidade da venda: peso e volume continuam; o resto (a embalagem aberta) é vendido por unidade
    private String unidade(MercadoriaEntity m) {
        String tributavel = campo(m, "unidadeTributavel");
        String u = tributavel == null ? m.getUnidade() : tributavel.toUpperCase();
        return switch (u) {
            case "KG" -> "KG";
            case "L", "LT" -> "LT";
            default -> "UN";
        };
    }

    // quem revende o importado que o fornecedor trouxe direto (1 e 6) comprou no mercado interno (2 e 7)
    private static String origem(String daNota) {
        return "1".equals(daNota) ? "2" : "6".equals(daNota) ? "7" : daNota == null ? "0" : daNota;
    }

    private String nome(Integer produto, Map<Integer, String> nomes) {
        return nomes.computeIfAbsent(produto, id -> produtoRepository.findById(id).map(ProdutoEntity::getNome).orElse("#" + id));
    }
}
