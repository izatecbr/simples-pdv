package simplespdv.app.fiscais;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import simplespdv.app.acessos.EmpresaEntity;
import simplespdv.app.acessos.EmpresaRepository;
import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.cadastros.produto.ProdutoRepository;
import simplespdv.app.cadastros.produto.ProdutoTipo;
import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.operacao.OperacaoEntity;
import simplespdv.app.operacoes.operacao.OperacaoFiscal;
import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import simplespdv.app.operacoes.operacao.OperacaoRepository;
import simplespdv.app.operacoes.operacao.OperacaoStatus;
import simplespdv.app.operacoes.operacao.OperacaoTipo;
import simplespdv.app.operacoes.operacao.item.OperacaoItemEntity;
import simplespdv.app.operacoes.pagamento.MeioPagamento;
import simplespdv.app.operacoes.pagamento.PagamentoEntity;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * NFC-e da venda pelo izapay-nfe (a API da IzaTec): aqui só se monta o pedido a partir da venda e se guarda o
 * vínculo na operação (fiscal_tipo, fiscal_id, fiscal_numero, fiscal_autorizada); gerar, assinar, transmitir, numerar
 * e guardar o XML é com ele (o cupom é reimpresso a partir do XML, pedido pelo fiscal_id).
 * - "CPF na nota" informado agora vale para a venda (e os pagamentos).
 * - Desconto/acréscimo da venda rateados por TODOS os itens (o último fica com a sobra); só os produtos com o fiscal
 *   ativo entram na nota, cada um com a sua parte. Os pagamentos vão como estão: o izapay-nfe os ajusta ao total.
 * - A mesma venda enviada de novo não gera outra nota: o izapay-nfe devolve a que existe (ou consulta a que ficou sem
 *   resposta antes de reenviar).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NfceService {
    // meio de pagamento -> o meio no izapay-nfe; o que ficou a receber (a prazo) entra como PRAZO
    private static final Map<MeioPagamento, String> MEIOS = Map.of(MeioPagamento.R, "DINHEIRO", MeioPagamento.P, "PIX",
            MeioPagamento.C, "CREDITO", MeioPagamento.D, "DEBITO", MeioPagamento.B, "BOLETO", MeioPagamento.Z, "PRAZO");

    private final OperacaoRepository operacaoRepository;
    private final EmpresaRepository empresaRepository;
    private final ProdutoRepository produtoRepository;
    private final FiscalJson fiscalJson;
    private final IzapayNfe izapayNfe;
    private final RequisicaoInfo requisicaoInfo;
    private final TransactionTemplate transacao;

    // vendas com emissão em andamento: dois F8 não enviam a mesma venda junto
    private final Set<Integer> emitindo = ConcurrentHashMap.newKeySet();

    public NotaFiscal emitir(Integer id, String cpfCnpj) {
        if (!emitindo.add(id))
            throw new RegistroIncompativelException("A NFC-e desta venda já está sendo emitida");
        try {
            return emitirUmaVez(id, cpfCnpj);
        } finally {
            emitindo.remove(id);
        }
    }

    private NotaFiscal emitirUmaVez(Integer id, String cpfCnpj) {
        Integer empresa = requisicaoInfo.getEmpresa();
        // a venda já autorizada: devolve a nota (o PDV só imprime)
        OperacaoFiscal atual = venda(id, empresa).getFiscal();
        if (atual != null && Boolean.TRUE.equals(atual.getAutorizada()))
            return nota(atual);
        String cnpj = cnpj(empresa);
        Map<String, Object> pedido = transacao.execute(s -> pedido(id, empresa, cpfCnpj));
        NotaFiscal nota = izapayNfe.emitir(cnpj, pedido);
        guardar(id, nota);
        log.info("NFC-e da venda {}: nº {}/{} {} {}", id, nota.getNumero(), nota.getSerie(), nota.getStatus(), nota.getMotivo());
        return nota;
    }

    // a NFC-e da venda (o vínculo guardado aqui)
    public NotaFiscal buscar(Integer id) {
        return nota(vinculo(id));
    }

    // a situação na SEFAZ (e, autorizada lá, registra aqui)
    public NotaFiscal consultar(Integer id) {
        Integer empresa = requisicaoInfo.getEmpresa();
        NotaFiscal consultada = izapayNfe.consultar(cnpj(empresa), vinculo(id).getId());
        guardar(id, consultada);
        return consultada;
    }

    // o XML autorizado (o PDV monta o cupom a partir dele)
    public byte[] xml(Integer id) {
        Integer empresa = requisicaoInfo.getEmpresa();
        return izapayNfe.xml(cnpj(empresa), vinculo(id).getId());
    }

    private Map<String, Object> pedido(Integer id, Integer empresa, String cpfCnpj) {
        OperacaoEntity operacao = venda(id, empresa);
        if (operacao.getTipo() != OperacaoTipo.V)
            throw new RegistroIncompativelException("A NFC-e é emitida só para vendas");
        if (operacao.getStatus() == OperacaoStatus.L)
            throw new RegistroIncompativelException("Venda cancelada: não emite NFC-e");

        // "CPF na nota": informado agora vale para a venda
        if (cpfCnpj != null && !cpfCnpj.isBlank()) {
            String documento = cpfCnpj.replaceAll("\\D", "");
            if (documento.length() != 11 && documento.length() != 14)
                throw new RegistroIncompativelException("CPF/CNPJ na nota inválido");
            if (operacao.getNominal() == null)
                operacao.setNominal(new Nominal());
            operacao.getNominal().setCpfCnpj(documento);
            // o Nominal é copiado nos pagamentos: mantém a mesma pessoa em todos
            for (PagamentoEntity pagamento : operacao.getPagamentos()) {
                if (pagamento.getNominal() == null)
                    pagamento.setNominal(operacao.getNominal().copia());
                else
                    pagamento.getNominal().setCpfCnpj(documento);
            }
        }

        List<OperacaoItemEntity> itens = operacao.getItens().stream().filter(i -> !i.isRemovido()).toList();
        if (itens.isEmpty())
            throw new RegistroIncompativelException("Venda sem itens");
        double original = itens.stream().mapToDouble(i -> i.getValor().getSubtotal()).sum();
        double desconto = operacao.getValor().getDesconto();
        double acrescimo = operacao.getValor().getAcrescimo();
        double descontoRateado = 0, acrescimoRateado = 0, totalVenda = 0;
        List<Map<String, Object>> itensNota = new ArrayList<>();
        for (int i = 0; i < itens.size(); i++) {
            OperacaoItemEntity item = itens.get(i);
            boolean ultimo = i == itens.size() - 1;
            double subtotal = item.getValor().getSubtotal();
            double desc = ultimo ? arredondar(desconto - descontoRateado) : arredondar(original == 0 ? 0 : desconto * subtotal / original);
            double acre = ultimo ? arredondar(acrescimo - acrescimoRateado) : arredondar(original == 0 ? 0 : acrescimo * subtotal / original);
            descontoRateado += desc;
            acrescimoRateado += acre;
            desc = arredondar(desc + item.getValor().getDesconto());
            acre = arredondar(acre + item.getValor().getAcrescimo());
            totalVenda += subtotal - desc + acre;

            ProdutoEntity produto = produtoRepository.findById(item.getProduto().getId())
                    .orElseThrow(() -> new RegistroNaoLocalizadoException("Produto", item.getProduto().getId()));
            ProdutoFiscal fiscal = produto.getTipo() == ProdutoTipo.P ? fiscalJson.ler(produto.getFiscal(), ProdutoFiscal.class, produto.getNome()) : null;
            // sem fiscal ativo (ou serviço): fora do cupom
            if (fiscal == null || !fiscal.isAtivo())
                continue;
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("ncm", fiscal.getNcm());
            f.put("cest", fiscal.getCest());
            f.put("indEscala", fiscal.getIndEscala());
            f.put("cfop", fiscal.getCfop());
            f.put("origem", fiscal.getOrigem());
            f.put("csosn", fiscal.getCsosn());
            f.put("pisCst", fiscal.getPisCst());
            f.put("cofinsCst", fiscal.getCofinsCst());
            f.put("ean", fiscal.getEan());
            f.put("cclasstrib", fiscal.getCclasstrib());
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("codigo", String.valueOf(produto.getId()));
            linha.put("descricao", item.getProduto().getNome());
            linha.put("unidade", item.getProduto().getUnidade() == null ? "UN" : item.getProduto().getUnidade().getSigla());
            linha.put("quantidade", item.getQuantidade());
            linha.put("preco", item.getValor().getPreco());
            linha.put("desconto", desc);
            linha.put("acrescimo", acre);
            linha.put("fiscal", f);
            itensNota.add(linha);
        }
        if (Math.abs(arredondar(totalVenda) - operacao.getValor().getAtual()) > 0.009)
            throw new RegistroIncompativelException("O total dos itens (" + arredondar(totalVenda) + ") não bate com o da venda (" + operacao.getValor().getAtual() + ")");
        if (itensNota.isEmpty())
            throw new RegistroIncompativelException("Nenhum item desta venda tem o fiscal ativo: não há o que emitir (aba Fiscal do produto)");

        List<Map<String, Object>> pagamentos = new ArrayList<>();
        for (PagamentoEntity pagamento : operacao.getPagamentos()) {
            if (pagamento.isCancelado() || pagamento.getMovimento() != OperacaoMovimento.R)
                continue;
            MeioPagamento meio = pagamento.isRealizado() && pagamento.getCompensacao().getMeio() != null
                    ? pagamento.getCompensacao().getMeio() : pagamento.getMeio();
            pagamentos.add(Map.of("meio", MEIOS.getOrDefault(meio, "OUTROS"), "valor", arredondar(pagamento.getTotal())));
        }

        Map<String, Object> nota = new LinkedHashMap<>();
        Nominal nominal = operacao.getNominal();
        if (nominal != null && nominal.getCpfCnpj() != null && !nominal.getCpfCnpj().isBlank()) {
            Map<String, Object> destinatario = new LinkedHashMap<>();
            destinatario.put("cpfCnpj", nominal.getCpfCnpj());
            // o nome só do cliente cadastrado (o de balcão vai só com o CPF)
            if (nominal.getCliente() != null)
                destinatario.put("nome", nominal.getNome());
            nota.put("destinatario", destinatario);
        }
        nota.put("itens", itensNota);
        nota.put("pagamentos", pagamentos);
        operacaoRepository.save(operacao);

        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("emitente", cnpj(empresa));
        pedido.put("modelo", "NFCE");
        pedido.put("operacao", String.valueOf(id));
        pedido.put("nota", nota);
        return pedido;
    }

    private void guardar(Integer id, NotaFiscal nota) {
        transacao.executeWithoutResult(s -> operacaoRepository.findById(id).ifPresent(o -> {
            OperacaoFiscal fiscal = new OperacaoFiscal();
            fiscal.setTipo(nota.getModelo() == null ? "NFCE" : nota.getModelo());
            fiscal.setId(nota.getId());
            fiscal.setNumero(nota.getNumero());
            fiscal.setAutorizada("AU".equals(nota.getStatus()));
            o.setFiscal(fiscal);
            operacaoRepository.save(o);
        }));
    }

    private OperacaoEntity venda(Integer id, Integer empresa) {
        return operacaoRepository.findById(id)
                .filter(o -> Objects.equals(o.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Operação", id));
    }

    // o vínculo da venda com a nota (sem: 404)
    private OperacaoFiscal vinculo(Integer id) {
        OperacaoFiscal fiscal = venda(id, requisicaoInfo.getEmpresa()).getFiscal();
        if (fiscal == null || fiscal.getId() == null)
            throw new RegistroNaoLocalizadoException("NFC-e da venda", id);
        return fiscal;
    }

    // a nota a partir do vínculo (o detalhe, como chave e protocolo, está no XML)
    private static NotaFiscal nota(OperacaoFiscal fiscal) {
        boolean autorizada = Boolean.TRUE.equals(fiscal.getAutorizada());
        NotaFiscal nota = new NotaFiscal();
        nota.setId(fiscal.getId());
        nota.setModelo(fiscal.getTipo());
        nota.setNumero(fiscal.getNumero());
        nota.setStatus(autorizada ? "AU" : null);
        nota.setStatusLegenda(autorizada ? "Autorizada" : "Não autorizada");
        return nota;
    }

    // o emitente: o CNPJ da loja (o mesmo cadastrado no izapay-nfe)
    private String cnpj(Integer empresa) {
        EmpresaEntity e = empresaRepository.findById(empresa).orElseThrow();
        String cnpj = e.getCpfCnpj() == null ? "" : e.getCpfCnpj().replaceAll("\\D", "");
        if (cnpj.length() != 14)
            throw new RegistroIncompativelException("Informe o CNPJ da loja nas Configurações para emitir a NFC-e");
        return cnpj;
    }

    private static double arredondar(double valor) {
        return Math.round(valor * 100) / 100.0;
    }
}
