package simplespdv.app.acesso;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import lombok.ToString;

// a empresa (uma por instalação): os dados para buscar as notas na SEFAZ e, depois, emitir. O certificado A1 fica no
// disco (dados/certs/<CNPJ>/nf.pfx); aqui, só a senha dele, que nunca sai pela API nem pelo log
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
    // P produção | H homologação
    private String ambiente = "P";
    @JsonIgnore
    @ToString.Exclude
    @Column(name = "cert_senha")
    private String certSenha;
}
