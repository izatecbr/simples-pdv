package simplespdv.app.comercializacao;

import lombok.Data;

// o cadastro do produto (a tela Produtos e o produto novo do vínculo da mercadoria)
@Data
public class ProdutoRequest {
    private String nome;
    private String sku;
    private String unidade;
    private Double preco;
    // por dia; nula = não muda
    private Double meta;
    private ProdutoFiscalRegistro fiscal;
    // nulos = não mudam (no produto novo, não)
    private Boolean fiscalHabilitado;
    private Boolean habilitado;
}
