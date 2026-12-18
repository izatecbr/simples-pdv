package simplespdv.app.operacoes.aquisicao;

import simplespdv.app.cadastros.cadastro.NominalService;
import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.cadastros.produto.ProdutoRepository;
import simplespdv.app.cadastros.produto.ProdutoTipo;
import simplespdv.app.comum.Data;
import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.operacao.OperacaoEntity;
import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import simplespdv.app.operacoes.operacao.OperacaoRepository;
import simplespdv.app.operacoes.operacao.OperacaoTipo;
import simplespdv.app.operacoes.operacao.OperacaoValor;
import simplespdv.app.operacoes.operacao.item.OperacaoItemEntity;
import simplespdv.app.operacoes.operacao.item.OperacaoItemValor;
import simplespdv.app.operacoes.operacao.item.ProdutoItem;
import simplespdv.app.operacoes.pagamento.MeioPagamento;
import simplespdv.app.operacoes.pagamento.PagamentoEntity;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Identificacao;
import simplespdv.infra.util.Textos;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/**
 * Compra (operação A: itens com o custo pago, entrada no estoque e o pagamento ao fornecedor, pago agora ou
 * a prazo em Pagamentos › Previstos) e Entrada (operação E: só estoque, sem valor nem pagamento). Só produtos tipo P;
 * o saldo sobe apenas nos que controlam estoque. A importação do XML da NF-e entra na Compra depois.
 */
@Slf4j
@Service
public class AquisicaoService {
    private static final Set<MeioPagamento> MEIOS_PAGOS = Set.of(MeioPagamento.P, MeioPagamento.R, MeioPagamento.D, MeioPagamento.C);
    private static final int OBSERVACAO_PAGAMENTO = 255;

    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private OperacaoRepository operacaoRepository;
    @Autowired
    private NominalService nominalService;
    @Autowired
    private RequisicaoInfo requisicaoInfo;
    @Autowired
    private EntradaRepository entradaRepository;

    // as entradas avulsas da empresa, as mais recentes primeiro
    public Page<EntradaRepository.Linha> entradas(Pageable pageable) {
        return entradaRepository.listar(requisicaoInfo.getEmpresa(), pageable);
    }

    @Transactional
    public AquisicaoResponse comprar(CompraRequest requisicao) {
        if (requisicao.getItens() == null || requisicao.getItens().isEmpty())
            throw new RegistroIncompativelException("Adicione ao menos um produto");
        Integer empresa = requisicaoInfo.getEmpresa();
        Integer usuario = requisicaoInfo.getUsuario();
        Nominal fornecedor = nominalService.fornecedor(requisicao.getNominal(), empresa);
        if (fornecedor == null)
            throw new RegistroIncompativelException("Informe o fornecedor da compra");
        CompraRequest.Pagamento pagamento = requisicao.getPagamento();
        if (pagamento == null || pagamento.getMeio() == null)
            throw new RegistroIncompativelException("Informe como a compra foi paga: um meio ou a prazo");
        boolean prazo = pagamento.getMeio() == MeioPagamento.Z;
        if (!prazo && !MEIOS_PAGOS.contains(pagamento.getMeio()))
            throw new RegistroIncompativelException("Meio de pagamento não aceito na compra: " + pagamento.getMeio().getLegenda());
        if (prazo && pagamento.getVencimento() == null)
            throw new RegistroIncompativelException("Informe o vencimento do pagamento ao fornecedor");

        Data agora = Data.of();
        OperacaoEntity operacao = nova(OperacaoTipo.A, "Compra", fornecedor, requisicao.getDocumento(), requisicao.getObservacao(),
                agora, empresa, usuario);
        for (CompraRequest.Item item : requisicao.getItens()) {
            if (item.getProduto() == null || item.getQuantidade() == null || item.getQuantidade() <= 0)
                throw new RegistroIncompativelException("Informe o produto e a quantidade maior que zero");
            if (item.getCusto() == null || item.getCusto() < 0)
                throw new RegistroIncompativelException("Informe o custo de cada produto");
            ProdutoEntity produto = produto(item.getProduto(), empresa);
            double quantidade = arredondar(item.getQuantidade(), 3);
            produtoRepository.movimentarEstoque(produto.getId(), quantidade);
            operacao.getItens().add(item(produto, quantidade, arredondar(item.getCusto(), 2), agora, empresa));
        }
        double total = totalizar(operacao);
        if (total <= 0)
            throw new RegistroIncompativelException("O total da compra precisa ser maior que zero");

        PagamentoEntity pago = new PagamentoEntity();
        pago.setMeio(pagamento.getMeio());
        pago.setMovimento(OperacaoMovimento.D);
        pago.setValor(total);
        pago.setNominal(Nominal.copia(fornecedor));
        pago.setDocumento(operacao.getNumero());
        pago.setObservacao(Textos.ajusta("Compra - " + fornecedor.getNome(), OBSERVACAO_PAGAMENTO));
        pago.setUsuario(usuario);
        pago.setEmpresa(empresa);
        LocalDate dia = prazo ? pagamento.getVencimento() : LocalDate.now();
        pago.setVencimento(dia);
        pago.setPrazo(dia);
        // pago agora = compensado; a prazo (Z) fica de compensação futura (Pagamentos › Previstos)
        if (!prazo)
            pago.compensar(pagamento.getMeio(), total, dia, usuario);
        operacao.getPagamentos().add(pago);
        operacao.atualizarRestante();
        operacaoRepository.save(operacao);
        log.info("Compra {} lançada: fornecedor {}, {} item(ns), total {}, {}", operacao.getId(), fornecedor.getNome(),
                operacao.getItens().size(), total, prazo ? "a prazo " + dia : "paga em " + pagamento.getMeio());
        return new AquisicaoResponse(operacao.getId(), operacao.getLocalizador(), total);
    }

