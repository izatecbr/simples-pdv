package simplespdv.app.acesso;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

// a empresa (uma por instalação): o CNPJ é o destinatário das notas de compra. O certificado é do serviço de notas
@Data
@Entity
@Table(name = "tab_empresa", schema = "acesso")
public class EmpresaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String cnpj;
    private String razao;
    private String fantasia;
    private String ie;
    private String uf;
}
