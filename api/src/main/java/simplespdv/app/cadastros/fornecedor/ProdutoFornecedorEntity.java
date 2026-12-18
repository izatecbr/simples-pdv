package simplespdv.app.cadastros.fornecedor;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

// Produto da loja x código do produto no fornecedor (cProd da NF-e de compra): a importação da nota acha o produto
// por fornecedor + código; item novo cria o vínculo. unidade = a da nota (uCom), só informativa
@Data
@Entity
@Table(name = "tab_produto_fornecedor", schema = "simples")
public class ProdutoFornecedorEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    @Column(name = "fornecedor_id")
    private Integer fornecedor;
    @Column(name = "produto_id")
    private Integer produto;
    private String codigo;
    private String unidade;
    @Column(name = "empresa_id")
    private Integer empresa;
}
