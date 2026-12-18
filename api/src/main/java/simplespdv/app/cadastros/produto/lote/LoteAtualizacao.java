package simplespdv.app.cadastros.produto.lote;

import java.time.LocalDateTime;

/**
 * Resultado do "Atualizar saldos": quantos produtos tinham lote com saldo, quanto foi baixado dos lotes (o estoque
 * caiu: transferência, venda, perda) e quantos lotes zeraram. execucao = quando rodou (nulo = nunca)
 */
public record LoteAtualizacao(int produtos, double baixado, int zerados, LocalDateTime execucao) {
}
