package simplespdv.app.cadastros.produto;

import simplespdv.app.comum.UnidadeMedida;
import simplespdv.infra.util.Textos;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

// Produto ou serviço da loja: preço é o de venda. fiscal = o que vai na NFC-e (ProdutoFiscal em JSON: NCM, CFOP,
// CSOSN, origem, EAN, cClassTrib...), emitida pelo izapay-nfe
@Data
@Entity
@Table(name = "tab_produto", schema = "simples")
public class ProdutoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Enumerated(EnumType.STRING)
    private ProdutoTipo tipo;
    private String nome;
    @Enumerated(EnumType.STRING)
    private UnidadeMedida unidade;
    // produto de venda (o de compra, pela nota, vem depois)
    private boolean venda = true;
    private boolean inativo;
    private double preco;
    // desconto da promoção (%), 0 = sem promoção
    private double desconto;
    private String localiza;
    private String sku;
    @Column(name = "grupo_id")
    private Integer grupo;
    // subgrupo do grupo (vitrine do app: grupo > subgrupo)
    @Column(name = "subgrupo_id")
    private Integer subgrupo;
    @Column(name = "empresa_id")
    private Integer empresa;
    @Embedded
    private ProdutoEstoque estoque = new ProdutoEstoque();
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "fiscal")
    private String fiscal;
    @PrePersist
    @PreUpdate
    private void definirLocaliza() {
        this.localiza = Textos.localiza(150, sku, nome);
    }
}
