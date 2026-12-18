package simplespdv.app.operacoes.performance;

// vendas de um mês: quantas vendas, itens, faturamento, ticket médio, a variação do faturamento contra o mês anterior
// (nulo quando o anterior não vendeu) e se foi o melhor mês do ano
public record MesResponse(int periodo, String legenda, long vendas, double itens, double faturamento, double ticket,
                          Double variacao, boolean melhor) {
}
