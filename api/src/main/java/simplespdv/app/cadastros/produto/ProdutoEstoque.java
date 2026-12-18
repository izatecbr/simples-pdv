package simplespdv.app.cadastros.produto;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;

@Embeddable
@Data
public class ProdutoEstoque {
    @Column(name = "est_minimo")
    private double minimo;
    @Column(name = "est_maximo")
    private double maximo;
    @Column(name = "est_atual", updatable = false)
    private double atual;
    @Column(name = "est_ativo")
    private boolean ativo;
    // mínimo: para não faltar | máximo: para não estragar | meta: quanto se quer vender (Performance). Mínimo e meta
    // seguem o tipo: produto de venda por dia (prateleira), só de compra no mês (depósito)
    @Column(name = "est_meta")
    private double meta;
}
