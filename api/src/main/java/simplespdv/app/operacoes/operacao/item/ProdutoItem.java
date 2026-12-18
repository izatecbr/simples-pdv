package simplespdv.app.operacoes.operacao.item;

import simplespdv.app.comum.UnidadeMedida;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Data;

// o produto como estava no momento do item (nome, unidade e SKU não mudam se o cadastro mudar)
@Embeddable
@Data
public class ProdutoItem {
    @Column(name = "prod_id")
    private Integer id;
    @Column(name = "prod_nome")
    private String nome;
    @Column(name = "prod_und")
    @Enumerated(EnumType.STRING)
    private UnidadeMedida unidade;
    @Column(name = "prod_sku")
    private String sku;
}
