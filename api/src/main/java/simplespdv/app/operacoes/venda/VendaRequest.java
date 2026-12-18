package simplespdv.app.operacoes.venda;

import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.pagamento.MeioPagamento;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

// Venda do PDV: itens (produto + quantidade; o preço vem do cadastro) e o que foi pago em cada meio (Pix, Dinheiro,
// Débito, Crédito). No dinheiro vai o valor entregue: o que passar do total vira troco.
// Pago a menos: o restante fica a receber do cliente (a prazo, no vencimento de "restante")
@Data
public class VendaRequest {
    // cliente escolhido; null = Cliente Balcão (obrigatório quando há restante)
    private Nominal nominal;
    private List<Item> itens;
    private List<Pagamento> pagamentos;
    private Restante restante;
    // ajuste no total (R$, opcionais): os itens ficam com o preço do cadastro
    private Double acrescimo;
    private Double desconto;
    private String observacao;
    // quem atendeu (usuário da loja); null = o usuário logado
    private Integer atendente;

    @Data
    public static class Item {
        private Integer produto;
        private Double quantidade;
    }

    @Data
    public static class Pagamento {
        private MeioPagamento meio;
        private Double valor;
    }

    // o que faltou pagar: a prazo no vencimento
    @Data
    public static class Restante {
        private LocalDate vencimento;
    }
}
