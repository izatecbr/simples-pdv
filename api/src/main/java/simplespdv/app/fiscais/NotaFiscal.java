package simplespdv.app.fiscais;

import lombok.Data;

/**
 * A NFC-e da venda, como o izapay-nfe devolveu: o id da nota lá (para o XML e a consulta), o número, a situação e,
 * autorizada, a chave e o protocolo. Na operação fica só o vínculo (OperacaoFiscal).
 *   status: PE pendente | AU autorizada | RJ rejeitada | DN denegada | CA cancelada
 */
@Data
public class NotaFiscal {
    private Integer id;
    private String modelo;
    private String ambiente;
    private String serie;
    private Long numero;
    private String status;
    private String statusLegenda;
    private String chave;
    private String protocolo;
    private String motivo;
    private Double total;
}
