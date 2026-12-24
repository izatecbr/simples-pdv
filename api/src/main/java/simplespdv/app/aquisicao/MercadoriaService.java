package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.comercializacao.*;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;

import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * As mercadorias (o item como o fornecedor vende), só leitura: nascem e mudam pelas notas de compra. A única ação é o
 * vínculo com o produto vendido, num passo só: um produto que já existe ou um novo, com o fator
 */
@Service
@RequiredArgsConstructor
public class MercadoriaService {
    private final MercadoriaRepository repository;
    private final ProdutoService produtoService;
    private final EmpresaService empresaService;
    private final Vinculos vinculos;

    // cst = o CST ou o CSOSN da nota; o fiscal aqui é o de entrada
    public record MercadoriaResponse(Integer id, String fornecedor, String codigo, String ean, String eanUnidade, String nome,
                                     String unidade, double custo, double saldo, String ncm, String cest, String cfop, String cst,
                                     String origem, Vinculos.Vinculo vinculo) {
    }

    // o modal do vínculo: vinculada = já tem (dá para mudar o fator); existente = o produto encontrado (ou o vinculado);
    // novo = o produto pronto para criar, quando não existe
    public record VinculoProposta(MercadoriaResponse mercadoria, boolean vinculada, ProdutoResponse existente, ProdutoRequest novo, Double fator) {
    }

    // produto = vincula ao que já existe; senão, novo = cria e vincula
    public record VinculoRequest(Integer produto, ProdutoRequest novo, Double fator) {
    }

    public record Pendente(Integer mercadoria, String motivo) {
    }

    public record VinculoAutomatico(int vinculadas, int novos, List<Pendente> pendentes) {
    }

    public List<MercadoriaResponse> listar(String termo, boolean semVinculo) {
        Map<Integer, String> nomes = vinculos.cache();
        return repository.listar(empresaService.atual().getId(), termo == null ? "" : termo.trim(), semVinculo).stream()
                .map(m -> resposta(m, nomes)).toList();
    }

    public MercadoriaResponse resposta(MercadoriaEntity m, Map<Integer, String> nomes) {
        String cst = vinculos.campo(m, "cst");
        return new MercadoriaResponse(m.getId(), m.getFornecedor().getNome(), m.getCodigo(), m.getEan(), m.getEanUnidade(), m.getNome(),
                m.getUnidade(), m.getCusto(), m.getSaldo(), vinculos.campo(m, "ncm"), vinculos.campo(m, "cest"), vinculos.campo(m, "cfop"),
                cst != null ? cst : vinculos.campo(m, "csosn"), vinculos.campo(m, "origem"), vinculos.de(m, nomes));
    }

    public VinculoProposta proposta(Integer id) {
        MercadoriaEntity m = buscar(id);
        ProdutoEntity existente = m.vinculada() ? produtoService.buscar(m.getConversao().getProduto()) : vinculos.existente(m).orElse(null);
        return new VinculoProposta(resposta(m, vinculos.cache()), m.vinculada(), existente == null ? null : produtoService.resposta(existente),
                vinculos.novo(m), m.vinculada() ? m.getConversao().getFator() : vinculos.fatorSugerido(m));
    }

    @Transactional
    public MercadoriaResponse vincular(Integer id, VinculoRequest dados) {
        MercadoriaEntity m = buscar(id);
        if (dados == null || (dados.produto() == null && dados.novo() == null))
            throw new RegistroIncompativelException("Escolha o produto ou informe o novo");
        if (dados.fator() == null || dados.fator() < 0.001)
            throw new RegistroIncompativelException("Informe o fator: quantas unidades do produto vêm em 1 " + m.getUnidade() + " da mercadoria");
        // o novo com um SKU que já existe é recusado pelo cadastro do produto
        ProdutoEntity produto = dados.produto() != null ? produtoService.buscar(dados.produto()) : produtoService.salvar(null, dados.novo());
        Conversao c = new Conversao();
        c.setProduto(produto.getId());
        c.setFator(Math.round(dados.fator() * 1000) / 1000.0);
        m.setConversao(c);
        return resposta(repository.save(m), vinculos.cache());
    }

    // vincula as que ainda não têm produto ao que já existe (que não muda) ou a um novo, que espera a revisão. Devolve o
    // motivo de cada uma que ficou sem
    @Transactional
    public VinculoAutomatico vincularTodas(Collection<MercadoriaEntity> mercadorias) {
        int vinculadas = 0, novos = 0;
        List<Pendente> pendentes = new ArrayList<>();
        for (MercadoriaEntity m : mercadorias) {
            if (m.vinculada())
                continue;
            Vinculos.Automatico a = vinculos.automatico(m);
            if (a.motivo() != null) {
                pendentes.add(new Pendente(m.getId(), a.motivo()));
                continue;
            }
            vincular(m.getId(), new VinculoRequest(a.produto(), a.novo(), a.fator()));
            vinculadas++;
            if (a.novo() != null)
                novos++;
        }
        return new VinculoAutomatico(vinculadas, novos, pendentes);
    }

    @Transactional
    public MercadoriaResponse desvincular(Integer id) {
        MercadoriaEntity m = buscar(id);
        m.setConversao(null);
        return resposta(repository.save(m), vinculos.cache());
    }

    private MercadoriaEntity buscar(Integer id) {
        Integer empresa = empresaService.atual().getId();
        return repository.findById(id == null ? 0 : id)
                .filter(m -> Objects.equals(m.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Mercadoria", id));
    }
}
