package simplespdv.app.operacoes.lancamento;

// o lançamento feito: a operação, o localizador e o valor
public record LancamentoResponse(Integer id, String localizador, double valor) {
}