    @Transactional
    public AquisicaoResponse entrada(EntradaRequest requisicao) {
        if (requisicao.getItens() == null || requisicao.getItens().isEmpty())
            throw new RegistroIncompativelException("Adicione ao menos um produto");
        Integer empresa = requisicaoInfo.getEmpresa();
        Integer usuario = requisicaoInfo.getUsuario();
        Nominal fornecedor = nominalService.fornecedor(requisicao.getNominal(), empresa);
        Data agora = Data.of();
        OperacaoEntity operacao = nova(OperacaoTipo.E, "Entrada", fornecedor, requisicao.getDocumento(), requisicao.getObservacao(),
                agora, empresa, usuario);
        for (EntradaRequest.Item item : requisicao.getItens()) {
            if (item.getProduto() == null || item.getQuantidade() == null || item.getQuantidade() <= 0)
                throw new RegistroIncompativelException("Informe o produto e a quantidade maior que zero");
            ProdutoEntity produto = produto(item.getProduto(), empresa);
            double quantidade = arredondar(item.getQuantidade(), 3);
            produtoRepository.movimentarEstoque(produto.getId(), quantidade);
            operacao.getItens().add(item(produto, quantidade, 0, agora, empresa));
        }
        totalizar(operacao);
        operacao.atualizarRestante();
        operacaoRepository.save(operacao);
        log.info("Entrada {} lançada: {} item(ns)", operacao.getId(), operacao.getItens().size());
        return new AquisicaoResponse(operacao.getId(), operacao.getLocalizador(), 0);
    }

    private static OperacaoEntity nova(OperacaoTipo tipo, String titulo, Nominal fornecedor, String documento, String observacao,
                                       Data agora, Integer empresa, Integer usuario) {
        OperacaoEntity operacao = new OperacaoEntity();
        operacao.setData(agora);
        operacao.setTipo(tipo);
        operacao.setTitulo(titulo);
        operacao.setLocalizador(Identificacao.localizador());
        operacao.setNominal(fornecedor);
        operacao.setNumero(documento == null || documento.isBlank() ? null : Textos.ajusta(documento.trim(), 20));
        operacao.setObservacao(observacao == null || observacao.isBlank() ? null : observacao.trim());
        operacao.setEmpresa(empresa);
        operacao.setUsuario(usuario);
        return operacao;
    }

    // só produto (tipo P) ativo da própria empresa
    private ProdutoEntity produto(Integer id, Integer empresa) {
        ProdutoEntity produto = produtoRepository.findById(id)
                .filter(p -> Objects.equals(p.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroIncompativelException("Produto não localizado: " + id));
        if (produto.getTipo() != ProdutoTipo.P)
            throw new RegistroIncompativelException(produto.getNome() + " não é um produto (serviço não tem estoque)");
        if (produto.isInativo())
            throw new RegistroIncompativelException(produto.getNome() + " está inativo");
        return produto;
    }

    // custo × quantidade (entrada: custo 0)
    private static OperacaoItemEntity item(ProdutoEntity produto, double quantidade, double custo, Data agora, Integer empresa) {
        OperacaoItemValor valor = new OperacaoItemValor();
        valor.setPreco(custo);
        valor.setSubtotal(arredondar(custo * quantidade, 2));
        valor.setTotal(valor.getSubtotal());
        ProdutoItem produtoItem = new ProdutoItem();
        produtoItem.setId(produto.getId());
        produtoItem.setNome(produto.getNome());
        produtoItem.setUnidade(produto.getUnidade());
        produtoItem.setSku(produto.getSku());
        OperacaoItemEntity item = new OperacaoItemEntity();
        Data data = new Data();
        data.setDia(agora.getDia());
        data.setHora(agora.getHora());
        item.setData(data);
        item.setEmpresa(empresa);
        item.setProduto(produtoItem);
        item.setQuantidade(quantidade);
        item.setValor(valor);
        return item;
    }

    private static double totalizar(OperacaoEntity operacao) {
        double total = arredondar(operacao.getItens().stream().mapToDouble(i -> i.getValor().getTotal()).sum(), 2);
        OperacaoValor valor = new OperacaoValor();
        valor.setOriginal(total);
        valor.setAtual(total);
        operacao.setValor(valor);
        return total;
    }

    private static double arredondar(double valor, int casas) {
        double fator = Math.pow(10, casas);
        return Math.round(valor * fator) / fator;
    }
}
