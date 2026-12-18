package simplespdv.app.operacoes.performance;

/**
 * Produto no ranking do período (do que mais faturou para o que menos): quantidade, valor, a participação no total,
 * a participação acumulada e a curva ABC (A até 80% acumulado, B até 95%, C o resto)
 */
public record RankingResponse(int posicao, Integer produto, String nome, String unidade, double quantidade, double valor,
                              double participacao, double acumulado, String curva) {
}
