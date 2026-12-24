package simplespdv.app.comercializacao;

import java.util.List;

// só vende o habilitado e sem pendência. pendencias = o que falta ("preço de venda", "NCM"...)
public record ProdutoResponse(Integer id, String nome, String sku, String unidade, double preco, double saldo, double meta,
                              ProdutoFiscalRegistro fiscal, boolean fiscalHabilitado, boolean habilitado, List<String> pendencias) {
    public boolean vendavel() {
        return habilitado && pendencias.isEmpty();
    }
}
