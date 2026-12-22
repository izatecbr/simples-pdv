package simplespdv.app.aquisicao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import lombok.ToString;

// um item da nota: a mercadoria, a quantidade e o valor como vieram (na unidade da nota)
@Data
@Entity
@Table(name = "tab_aquisicao_item", schema = "aquisicao")
public class AquisicaoItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aquisicao_id")
    @ToString.Exclude
    private AquisicaoEntity aquisicao;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "mercadoria_id")
    private MercadoriaEntity mercadoria;
    private double quantidade;
    // o que desta compra ainda está no depósito (sobe na conclusão; a reposição do produto baixa)
    private double saldo;
    private double preco;
    private double total;
    @Column(name = "per_numero")
    private Integer periodo;
}
