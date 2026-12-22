package simplespdv.app.aquisicao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A mercadoria: o item como o fornecedor vende, identificado pelo código dele (codigo = cProd). ean = cEAN (a embalagem
 * de compra); eanUnidade = cEANTrib (a unidade tributável, quase sempre a vendida: é por ela que o produto é sugerido).
 * custo = o preço de compra (o da primeira nota ao importar; depois, o da última nota concluída); saldo = o estoque dela (sobe na conclusão da nota).
 * fiscal (json): o de entrada, como veio na última nota (NCM, CEST, CFOP, origem, CST/CSOSN, unidade e fator tributáveis)
 */
@Data
@Entity
@Table(name = "tab_mercadoria", schema = "aquisicao")
public class MercadoriaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "fornecedor_id")
    private FornecedorEntity fornecedor;
    private String codigo;
    private String ean;
    @Column(name = "ean_unidade")
    private String eanUnidade;
    private String nome;
    private String unidade;
    private double custo;
    private double saldo;
    @JdbcTypeCode(SqlTypes.JSON)
    private String fiscal;
    @Embedded
    private Conversao conversao;
    @Column(name = "empresa_id")
    private Integer empresa;

    public boolean vinculada() {
        return conversao != null && conversao.getProduto() != null;
    }
}
