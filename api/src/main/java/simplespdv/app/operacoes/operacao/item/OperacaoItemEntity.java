package simplespdv.app.operacoes.operacao.item;

import simplespdv.app.comum.Data;
import simplespdv.app.comum.Periodo;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Setter;

// Item da operação: o produto copiado no momento, a quantidade e os valores. A tabela também tem a coluna "fiscal",
// que esta versão não usa
@lombok.Data
@Entity
@Table(name = "tab_operacao_item", schema = "simples")
public class OperacaoItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Embedded
    private Data data;
    @Embedded
    private ProdutoItem produto;
    @Column(name = "quant")
    private double quantidade;
    @Embedded
    private OperacaoItemValor valor;
    @Column(name = "empresa_id")
    private Integer empresa;
    private boolean removido;
    // o período (AAMM e MMM.AA) do item, como na operação: agrupa os totais por mês (Performance)
    @Embedded
    @Setter(AccessLevel.NONE)
    private Periodo periodo = Periodo.of();
}
