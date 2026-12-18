package simplespdv.app.operacoes.venda;

import simplespdv.app.acessos.UsuarioEntity;
import simplespdv.app.acessos.UsuarioRepository;
import simplespdv.app.cadastros.cadastro.NominalService;
import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.cadastros.produto.ProdutoRepository;
import simplespdv.app.cadastros.produto.ProdutoTipo;
import simplespdv.app.comum.Data;
import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.operacao.OperacaoEntity;
import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import simplespdv.app.operacoes.operacao.OperacaoRepository;
import simplespdv.app.operacoes.operacao.OperacaoStatus;
import simplespdv.app.operacoes.operacao.OperacaoTipo;
import simplespdv.app.operacoes.operacao.OperacaoValor;
import simplespdv.app.operacoes.operacao.item.OperacaoItemEntity;
import simplespdv.app.operacoes.operacao.item.OperacaoItemValor;
import simplespdv.app.operacoes.operacao.item.ProdutoItem;
import simplespdv.app.operacoes.pagamento.MeioPagamento;
import simplespdv.app.operacoes.pagamento.PagamentoEntity;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Identificacao;
import simplespdv.infra.util.Textos;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Venda do PDV (operação V concluída): baixa no estoque de quem controla e pagamento em vários meios. Desconto e
 * acréscimo entram no total. Pix, Dinheiro, Débito e Crédito entram pagos (troco só no dinheiro). Pago a menos, o
 * restante fica a receber do cliente (Z, a prazo no vencimento escolhido).
 */
@Slf4j
@Service
public class VendaService {
    private static final String CLIENTE_BALCAO = "Cliente Balcão";
    private static final String TITULO = "Venda";
    private static final Set<MeioPagamento> MEIOS_PAGOS = Set.of(MeioPagamento.P, MeioPagamento.R, MeioPagamento.D, MeioPagamento.C);
    private static final int OBSERVACAO_PAGAMENTO = 255;

    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private OperacaoRepository operacaoRepository;
    @Autowired
    private NominalService nominalService;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    @Transactional
    public VendaResponse concluir(VendaRequest requisicao) {
        if (requisicao.getItens() == null || requisicao.getItens().isEmpty())
            throw new RegistroIncompativelException("Adicione ao menos um produto");
        // o mesmo produto em mais de uma linha vira um item só
        Map<Integer, Double> quantidades = new LinkedHashMap<>();
        for (VendaRequest.Item item : requisicao.getItens()) {
            if (item.getProduto() == null || item.getQuantidade() == null || item.getQuantidade() <= 0)
                throw new RegistroIncompativelException("Informe o produto e a quantidade maior que zero");
            quantidades.merge(item.getProduto(), item.getQuantidade(), Double::sum);
        }
        Integer empresa = requisicaoInfo.getEmpresa();
        Integer usuario = requisicaoInfo.getUsuario();
        Data agora = Data.of();

        OperacaoEntity operacao = new OperacaoEntity();
        for (Map.Entry<Integer, Double> entrada : quantidades.entrySet()) {
            ProdutoEntity produto = produto(entrada.getKey(), empresa);
            double quantidade = arredondar(entrada.getValue(), 3);
            // baixa o estoque de quem controla; a venda nunca é barrada por falta de saldo
            produtoRepository.movimentarEstoque(produto.getId(), -quantidade);
            operacao.getItens().add(item(produto, quantidade, agora, empresa));
        }
        double original = arredondar(operacao.getItens().stream().mapToDouble(i -> i.getValor().getTotal()).sum(), 2);
        // ajuste do atendimento no total (os itens ficam com o preço do cadastro)
        double acrescimo = arredondar(requisicao.getAcrescimo() == null ? 0 : requisicao.getAcrescimo(), 2);
        double desconto = arredondar(requisicao.getDesconto() == null ? 0 : requisicao.getDesconto(), 2);
        if (acrescimo < 0 || desconto < 0)
            throw new RegistroIncompativelException("Desconto e acréscimo não podem ser negativos");
        if (desconto > original + acrescimo)
            throw new RegistroIncompativelException("O desconto não pode passar do valor da venda");
        double total = arredondar(original + acrescimo - desconto, 2);

        operacao.setData(agora);
        operacao.setStatus(OperacaoStatus.C);
        operacao.setTipo(OperacaoTipo.V);
        operacao.setTitulo(TITULO);
        operacao.setNominal(nominal(requisicao.getNominal(), empresa));
        operacao.setLocalizador(Identificacao.localizador());
        OperacaoValor valor = new OperacaoValor();
        valor.setOriginal(original);
        valor.setAcrescimo(acrescimo);
        valor.setDesconto(desconto);
        valor.setAtual(total);
        operacao.setValor(valor);
        operacao.setEmpresa(empresa);
        operacao.setUsuario(usuario);
        operacao.setAtendente(atendente(requisicao.getAtendente(), usuario, empresa));
        if (requisicao.getObservacao() != null && !requisicao.getObservacao().isBlank())
            operacao.setObservacao(Textos.ajusta(requisicao.getObservacao().trim(), 2000));

        Cobranca cobranca = cobrar(operacao, requisicao, total, empresa, usuario);
        operacao.atualizarRestante();
        operacaoRepository.save(operacao);

        VendaResponse resposta = new VendaResponse();
        resposta.setId(operacao.getId());
        resposta.setLocalizador(operacao.getLocalizador());
        resposta.setTotal(total);
        resposta.setTroco(cobranca.troco);
        resposta.setRestante(cobranca.restante);
        resposta.setPagamento(cobranca.previsto == null ? null : cobranca.previsto.getId());
        log.info("Venda {} concluída: total {}, troco {}, restante {}{}", operacao.getId(), total, cobranca.troco,
                cobranca.restante, cobranca.restante > 0 ? " a prazo " + cobranca.vencimento : "");
        return resposta;
    }

