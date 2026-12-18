package simplespdv.app.operacoes.performance;

// linha da matriz Atendente x mês do ano (JAN = índice 0): vendas e faturamento em cada mês e os totais
public record AtendenteAnoResponse(Integer usuario, String nome, long[] vendas, double[] valores, long total, double valor) {
}
