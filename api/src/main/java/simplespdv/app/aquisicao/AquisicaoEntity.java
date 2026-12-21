package simplespdv.app.aquisicao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// a nota de compra, pela chave de acesso (única por empresa). situacao: I importada (o saldo ainda não mexe) |
// C concluída (conferida: o saldo das mercadorias subiu e o custo foi atualizado)
@Data
@Entity
@Table(name = "tab_aquisicao", schema = "aquisicao")
public class AquisicaoEntity {
    public static final String IMPORTADA = "I";
    public static final String CONCLUIDA = "C";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String chave;
    private Long numero;
    private String serie;
    @Column(name = "dt_emissao")
    private LocalDate emissao;
    @Column(name = "per_numero")
    private Integer periodo;
    private double total;
    private String situacao = IMPORTADA;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "fornecedor_id")
    private FornecedorEntity fornecedor;
    @Column(name = "empresa_id")
    private Integer empresa;
    @OneToMany(mappedBy = "aquisicao", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id")
    private List<AquisicaoItemEntity> itens = new ArrayList<>();
}
