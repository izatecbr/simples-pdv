package simplespdv.app.operacoes.operacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Embeddable
@Data
public class OperacaoCancelamento {
    @Column(name = "cacl_atendente_id")
    private Integer atendente;
    @Column(name = "cacl_justificativa")
    private String justificativa;
}
