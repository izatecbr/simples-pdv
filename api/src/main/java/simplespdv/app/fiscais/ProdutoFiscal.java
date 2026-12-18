package simplespdv.app.fiscais;

import lombok.Data;

/**
 * Fiscal do produto (tab_produto.fiscal, jsonb): o que vai na NFC-e, emitida pelo izapay-nfe. Nulo ou ativo false =
 * o produto não entra na nota (a venda sai com os demais).
 *   só produto (tipo P) entra na NFC-e: serviço e locação ficam fora do cupom
 *   origem: 0 a 8    csosn: 102, 103, 300, 400, 500 (sem destaque de ICMS)    cfop: 5102 (5405 com o CSOSN 500)
 *   pisCst/cofinsCst: vazio = 99    cclasstrib: 000001, 200003 ou 200034 (as aceitas pelo izapay-nfe)
 */
@Data
public class ProdutoFiscal {
    private int versao = 1;
    private boolean ativo;
    private String ncm;
    private String cest;
    private String indEscala;
    private String cfop;
    private String origem;
    private String csosn;
    private String pisCst;
    private String cofinsCst;
    private String ean;
    private String cclasstrib;
}
