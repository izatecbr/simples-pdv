package simplespdv.app.operacoes.operacao.item;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Embeddable
@Data
public class OperacaoItemValor {
    @Column(name = "vl_preco")
    private double preco;
    @Column(name = "vl_subtotal")
    private double subtotal;
    @Column(name = "vl_acrescimo")
    private double acrescimo;
    @Column(name = "vl_desconto")
    private double desconto;
    @Column(name = "vl_total")
    private double total;
}
