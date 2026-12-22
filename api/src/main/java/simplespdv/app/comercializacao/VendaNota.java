package simplespdv.app.comercializacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

import java.time.LocalDateTime;

// a NFC-e da venda, como o serviço de notas respondeu. status: vazio = não emitida | PE | AU | RJ | DN
@Embeddable
@Data
public class VendaNota {
    @Column(name = "nf_id")
    private Integer id;
    @Column(name = "nf_status")
    private String status;
    @Column(name = "nf_ambiente")
    private String ambiente;
    @Column(name = "nf_serie")
    private String serie;
    @Column(name = "nf_numero")
    private Long numero;
    @Column(name = "nf_chave")
    private String chave;
    @Column(name = "nf_protocolo")
    private String protocolo;
    @Column(name = "nf_dt_autorizacao")
    private LocalDateTime autorizacao;
    @Column(name = "nf_motivo")
    private String motivo;

    public boolean autorizada() {
        return "AU".equals(status);
    }
}
