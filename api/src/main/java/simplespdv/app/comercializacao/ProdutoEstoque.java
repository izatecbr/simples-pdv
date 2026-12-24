package simplespdv.app.comercializacao;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

// o estoque do produto na loja, na unidade dele. Zero no mínimo, no máximo ou na meta = sem
@Embeddable
@Data
public class ProdutoEstoque {
    // para não faltar na loja
    @Column(name = "est_minimo")
    private double minimo;
    // para não estragar (a loja mais o depósito)
    @Column(name = "est_maximo")
    private double maximo;
    // só muda por update direto (a venda baixa, a reposição sobe): gravar o cadastro nunca passa por cima
    @Column(name = "est_atual", updatable = false)
    private double atual;
    // quanto se quer vender por dia
    @Column(name = "est_meta")
    private double meta;
}
