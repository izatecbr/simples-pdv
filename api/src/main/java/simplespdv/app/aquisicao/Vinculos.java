package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import simplespdv.app.comercializacao.ProdutoEntity;
import simplespdv.app.comercializacao.ProdutoRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * O vínculo da mercadoria com o produto, como a tela mostra: o vinculado (nome e fator) ou, sem vínculo, a sugestão.
 * Sugestão do produto: outra mercadoria já vinculada com o mesmo código de barras da unidade (o mesmo item de outro
 * fornecedor) ou o produto com esse código como SKU. Sugestão do fator: o da nota (qTrib / qCom), senão 1
 */
@Component
@RequiredArgsConstructor
public class Vinculos {
    private final MercadoriaRepository mercadoriaRepository;
    private final ProdutoRepository produtoRepository;
    private final JsonMapper json;

    public record Vinculo(Integer produto, String produtoNome, Double fator, boolean sugerido) {
    }

    // cache por chamada (a mesma tela pede o nome do mesmo produto várias vezes)
    public Vinculo de(MercadoriaEntity m, Map<Integer, String> nomes) {
        if (m.vinculada())
            return new Vinculo(m.getConversao().getProduto(), nome(m.getConversao().getProduto(), nomes), m.getConversao().getFator(), false);
        Double fator = fatorSugerido(m);
        Optional<Integer> produto = Optional.empty();
        if (m.getEanUnidade() != null) {
            produto = mercadoriaRepository.findFirstByEmpresaAndEanUnidadeAndConversaoProdutoNotNull(m.getEmpresa(), m.getEanUnidade())
                    .map(outra -> outra.getConversao().getProduto());
            if (produto.isEmpty())
                produto = produtoRepository.findFirstByEmpresaAndSku(m.getEmpresa(), m.getEanUnidade()).map(ProdutoEntity::getId);
        }
        return produto.map(p -> new Vinculo(p, nome(p, nomes), fator, true)).orElse(new Vinculo(null, null, fator, true));
    }

    public Map<Integer, String> cache() {
        return new HashMap<>();
    }

    public Double fatorSugerido(MercadoriaEntity m) {
        try {
            JsonNode fiscal = m.getFiscal() == null ? null : json.readTree(m.getFiscal());
            JsonNode f = fiscal == null ? null : fiscal.get("fatorTributavel");
            return f == null || f.isNull() || f.asDouble() <= 0 ? 1.0 : f.asDouble();
        } catch (Exception e) {
            return 1.0;
        }
    }

    private String nome(Integer produto, Map<Integer, String> nomes) {
        return nomes.computeIfAbsent(produto, id -> produtoRepository.findById(id).map(ProdutoEntity::getNome).orElse("#" + id));
    }
}
