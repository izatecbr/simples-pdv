package simplespdv.app.operacoes.operacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Data
@Embeddable
public class OperacaoValor {
    @Column(name = "vl_original")
    private double original;
    @Column(name = "vl_acrescimo")
    private double acrescimo;
    @Column(name = "vl_desconto")
    private double desconto;
    @Column(name = "vl_atual")
    private double atual;
    @Column(name = "vl_restante")
    private double restante;
}
