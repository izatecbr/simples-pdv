package simplespdv.app.operacoes.aquisicao;

import simplespdv.app.comum.Nominal;
import simplespdv.app.operacoes.pagamento.MeioPagamento;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

// Compra do fornecedor (sem nota por enquanto; depois, importação do XML): itens com o custo pago, entrada no estoque
// e o pagamento ao fornecedor, pago agora (P, R, D, C) ou a prazo (Z, vai para Pagamentos › Previstos)
@Data
public class CompraRequest {
    private Nominal nominal;
    private String documento;
    private String observacao;
    private List<Item> itens;
    private Pagamento pagamento;

    @Data
    public static class Item {
        private Integer produto;
        private Double quantidade;
        // custo unitário pago ao fornecedor
        private Double custo;
    }

    @Data
    public static class Pagamento {
        private MeioPagamento meio;
        // a prazo (Z): vencimento do pagamento ao fornecedor
        private LocalDate vencimento;
    }
}
