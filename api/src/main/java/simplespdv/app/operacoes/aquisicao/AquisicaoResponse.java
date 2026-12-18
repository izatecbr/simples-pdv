package simplespdv.app.operacoes.aquisicao;

import lombok.AllArgsConstructor;
import lombok.Data;

// compra ou entrada lançada
@Data
@AllArgsConstructor
public class AquisicaoResponse {
    private Integer id;
    private String localizador;
    private double total;
}
