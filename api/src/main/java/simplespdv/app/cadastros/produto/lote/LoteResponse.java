package simplespdv.app.cadastros.produto.lote;

import simplespdv.app.cadastros.produto.ProdutoEntity;

import java.time.LocalDate;

// linha da tela: o lote com o nome, a unidade (o nome do enum: UN, KG...; o front tem as siglas) e o estoque do produto
public record LoteResponse(Integer id, Integer produto, String produtoNome, String unidade, double estoque,
                           String codigo, LocalDate fabricacao, LocalDate validade, double entrada, double saldo,
                           Integer operacao, String observacao, LocalDate dia) {

    public static LoteResponse de(ProdutoLoteEntity lote, ProdutoEntity produto) {
        return new LoteResponse(lote.getId(), lote.getProduto(), produto == null ? "" : produto.getNome(),
                produto == null || produto.getUnidade() == null ? null : produto.getUnidade().name(), produto == null ? 0 : produto.getEstoque().getAtual(),
                lote.getCodigo(), lote.getFabricacao(), lote.getValidade(), lote.getEntrada(), lote.getSaldo(),
                lote.getOperacao(), lote.getObservacao(), lote.getDia());
    }
}
