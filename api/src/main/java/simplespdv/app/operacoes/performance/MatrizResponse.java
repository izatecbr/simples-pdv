package simplespdv.app.operacoes.performance;

// linha da matriz Produto x Período (os 12 meses do ano, JAN = índice 0): quantidade e valor em cada mês e o total
public record MatrizResponse(Integer produto, String nome, String unidade, double[] quantidades, double[] valores,
                             double quantidade, double valor) {
}
