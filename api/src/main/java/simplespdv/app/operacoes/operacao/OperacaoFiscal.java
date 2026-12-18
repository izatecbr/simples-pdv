package simplespdv.app.operacoes.operacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

/**
 * A nota fiscal da venda (emitida pelo izapay-nfe): só o vínculo, para a legenda e as buscas. O resto (chave,
 * protocolo, itens, QR Code) está no XML autorizado, que o izapay-nfe guarda e devolve pelo id.
 *   tipo vazio = venda sem nota | autorizada false = tentativa pendente/rejeitada (o F8 tenta de novo)
 */
@Embeddable
@Data
public class OperacaoFiscal {
    // NFCE (amanhã NFE, NFSE)
    @Column(name = "fiscal_tipo")
    private String tipo;
    // o id da nota no izapay-nfe (o XML e a consulta)
    @Column(name = "fiscal_id")
    private Integer id;
    @Column(name = "fiscal_numero")
    private Long numero;
    @Column(name = "fiscal_autorizada")
    private Boolean autorizada;
}
