package simplespdv.app.cadastros.produto.conversao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

/**
 * Conversão entre produtos do mesmo item vendido de formas diferentes (ex.: fardo 10 kg -> kg -> pacote 100 g):
 * 1 unidade da origem = fator unidades do destino. É a ponte da transferência interna de estoque (cadastro).
 */
@Data
@Entity
@Table(name = "tab_produto_conversao", schema = "simples")
public class ProdutoConversaoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "id", column = @Column(name = "prod_orig_id")),
            @AttributeOverride(name = "nome", column = @Column(name = "prod_orig_nome")),
            @AttributeOverride(name = "unidade", column = @Column(name = "prod_orig_und"))
    })
    private ProdutoRef origem;
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "id", column = @Column(name = "prod_dest_id")),
            @AttributeOverride(name = "nome", column = @Column(name = "prod_dest_nome")),
            @AttributeOverride(name = "unidade", column = @Column(name = "prod_dest_und"))
    })
    private ProdutoRef destino;
    private double fator;
    private boolean inativo;
    @Column(name = "empresa_id")
    private Integer empresa;
}
