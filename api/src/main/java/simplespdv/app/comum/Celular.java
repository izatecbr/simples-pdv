package simplespdv.app.comum;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Embeddable
@Data
public class Celular {
    @Column(name = "cel_numero")
    private String numero;
    @Column(name = "cel_whatsapp")
    private boolean whatsapp;

}
