package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.app.comercializacao.ProdutoEntity;
import simplespdv.app.comercializacao.ProdutoResponse;
import simplespdv.app.comercializacao.ProdutoService;
import simplespdv.infra.business.RegistroIncompativelException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Repor estoque: o produto está acabando na loja e a pessoa escolhe de quais compras tirar no depósito. A quantidade é na
 * unidade da mercadoria (1 CX); o fator do vínculo diz quanto entra no produto (27 UN). Cada saída fica registrada
 * (tab_transferencia), com a aquisição de origem
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReposicaoService {
    // o máximo que o histórico mostra de uma vez (passou: a tela pede para diminuir o intervalo)
    private static final int LIMITE = 1000;
    // peso e volume aceitam fração; caixa, fardo e unidade, só inteiros
    private static final Set<String> FRACIONADAS = Set.of("KG", "G", "GR", "L", "LT", "ML", "M");

    private final TransferenciaRepository repository;
    private final ProdutoService produtoService;
    private final EmpresaService empresaService;

    // uma compra com saldo no depósito
    public record Compra(Integer item, Integer aquisicao, Long nota, LocalDate emissao, String fornecedor, String mercadoria,
                       String unidade, boolean fracionada, double preco, double saldo, double fator, Lote lote) {
    }

    // aviso = por que não há de onde repor (lotes vazio)
    public record Reposicao(ProdutoResponse produto, List<Compra> lotes, String aviso) {
    }

    public record ItemRequest(Integer item, Double quantidade) {
    }

    public record ReposicaoRequest(List<ItemRequest> itens) {
    }

    @Transactional(readOnly = true)
    public Reposicao consultar(Integer produtoId) {
        ProdutoEntity p = produtoService.buscar(produtoId);
        List<Compra> lotes = repository.lotes(p.getEmpresa(), p.getId()).stream().map(ReposicaoService::compra).toList();
        String aviso = null;
        if (lotes.isEmpty())
            aviso = repository.vinculadas(p.getEmpresa(), p.getId()) == 0
                    ? "Nenhuma mercadoria está vinculada a este produto (Aquisição › Mercadorias)"
                    : repository.porConferir(p.getEmpresa(), p.getId()) > 0
                    ? "Há nota de compra deste produto esperando a conferência: conclua para o estoque entrar"
                    : "Não há saldo no depósito para este produto";
        return new Reposicao(produtoService.resposta(p), lotes, aviso);
    }

    @Transactional
    public ProdutoResponse repor(Integer produtoId, ReposicaoRequest dados) {
        ProdutoEntity p = produtoService.buscar(produtoId);
        Map<Integer, Double> pedidos = new LinkedHashMap<>();
        if (dados != null && dados.itens() != null)
            for (ItemRequest i : dados.itens())
                if (i.item() != null && i.quantidade() != null && i.quantidade() != 0)
                    pedidos.merge(i.item(), i.quantidade(), Double::sum);
        if (pedidos.isEmpty())
            throw new RegistroIncompativelException("Informe quanto transferir");
        // só do que está no depósito para este produto
        Map<Integer, AquisicaoItemEntity> lotes = repository.lotes(p.getEmpresa(), p.getId()).stream()
                .collect(Collectors.toMap(AquisicaoItemEntity::getId, i -> i));
        LocalDateTime agora = LocalDateTime.now();
        List<TransferenciaEntity> transferencias = new ArrayList<>();
        pedidos.forEach((item, pedida) -> {
            AquisicaoItemEntity i = lotes.get(item);
            if (i == null)
                throw new RegistroIncompativelException("O saldo desta compra mudou: abra a reposição de novo");
            Compra l = compra(i);
            double quantidade = arredondar(pedida);
            if (quantidade <= 0)
                throw new RegistroIncompativelException("A quantidade precisa ser maior que zero");
            if (!l.fracionada() && quantidade != Math.rint(quantidade))
                throw new RegistroIncompativelException(l.mercadoria() + ": só " + l.unidade() + " inteira");
            if (quantidade > l.saldo())
                throw new RegistroIncompativelException(l.mercadoria() + ": a nota nº " + l.nota() + " tem só " + texto(l.saldo()) + " " + l.unidade());
            TransferenciaEntity t = new TransferenciaEntity();
            t.setRegistro(agora);
            t.setAquisicao(l.aquisicao());
            t.setItem(l.item());
            t.setMercadoria(i.getMercadoria().getId());
            t.setProduto(p.getId());
            t.setQuantidade(quantidade);
            t.setFator(l.fator());
            t.setEntrada(arredondar(quantidade * l.fator()));
            if (i.getLote() != null)
                t.setLote(new Lote(i.getLote().getNumero(), i.getLote().getValidade()));
            t.setEmpresa(p.getEmpresa());
            transferencias.add(t);
        });
        for (TransferenciaEntity t : transferencias) {
            if (repository.baixarItem(t.getItem(), t.getQuantidade()) == 0)
                throw new RegistroIncompativelException("O saldo desta compra mudou: abra a reposição de novo");
            repository.baixarMercadoria(t.getMercadoria(), t.getQuantidade());
            repository.subirProduto(t.getProduto(), t.getEntrada());
            repository.save(t);
        }
        log.info("Produto {} reposto: {} transferência(s)", p.getId(), transferencias.size());
        return produtoService.detalhe(produtoId);
    }

    // completo = false: há mais do que o limite; aparecem só as mais recentes
    public record Historico(List<TransferenciaResponse> transferencias, boolean completo) {
    }

    public Historico historico(LocalDate de, LocalDate ate, Integer produto) {
        if (de != null && ate != null && de.isAfter(ate))
            throw new RegistroIncompativelException("A data inicial é depois da final");
        List<TransferenciaResponse> lista = repository.historico(empresaService.atual().getId(),
                (de == null ? LocalDate.of(2000, 1, 1) : de).atStartOfDay(),
                (ate == null ? LocalDate.of(2999, 12, 31) : ate).plusDays(1).atStartOfDay(),
                produto == null ? 0 : produto, Limit.of(LIMITE + 1));
        return new Historico(lista.stream().limit(LIMITE).toList(), lista.size() <= LIMITE);
    }

    private static Compra compra(AquisicaoItemEntity i) {
        AquisicaoEntity a = i.getAquisicao();
        MercadoriaEntity m = i.getMercadoria();
        return new Compra(i.getId(), a.getId(), a.getNumero(), a.getEmissao(), m.getFornecedor().getNome(), m.getNome(), m.getUnidade(),
                FRACIONADAS.contains(m.getUnidade()) || i.getSaldo() != Math.rint(i.getSaldo()), i.getPreco(), i.getSaldo(), m.getConversao().getFator(), i.getLote());
    }

    private static double arredondar(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    private static String texto(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v).replace('.', ',');
    }
}
