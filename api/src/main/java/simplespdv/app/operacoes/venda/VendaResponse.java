package simplespdv.app.operacoes.venda;

import lombok.Data;

// venda concluída: total, troco (dinheiro) e o restante a prazo (pagamento = id dele)
@Data
public class VendaResponse {
    private Integer id;
    private String localizador;
    private double total;
    private double troco;
    private double restante;
    private Integer pagamento;
}
