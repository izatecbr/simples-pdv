package simplespdv.app.operacoes.performance;

/**
 * Meta de venda de um produto no mês (metaDia = a do cadastro, por dia; meta = metaDia x dias do mês): o vendido (quantidade e valor), a projeção até o fim do mês (ritmo diário x dias
 * do mês; mês fechado = o vendido) e a situação: BATIDA (vendido >= meta), NO_RITMO (projeção >= meta), ATENCAO
 * (projeção >= 70% da meta), ABAIXO (menos que isso) ou SEM_META (meta zero)
 */
public record MetaResponse(Integer produto, String nome, String unidade, double metaDia, double meta, double vendido, double valor,
                           double projecao, double percentual, String situacao) {
}