    // quem atendeu: o escolhido no PDV (usuário ativo da loja) ou, sem escolha, o logado
    private Integer atendente(Integer escolhido, Integer usuario, Integer empresa) {
        if (escolhido == null || escolhido.equals(usuario))
            return usuario;
        UsuarioEntity atendente = usuarioRepository.findById(escolhido)
                .filter(u -> Objects.equals(u.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Atendente", escolhido));
        if (atendente.isInativo())
            throw new RegistroIncompativelException("O atendente " + atendente.getNome() + " está inativo");
        return atendente.getId();
    }

    // resultado do checkout: troco (dinheiro), o que ficou a prazo e o pagamento previsto criado (nulo sem restante)
    private static class Cobranca {
        double troco;
        double restante;
        PagamentoEntity previsto;
        LocalDate vencimento;
    }

    /**
     * Cada meio pago (Pix, Dinheiro, Débito, Crédito) vira um pagamento realizado; o que passar do total sai do
     * dinheiro (troco). Pago a menos: o restante vira um previsto (Z) e exige o cliente identificado na venda.
     */
    private Cobranca cobrar(OperacaoEntity operacao, VendaRequest requisicao, double aCobrar, Integer empresa, Integer usuario) {
        Map<MeioPagamento, Double> porMeio = new EnumMap<>(MeioPagamento.class);
        if (requisicao.getPagamentos() != null)
            for (VendaRequest.Pagamento pagamento : requisicao.getPagamentos()) {
                if (pagamento.getMeio() == null || pagamento.getValor() == null || pagamento.getValor() <= 0)
                    continue;
                if (!MEIOS_PAGOS.contains(pagamento.getMeio()))
                    throw new RegistroIncompativelException("Meio de pagamento não aceito no PDV: " + pagamento.getMeio().getLegenda());
                porMeio.merge(pagamento.getMeio(), pagamento.getValor(), Double::sum);
            }
        double pago = arredondar(porMeio.values().stream().mapToDouble(Double::doubleValue).sum(), 2);
        Cobranca cobranca = new Cobranca();
        cobranca.troco = Math.max(arredondar(pago - aCobrar, 2), 0);
        double dinheiro = porMeio.getOrDefault(MeioPagamento.R, 0.0);
        if (cobranca.troco > dinheiro + 0.001)
            throw new RegistroIncompativelException("Só o dinheiro pode passar do total: confira os valores dos outros meios");
        if (cobranca.troco > 0)
            porMeio.put(MeioPagamento.R, arredondar(dinheiro - cobranca.troco, 2));
        cobranca.restante = Math.max(arredondar(aCobrar - pago, 2), 0);

        Nominal pagador = operacao.getNominal();
        boolean identificado = pagador != null && pagador.getCliente() != null;
        if (cobranca.restante > 0) {
            cobranca.vencimento = vencimentoDoRestante(requisicao.getRestante(), identificado);
        }
        String descricao = Textos.ajusta(operacao.getTitulo(), OBSERVACAO_PAGAMENTO);
        porMeio.forEach((meio, quanto) -> {
            if (quanto > 0)
                operacao.getPagamentos().add(pago(meio, arredondar(quanto, 2), pagador, descricao, empresa, usuario));
        });
        if (cobranca.restante > 0) {
            // compensação futura: a prazo (Z)
            cobranca.previsto = pagamento(MeioPagamento.Z, cobranca.restante, pagador, descricao, empresa, usuario);
            cobranca.previsto.setVencimento(cobranca.vencimento);
            cobranca.previsto.setPrazo(cobranca.vencimento);
            operacao.getPagamentos().add(cobranca.previsto);
        }
        return cobranca;
    }

    // cliente da empresa; sem id = "Cliente Balcão" (só o nome)
    public Nominal nominal(Nominal informado, Integer empresa) {
        Nominal nominal = nominalService.cliente(informado, empresa);
        if (nominal == null) {
            nominal = new Nominal();
            nominal.setNome(CLIENTE_BALCAO);
        }
        return nominal;
    }

    // a prazo: precisa de alguém para cobrar
    private LocalDate vencimentoDoRestante(VendaRequest.Restante restante, boolean clienteIdentificado) {
        LocalDate hoje = LocalDate.now();
        if (!clienteIdentificado)
            throw new RegistroIncompativelException("Informe o cliente: o restante a prazo fica a receber dele");
        if (restante == null || restante.getVencimento() == null)
            throw new RegistroIncompativelException("Informe o vencimento do restante");
        if (restante.getVencimento().isBefore(hoje))
            throw new RegistroIncompativelException("O vencimento do restante não pode estar no passado");
        return restante.getVencimento();
    }

    // produto (P) ativo da loja
    private ProdutoEntity produto(Integer id, Integer empresa) {
        ProdutoEntity produto = produtoRepository.findById(id)
                .filter(p -> Objects.equals(p.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroIncompativelException("Produto não localizado: " + id));
        if (produto.getTipo() != ProdutoTipo.P)
            throw new RegistroIncompativelException(produto.getNome() + " não é um produto");
        if (produto.isInativo())
            throw new RegistroIncompativelException(produto.getNome() + " está inativo");
        return produto;
    }

    // preço com a promoção do produto (desconto %), como o PDV mostra
    public static double precoFinal(ProdutoEntity produto) {
        return arredondar(produto.getPreco() * (1 - produto.getDesconto() / 100), 2);
    }

    // preço do cadastro × quantidade; a promoção do produto vira o desconto do item (o desconto/acréscimo do
    // atendimento fica no total da operação)
    public static OperacaoItemEntity item(ProdutoEntity produto, double quantidade, Data agora, Integer empresa) {
        OperacaoItemValor valor = new OperacaoItemValor();
        valor.setPreco(produto.getPreco());
        valor.setSubtotal(arredondar(produto.getPreco() * quantidade, 2));
        valor.setTotal(arredondar(precoFinal(produto) * quantidade, 2));
        valor.setDesconto(arredondar(valor.getSubtotal() - valor.getTotal(), 2));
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

    private static PagamentoEntity pago(MeioPagamento meio, double valor, Nominal nominal, String descricao, Integer empresa, Integer usuario) {
        PagamentoEntity pagamento = pagamento(meio, valor, nominal, descricao, empresa, usuario);
        pagamento.compensar(meio, valor, LocalDate.now(), usuario);
        return pagamento;
    }

    private static PagamentoEntity pagamento(MeioPagamento meio, double valor, Nominal nominal, String descricao, Integer empresa, Integer usuario) {
        PagamentoEntity pagamento = new PagamentoEntity();
        pagamento.setMeio(meio);
        pagamento.setMovimento(OperacaoMovimento.R);
        pagamento.setValor(valor);
        pagamento.setNominal(Nominal.copia(nominal));
        pagamento.setObservacao(descricao);
        pagamento.setUsuario(usuario);
        pagamento.setEmpresa(empresa);
        return pagamento;
    }

    public static double arredondar(double valor, int casas) {
        double fator = Math.pow(10, casas);
        return Math.round(valor * fator) / fator;
    }
}
