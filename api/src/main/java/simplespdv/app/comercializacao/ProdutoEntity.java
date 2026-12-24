package simplespdv.app.comercializacao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// o produto vendido (o item como a loja vende). fiscal (json): o de SAÍDA, para a NFC-e; o NCM e o CEST vêm da
// mercadoria quando o produto nasce dela
@Data
@Entity
@Table(name = "tab_produto", schema = "comercializacao")
public class ProdutoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String nome;
    private String sku;
    private String unidade = "UN";
    private double preco;
    private double saldo;
    // quanto se quer vender por dia (0 = sem meta)
    private double meta;
    //@JdbcTypeCode(SqlTypes.JSON)
    private ProdutoFiscal fiscal;
    @Column(name = "empresa_id")
    private Integer empresa;
    private boolean habilitado;
    private boolean integrado;
    private boolean replicado;
}
