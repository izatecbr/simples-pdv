package simplespdv.app.cadastros.produto.conversao;

import lombok.Data;

// transferir pela conversão: a quantidade na unidade da origem, o lote da origem de onde saiu (opcional: o saldo dele
// baixa na hora) e uma observação opcional
@Data
public class TransferenciaRequest {
    private Double quantidade;
    private String observacao;
    private Integer lote;
}
