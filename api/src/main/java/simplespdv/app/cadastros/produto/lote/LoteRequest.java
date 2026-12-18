package simplespdv.app.cadastros.produto.lote;

import lombok.Data;

import java.time.LocalDate;

// novo lote: produto, validade e quantidade (obrigatórios); código, fabricação, entrada de origem e observação opcionais
@Data
public class LoteRequest {
    private Integer produto;
    private String codigo;
    private LocalDate fabricacao;
    private LocalDate validade;
    private Double quantidade;
    private Integer operacao;
    private String observacao;
}
