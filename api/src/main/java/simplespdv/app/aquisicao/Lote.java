package simplespdv.app.aquisicao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

// o lote do item comprado; vai junto na transferência. Os dois são opcionais (nem toda mercadoria tem)
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Lote {
    @Column(name = "lote_numero")
    private String numero;
    @Column(name = "lote_validade")
    private LocalDate validade;
}
