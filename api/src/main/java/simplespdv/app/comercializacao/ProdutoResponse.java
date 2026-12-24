package simplespdv.app.comercializacao;

import java.util.List;

// pendencias = o que falta para vender ("preço de venda", "NCM"...); vazia = pronto
public record ProdutoResponse(Integer id, String nome, String sku, String unidade, double preco, double saldo, double meta,
                              ProdutoFiscalRegistro fiscal, List<String> pendencias) {
}
