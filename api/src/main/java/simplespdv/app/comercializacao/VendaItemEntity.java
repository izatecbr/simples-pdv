package simplespdv.app.comercializacao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Setter;
import lombok.ToString;
import simplespdv.app.comum.Periodo;

import java.time.LocalDate;

// o item vendido: nome e preço do momento da venda. dia e período são os da venda, para o desempenho dos produtos
@Data
@Entity
@Table(name = "tab_venda_item", schema = "comercializacao")
public class VendaItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venda_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private VendaEntity venda;
    @Column(name = "produto_id")
    private Integer produto;
    private String nome;
    private double quantidade;
    private double preco;
    private double total;
    @Column(name = "dt_dia")
    private LocalDate dia;
    @Embedded
    private Periodo periodo;
}
