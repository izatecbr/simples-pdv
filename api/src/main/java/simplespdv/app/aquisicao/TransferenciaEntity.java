package simplespdv.app.aquisicao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

import java.time.LocalDateTime;

// uma saída do depósito para a loja: de qual compra (aquisicao + item), quanto saiu na unidade da mercadoria, o fator do
// momento, quanto entrou no produto e o lote da compra
@Data
@Entity
@Table(name = "tab_transferencia", schema = "aquisicao")
public class TransferenciaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    @Column(name = "dt_registro")
    private LocalDateTime registro;
    @Column(name = "aquisicao_id")
    private Integer aquisicao;
    @Column(name = "aquisicao_item_id")
    private Integer item;
    @Column(name = "mercadoria_id")
    private Integer mercadoria;
    @Column(name = "produto_id")
    private Integer produto;
    private double quantidade;
    private double fator;
    private double entrada;
    @Embedded
    private Lote lote;
    @Column(name = "empresa_id")
    private Integer empresa;
}
