package simplespdv.app.cadastros.produto.conversao;

import simplespdv.app.comum.Data;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Setter;

/**
 * Histórico da transferência interna de estoque pela conversão: a origem sai (qtd_orig), o destino entra
 * (qtd_dest = qtd_orig x fator). Sem financeiro; nome e unidade de quando foi feita (somente leitura).
 */
@lombok.Data
@Entity
@Table(name = "tab_produto_transfer", schema = "simples")
public class ProdutoTransferenciaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Column(name = "conversao_id")
    private Integer conversao;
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
    @Column(name = "qtd_orig")
    private double quantidadeOrigem;
    @Column(name = "qtd_dest")
    private double quantidadeDestino;
    private double fator;
    private String observacao;
    // o lote da origem que saiu (opcional) e o rótulo "id-código" de quando foi feita (somente leitura)
    @Column(name = "lote_id")
    private Integer lote;
    @Column(name = "lote_rotulo")
    private String loteRotulo;
    @Embedded
    private Data data;
    @Column(name = "usuario_id")
    private Integer usuario;
    @Column(name = "empresa_id")
    private Integer empresa;
}
