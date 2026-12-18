package simplespdv.app.operacoes.lancamento;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.cadastros.cadastro.NominalService;
import simplespdv.app.comum.Data;
import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.operacao.OperacaoEntity;
import simplespdv.app.operacoes.operacao.OperacaoRepository;
import simplespdv.app.operacoes.operacao.OperacaoStatus;
import simplespdv.app.operacoes.operacao.OperacaoTipo;
import simplespdv.app.operacoes.operacao.OperacaoValor;
import simplespdv.app.operacoes.pagamento.MeioPagamento;
import simplespdv.app.operacoes.pagamento.PagamentoEntity;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Identificacao;
import simplespdv.infra.util.Textos;

import java.time.LocalDate;
import java.util.Set;

/**
 * Lançamento no caixa (fluxo de caixa, sem a pagar nem a receber): Receber cria uma Receita (R) e Pagar uma Despesa (D),
 * cada uma com um pagamento já compensado hoje no meio escolhido (Dinheiro, Pix, Crédito ou Débito). Entra nas
 * Movimentações e no caixa do período como as vendas e as compras. Lançado não se altera: um engano se corrige com um
 * lançamento contrário.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LancamentoService {
    private static final Set<MeioPagamento> MEIOS = Set.of(MeioPagamento.R, MeioPagamento.P, MeioPagamento.C, MeioPagamento.D);
    private static final int TITULO = 80;
    private static final int OBSERVACAO_PAGAMENTO = 255;

    private final OperacaoRepository operacaoRepository;
    private final NominalService nominalService;
    private final RequisicaoInfo requisicaoInfo;

    @Transactional
    public LancamentoResponse lancar(OperacaoTipo tipo, LancamentoRequest requisicao) {
        if (tipo != OperacaoTipo.R && tipo != OperacaoTipo.D)
            throw new RegistroIncompativelException("Lançamento é só receita ou despesa");
        String descricao = requisicao.getDescricao() == null ? "" : requisicao.getDescricao().trim();
        if (descricao.isEmpty())
            throw new RegistroIncompativelException("Informe a descrição (ex.: conta de luz, troco inicial)");
        double valor = requisicao.getValor() == null ? 0 : Math.round(requisicao.getValor() * 100) / 100.0;
        if (valor <= 0)
            throw new RegistroIncompativelException("Informe o valor maior que zero");
        if (requisicao.getMeio() == null || !MEIOS.contains(requisicao.getMeio()))
            throw new RegistroIncompativelException("Escolha o meio: Dinheiro, Pix, Crédito ou Débito");

        Integer empresa = requisicaoInfo.getEmpresa();
        Integer usuario = requisicaoInfo.getUsuario();
        boolean receita = tipo == OperacaoTipo.R;
        Nominal pessoa = nominalService.porMovimento(receita, requisicao.getNominal(), empresa);

        OperacaoEntity operacao = new OperacaoEntity();
        operacao.setData(Data.of());
        operacao.setStatus(OperacaoStatus.C);
        operacao.setTipo(tipo);
        operacao.setTitulo(Textos.ajusta(descricao, TITULO));
        operacao.setNominal(pessoa);
        operacao.setLocalizador(Identificacao.localizador());
        OperacaoValor total = new OperacaoValor();
        total.setOriginal(valor);
        total.setAtual(valor);
        operacao.setValor(total);
        operacao.setEmpresa(empresa);
        operacao.setUsuario(usuario);
        if (requisicao.getObservacao() != null && !requisicao.getObservacao().isBlank())
            operacao.setObservacao(Textos.ajusta(requisicao.getObservacao().trim(), 2000));

        // o pagamento já baixado hoje, no meio escolhido
        LocalDate hoje = LocalDate.now();
        PagamentoEntity pagamento = new PagamentoEntity();
        pagamento.setMeio(requisicao.getMeio());
        pagamento.setMovimento(tipo.getMovimento());
        pagamento.setValor(valor);
        pagamento.setNominal(Nominal.copia(pessoa));
        pagamento.setObservacao(Textos.ajusta(descricao, OBSERVACAO_PAGAMENTO));
        pagamento.setVencimento(hoje);
        pagamento.setPrazo(hoje);
        pagamento.setUsuario(usuario);
        pagamento.setEmpresa(empresa);
        pagamento.compensar(requisicao.getMeio(), valor, hoje, usuario);
        operacao.getPagamentos().add(pagamento);
        operacao.atualizarRestante();
        operacaoRepository.save(operacao);

        log.info("{} {} lançada: {} em {} ({})", tipo.getLegenda(), operacao.getId(), valor, requisicao.getMeio().getLegenda(), descricao);
        return new LancamentoResponse(operacao.getId(), operacao.getLocalizador(), valor);
    }
}
