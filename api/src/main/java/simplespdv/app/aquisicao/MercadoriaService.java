package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.comercializacao.ProdutoEntity;
import simplespdv.app.comercializacao.ProdutoRepository;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * As mercadorias (o item como o fornecedor vende) e o vínculo com o produto vendido: vincular a um produto que existe,
 * criar o produto a partir da mercadoria (nome, código de barras, NCM e CEST já vêm dela) ou desfazer o vínculo
 */
@Service
@RequiredArgsConstructor
public class MercadoriaService {
    private final MercadoriaRepository repository;
    private final ProdutoRepository produtoRepository;
    private final EmpresaService empresaService;
    private final Vinculos vinculos;
    private final JsonMapper json;

    public record MercadoriaResponse(Integer id, String fornecedor, String codigo, String ean, String eanUnidade, String nome,
                                     String unidade, double custo, double saldo, String ncm, Vinculos.Vinculo vinculo) {
    }

    public record ConversaoRequest(Integer produto, Double fator) {
    }

    public record NovoProdutoRequest(String nome, Double preco, Double fator) {
    }

    public List<MercadoriaResponse> listar(String termo, boolean semVinculo) {
        Integer empresa = empresaService.atual().getId();
        Map<Integer, String> nomes = vinculos.cache();
        return repository.listar(empresa, termo == null ? "" : termo.trim(), semVinculo).stream()
                .map(m -> resposta(m, nomes)).toList();
    }

    public MercadoriaResponse resposta(MercadoriaEntity m, Map<Integer, String> nomes) {
        return new MercadoriaResponse(m.getId(), m.getFornecedor().getNome(), m.getCodigo(), m.getEan(), m.getEanUnidade(), m.getNome(),
                m.getUnidade(), m.getCusto(), m.getSaldo(), campo(m.getFiscal(), "ncm"), vinculos.de(m, nomes));
    }

    @Transactional
    public MercadoriaResponse vincular(Integer id, ConversaoRequest dados) {
        MercadoriaEntity m = buscar(id);
        if (dados == null || dados.produto() == null)
            throw new RegistroIncompativelException("Escolha o produto");
        ProdutoEntity produto = produtoRepository.findById(dados.produto())
                .filter(p -> Objects.equals(p.getEmpresa(), m.getEmpresa()))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Produto", dados.produto()));
        Conversao c = new Conversao();
        c.setProduto(produto.getId());
        c.setFator(fator(dados.fator()));
        m.setConversao(c);
        return resposta(repository.save(m), vinculos.cache());
    }

    @Transactional
    public MercadoriaResponse desvincular(Integer id) {
        MercadoriaEntity m = buscar(id);
        m.setConversao(null);
        return resposta(repository.save(m), vinculos.cache());
    }

    // o produto nasce da mercadoria: o nome de venda e o preço informados; SKU = o código de barras da unidade; o NCM e
    // o CEST vêm do fiscal de entrada (o restante do fiscal de saída se completa depois)
    @Transactional
    public MercadoriaResponse criarProduto(Integer id, NovoProdutoRequest dados) {
        MercadoriaEntity m = buscar(id);
        String nome = dados == null || dados.nome() == null ? "" : dados.nome().trim();
        if (nome.isEmpty())
            throw new RegistroIncompativelException("Informe o nome do produto (como a loja vende)");
        ProdutoEntity p = new ProdutoEntity();
        p.setNome(nome.length() > 120 ? nome.substring(0, 120) : nome);
        p.setSku(m.getEanUnidade());
        p.setUnidade("UN");
        p.setPreco(dados.preco() == null || dados.preco() < 0 ? 0 : Math.round(dados.preco() * 100) / 100.0);
        Map<String, Object> fiscal = new LinkedHashMap<>();
        fiscal.put("ncm", campo(m.getFiscal(), "ncm"));
        fiscal.put("cest", campo(m.getFiscal(), "cest"));
        p.setFiscal(json.writeValueAsString(fiscal));
        p.setEmpresa(m.getEmpresa());
        produtoRepository.save(p);
        Conversao c = new Conversao();
        c.setProduto(p.getId());
        c.setFator(fator(dados.fator()));
        m.setConversao(c);
        return resposta(repository.save(m), vinculos.cache());
    }

    private MercadoriaEntity buscar(Integer id) {
        Integer empresa = empresaService.atual().getId();
        return repository.findById(id == null ? 0 : id)
                .filter(m -> Objects.equals(m.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Mercadoria", id));
    }

    private static double fator(Double fator) {
        if (fator == null || fator <= 0)
            throw new RegistroIncompativelException("O fator precisa ser maior que zero (ex.: 1 caixa = 27 unidades: 27)");
        return Math.round(fator * 1000) / 1000.0;
    }

    private String campo(String fiscal, String nome) {
        try {
            JsonNode n = fiscal == null ? null : json.readTree(fiscal).get(nome);
            return n == null || n.isNull() ? null : n.asString();
        } catch (Exception e) {
            return null;
        }
    }
}
