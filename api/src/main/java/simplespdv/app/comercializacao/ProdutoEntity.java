package simplespdv.app.comercializacao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

// o produto vendido (o item como a loja vende). O que nasce da nota de compra vem com o fiscal habilitado e o produto não:
// uma pessoa revisa uma vez, e as próximas compras não mexem nele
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
    @Embedded
    private ProdutoFiscal fiscal = new ProdutoFiscal();
    @Column(name = "empresa_id")
    private Integer empresa;
    // pode ser comercializado: decisão de uma pessoa
    private boolean habilitado;
    // já está no ERP / na base comercial de produtos. Mudou o cadastro, volta a não: precisa ir de novo
    private boolean integrado;
    private boolean replicado;
}
