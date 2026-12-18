package simplespdv.app.operacoes.performance;

import java.util.List;

/**
 * Uma família de estoque: o produto de venda e os de compra ligados a ele pela conversão (ex.: a lata e o fardo), com o
 * total em unidades de venda (saldo + fardos x fator) e quantos dias ele dura no mínimo diário (nulo = sem mínimo).
 * Produto sem conversão vem sozinho na família.
 */
public record EstoqueResponse(String nome, String unidade, double total, Double dura, String situacao, List<Item> itens) {

    /**
     * Um produto da família. venda = vendido no PDV (mínimo por dia); senão, só de compra (mínimo no mês).
     * fator = quantas unidades de venda tem 1 dele (nulo no de venda). falta = quanto falta para o mínimo.
     * situacao: FALTAR (venda abaixo do mínimo do dia), COMPRAR (compra abaixo do mínimo do mês), ESTRAGAR (acima do
     * máximo), OK ou SEM_LIMITE. acao: o que fazer (ex.: "Abrir 1 FRD", "Comprar 2 FRD"), nulo = nada
     */
    public record Item(Integer produto, String nome, String unidade, boolean venda, double saldo, double minimo, double maximo,
                       Double fator, double falta, String situacao, String acao) {
    }
}
