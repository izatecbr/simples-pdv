package simplespdv.app.cadastros.produto;

import simplespdv.app.comum.UnidadeMedida;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class ProdutoRequest {
    private String nome;
    private String sku;
    private ProdutoTipo tipo;
    // só as unidades de venda (UN, KG, L, D, H); vazio = UN
    private UnidadeMedida unidade;
    // preço de venda
    private Double preco;
    // desconto da promoção (%), de 0 a 100; nulo = não mexe
    private Double desconto;
    // grupo da empresa (opcional) e o subgrupo dele (opcional, só com grupo)
    private Integer grupo;
    private Integer subgrupo;
    private boolean inativo;
    // vendido no PDV (nulo = pela unidade: UN, KG... sim; FRD, CX, PCT... não). O fardo também pode ser vendido
    private Boolean venda;
    // controle de estoque: ativo, mínimo e máximo (o saldo atual só muda por venda, compra e entrada)
    private ProdutoEstoque estoque;
    // dados fiscais (aba Fiscal); nulo = não mexe. ativo false = o produto não entra na nota
    private simplespdv.app.fiscais.ProdutoFiscal fiscal;
}
