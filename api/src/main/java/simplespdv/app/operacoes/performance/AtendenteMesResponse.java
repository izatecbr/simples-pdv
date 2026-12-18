package simplespdv.app.operacoes.performance;

/**
 * Um atendente no mês: as vendas que ele atendeu (quantidade e faturamento), o ticket médio, a projeção do faturamento
 * até o fim do mês (ritmo diário x dias do mês; mês fechado = o faturado) e a meta do cadastro (R$ no mês; 0 = sem).
 * A tela recalcula o % e a situação quando a meta é mudada nela (sem gravar)
 */
public record AtendenteMesResponse(Integer usuario, String nome, double meta, long vendas, double faturamento, double ticket,
                                   double projecao) {
}
