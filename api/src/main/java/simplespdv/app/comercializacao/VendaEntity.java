package simplespdv.app.comercializacao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// a venda paga. codigo = o identificador criado pelo PDV: a mesma venda nunca grava duas vezes, e é a operação da nota
@Data
@Entity
@Table(name = "tab_venda", schema = "comercializacao")
public class VendaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String codigo;
    @Column(name = "dt_registro")
    private LocalDateTime registro;
    @Column(name = "per_numero")
    private Integer periodo;
    private String meio;
    private double total;
    @Embedded
    private VendaNota nota;
    @Column(name = "empresa_id")
    private Integer empresa;
    @OneToMany(mappedBy = "venda", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id")
    @BatchSize(size = 100)
    private List<VendaItemEntity> itens = new ArrayList<>();
}
