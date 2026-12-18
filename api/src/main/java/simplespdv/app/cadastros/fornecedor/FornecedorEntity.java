package simplespdv.app.cadastros.fornecedor;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;
import simplespdv.infra.util.Textos;

// Fornecedor da empresa (como o cliente): cada empresa tem os seus.
// Nasce manualmente ou pela aquisição por nota (emitente da NF-e); é referenciado na relação do produto de compra.
@Data
@Entity
// CPF/CNPJ opcional: único na empresa só quando informado (índice parcial na migration)
@Table(name = "tab_fornecedor", schema = "simples")
public class FornecedorEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Column(name = "empresa_id")
    private Integer empresa;
    private String nome;
    @Column(name = "cpf_cnpj")
    private String cpfCnpj;
    private String email;
    @Embedded
    private Celular celular = new Celular();
    @Embedded
    private Domicilio domicilio = new Domicilio();
    private String localiza;

    @PrePersist
    @PreUpdate
    private void definirLocaliza() {
        this.localiza = Textos.localiza(150, cpfCnpj, nome, celular == null ? null : celular.getNumero());
    }
}
