package simplespdv.app.operacoes.pagamento;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Data;

import java.time.LocalDate;

@Embeddable
@Data
public class Compensacao {
    @Column(name = "cpsc_data")
    private LocalDate data;
    @Enumerated(EnumType.STRING)
    @Column(name = "cpsc_meio", length = 1)
    private MeioPagamento meio;
    @Column(name = "cpsc_valor")
    private double valor;
    @Column(name = "cpsc_operador")
    private Integer operador;
    @Column(name = "cpsc_realizada")
    private boolean realizada;
}
