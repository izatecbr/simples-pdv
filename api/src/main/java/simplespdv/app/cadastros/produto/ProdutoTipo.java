package simplespdv.app.cadastros.produto;

public enum ProdutoTipo {
    P("Produto"),
    S("Serviço");

    private final String legenda;

    ProdutoTipo(String legenda) {
        this.legenda = legenda;
    }

    public String getLegenda() {
        return legenda;
    }
}
