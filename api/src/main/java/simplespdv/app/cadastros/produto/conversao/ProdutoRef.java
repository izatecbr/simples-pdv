package simplespdv.app.cadastros.produto.conversao;

import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.comum.UnidadeMedida;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Data;

/**
 * Produto copiado para a conversão e a transferência (id, nome e unidade), sem join: o nome e a unidade são
 * somente leitura, tirados do cadastro ao salvar. As colunas vêm de @AttributeOverride (prod_orig_* / prod_dest_*).
 */
@Data
@Embeddable
public class ProdutoRef {
    private Integer id;
    private String nome;
    @Enumerated(EnumType.STRING)
    private UnidadeMedida unidade;

    public static ProdutoRef de(ProdutoEntity produto) {
        ProdutoRef ref = new ProdutoRef();
        ref.id = produto.getId();
        ref.nome = produto.getNome();
        ref.unidade = produto.getUnidade();
        return ref;
    }
}
