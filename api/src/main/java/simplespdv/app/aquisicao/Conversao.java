package simplespdv.app.aquisicao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

// o vínculo da mercadoria com o produto vendido: o produto e o fator (1 CX = 27 UN: fator 27). Vazio = sem vínculo
@Embeddable
@Data
public class Conversao {
    @Column(name = "cnv_produto_id")
    private Integer produto;
    @Column(name = "cnv_fator")
    private Double fator;
}
