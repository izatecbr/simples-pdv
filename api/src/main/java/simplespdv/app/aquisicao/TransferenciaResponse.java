package simplespdv.app.aquisicao;

import java.time.LocalDate;
import java.time.LocalDateTime;

// uma linha do histórico: quanto saiu (na unidade da mercadoria), quanto entrou no produto e de qual compra. preco = o da
// nota, por unidade da mercadoria
public record TransferenciaResponse(Integer id, LocalDateTime registro, Integer produto, String produtoNome, String produtoUnidade,
                                    String fornecedor, String mercadoria, String unidade, Integer aquisicao, Long nota,
                                    double quantidade, double fator, double entrada, double preco,
                                    String loteNumero, LocalDate loteValidade) {
}
