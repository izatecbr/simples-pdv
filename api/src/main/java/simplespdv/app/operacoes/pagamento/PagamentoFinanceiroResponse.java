package simplespdv.app.operacoes.pagamento;

import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import simplespdv.app.operacoes.operacao.OperacaoStatus;
import simplespdv.app.operacoes.operacao.OperacaoTipo;
import lombok.Data;

import java.time.LocalDate;

// Linha do Financeiro: o pagamento com a operação de origem e o status dela (pagamentos cancelados não entram).
// prazo = vencimento original; compensacao = dia em que foi pago.
// tipo, status e movimento só com o id ("R", "C"...): os enums viram objeto no JSON e a tela compara pelo id
@Data
public class PagamentoFinanceiroResponse {
    private Integer id;
    private Integer operacao;
    private String tipo;
    // L cancelada não aceita baixa
    private String status;
    private String movimento;
    private MeioPagamento meio;
    private String nome;
    private String titulo;
    private String documento;
    private LocalDate vencimento;
    private LocalDate prazo;
    private LocalDate compensacao;
    private double valor;
    // o código curto da operação de origem (o que o cliente vê no comprovante)
    private String localizador;

    public PagamentoFinanceiroResponse(Integer id, Integer operacao, OperacaoTipo tipo, OperacaoStatus status, OperacaoMovimento movimento,
                                       MeioPagamento meio, String nome, String titulo, String documento, LocalDate vencimento,
                                       LocalDate prazo, LocalDate compensacao, Double valor, String localizador) {
        this.id = id;
        this.operacao = operacao;
        this.tipo = tipo == null ? null : tipo.name();
        this.status = status == null ? null : status.name();
        this.movimento = movimento == null ? null : movimento.name();
        this.meio = meio;
        this.nome = nome;
        this.titulo = titulo;
        this.documento = documento;
        this.vencimento = vencimento;
        this.prazo = prazo;
        this.compensacao = compensacao;
        this.valor = valor == null ? 0 : valor;
        this.localizador = localizador;
    }
}
