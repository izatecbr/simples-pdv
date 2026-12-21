package simplespdv.app.aquisicao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

// o fornecedor: vem do emitente da nota (CNPJ e razão social)
@Data
@Entity
@Table(name = "tab_fornecedor", schema = "aquisicao")
public class FornecedorEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String cnpj;
    private String nome;
    @Column(name = "empresa_id")
    private Integer empresa;
}
