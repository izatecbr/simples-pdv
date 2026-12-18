package simplespdv.app.comum;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Embeddable
@Data
public class Domicilio {
    @Column(name = "dm_cep")
    private String cep;
    @Column(name = "dm_ibge")
    private Integer ibge;
    @Column(name = "dm_endereco")
    private String endereco;
    @Column(name = "dm_numero")
    private String numero;
    @Column(name = "dm_referencia")
    private String referencia;
    @Column(name = "dm_regiao")
    private String regiao;
}
