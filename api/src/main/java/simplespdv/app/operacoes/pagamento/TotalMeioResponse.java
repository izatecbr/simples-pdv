package simplespdv.app.operacoes.pagamento;

import lombok.Data;

// total de um meio no filtro inteiro, dentro do movimento
@Data
public class TotalMeioResponse {
    private MeioPagamento meio;
    private double valor;

    public TotalMeioResponse(MeioPagamento meio, Double valor) {
        this.meio = meio;
        this.valor = valor == null ? 0 : valor;
    }
}
