package simplespdv.app.operacoes.aquisicao;

import simplespdv.app.comum.Nominal;
import lombok.Data;

import java.util.List;

// Entrada no estoque sem financeiro (ajuste, bonificação, sobra): produtos e quantidades; fornecedor opcional
@Data
public class EntradaRequest {
    private Nominal nominal;
    private String documento;
    private String observacao;
    private List<Item> itens;

    @Data
    public static class Item {
        private Integer produto;
        private Double quantidade;
    }
}
