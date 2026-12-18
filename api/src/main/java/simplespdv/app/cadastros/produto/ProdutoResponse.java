package simplespdv.app.cadastros.produto;

import java.time.LocalDate;

// linha da listagem: unidade como o nome do enum (UN, KG...), o front tem as siglas
public interface ProdutoResponse {
    Integer getId();
    String getNome();
    String getSku();
    ProdutoTipo getTipo();
    String getUnidade();
    double getPreco();
    // promoção (%): o front mostra o "de/por" e cobra o preço final, como a venda
    double getDesconto();
    Integer getGrupo();
    Integer getSubgrupo();
    boolean isInativo();
    // vendido no PDV (o produto de venda tem o mínimo de estoque por dia; o só de compra, por mês)
    boolean isVenda();
    // ativo = controla estoque; atual = saldo (muda só por venda, compra e entrada)
    ProdutoEstoque getEstoque();
}
