package simplespdv.app.cadastros.produto.conversao;

// a transferência gravada e os saldos depois dela (a origem pode ficar negativa)
public record TransferenciaFeita(ProdutoTransferenciaEntity transferencia, double saldoOrigem, double saldoDestino) {
}
