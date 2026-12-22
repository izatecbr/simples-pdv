package simplespdv.app.comercializacao;

import lombok.Data;

// o cadastro do produto (a tela Produtos e o produto novo do vínculo da mercadoria)
@Data
public class ProdutoRequest {
    private String nome;
    private String sku;
    private String unidade;
    private Double preco;
    private ProdutoFiscal fiscal;
}
