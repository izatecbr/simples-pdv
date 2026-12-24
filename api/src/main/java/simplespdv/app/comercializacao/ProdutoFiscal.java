package simplespdv.app.comercializacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// o fiscal de SAÍDA do produto. habilitado = pode ir na NFC-e; conteudo (json) = o ProdutoFiscalRegistro
@Embeddable
@Data
public class ProdutoFiscal {
    @Column(name = "pfs_habilitado")
    private boolean habilitado;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pfs_conteudo")
    private String conteudo;
}
