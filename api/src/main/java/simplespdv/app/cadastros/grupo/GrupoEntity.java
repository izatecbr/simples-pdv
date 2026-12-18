package simplespdv.app.cadastros.grupo;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import simplespdv.infra.util.Textos;
@Data

@Entity
@Table(name = "tab_grupo", schema = "simples")
public class GrupoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Column(name = "empresa_id")
    private Integer empresa;
    private String nome;
    private boolean inativo;
    private String localiza;
    private boolean subgrupo;
    @Column(name = "pai_id")
    private Integer pai;
    @PrePersist
    @PreUpdate
    private void definirLocaliza() {
        this.localiza = Textos.localiza(50, nome);
    }
}
