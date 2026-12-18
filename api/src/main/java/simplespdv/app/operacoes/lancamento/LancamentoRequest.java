package simplespdv.app.operacoes.lancamento;

import lombok.Data;
import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.pagamento.MeioPagamento;

// lançamento no caixa (Receber ou Pagar): a descrição, o valor, o meio (Dinheiro, Pix, Crédito ou Débito) e, opcionais,
// a pessoa (cliente na receita, fornecedor na despesa) e uma observação
@Data
public class LancamentoRequest {
    private String descricao;
    private Double valor;
    private MeioPagamento meio;
    private Nominal nominal;
    private String observacao;
}
