package simplespdv.app.cadastros.produto.conversao;

import lombok.Data;

// conversão: origem e destino (produtos P da empresa) e o fator (1 origem = fator destino). Na alteração, só o fator
@Data
public class ConversaoRequest {
    private Integer origem;
    private Integer destino;
    private Double fator;
}
