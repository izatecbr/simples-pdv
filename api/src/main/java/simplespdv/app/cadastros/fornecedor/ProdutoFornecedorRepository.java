package simplespdv.app.cadastros.fornecedor;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProdutoFornecedorRepository extends JpaRepository<ProdutoFornecedorEntity, Integer> {
    // o produto da loja pelo código do fornecedor (único por fornecedor)
    Optional<ProdutoFornecedorEntity> findByFornecedorAndCodigo(Integer fornecedor, String codigo);

    // os fornecedores do produto (os códigos que vieram nas notas de compra)
    @Query(value = """
            SELECT pf.id AS id, f.id AS fornecedor, f.nome AS nome, f.cpf_cnpj AS cnpj, pf.codigo AS codigo, pf.unidade AS unidade
              FROM simples.tab_produto_fornecedor pf
              JOIN simples.tab_fornecedor f ON f.id = pf.fornecedor_id
             WHERE pf.produto_id = :produto
             ORDER BY f.nome, pf.codigo""", nativeQuery = true)
    List<Vinculo> doProduto(Integer produto);

    interface Vinculo {
        Integer getId();
        Integer getFornecedor();
        String getNome();
        String getCnpj();
        String getCodigo();
        String getUnidade();
    }
}
