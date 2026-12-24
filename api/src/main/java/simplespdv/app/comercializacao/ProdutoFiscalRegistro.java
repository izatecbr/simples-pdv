package simplespdv.app.comercializacao;

import lombok.Data;

/**
 * O fiscal de SAÍDA do produto (tab_produto.pfs_conteudo, json). Só o cadastro: a emissão da nota não é deste projeto.
 *   da mercadoria: ncm, cest, origem (0 a 8) e ean
 *   de quem vende (o Simples da loja), a validar com o contador: csosn, cfop, pisCst, cofinsCst e cclasstrib
 */
@Data
public class ProdutoFiscalRegistro {
    private String ncm;
    private String cest;
    private String origem;
    private String ean;
    private String csosn;
    private String cfop;
    private String pisCst;
    private String cofinsCst;
    private String cclasstrib;
}
