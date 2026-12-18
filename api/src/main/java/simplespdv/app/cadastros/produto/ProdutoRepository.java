package simplespdv.app.cadastros.produto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface ProdutoRepository extends JpaRepository<ProdutoEntity, Integer> {

    Page<ProdutoResponse> findByEmpresaAndLocalizaContaining(Integer empresa, String localiza, Pageable pageable);

    // filtro por tipo (ex.: só serviços na escolha do atendimento)
    Page<ProdutoResponse> findByEmpresaAndTipoInAndLocalizaContaining(Integer empresa, Collection<ProdutoTipo> tipos, String localiza, Pageable pageable);

    // só os que controlam estoque (ex.: a entrada avulsa)
    Page<ProdutoResponse> findByEmpresaAndEstoqueAtivoTrueAndInativoFalseAndLocalizaContaining(Integer empresa, String localiza, Pageable pageable);

    // a Performance: os produtos (P) ativos da empresa, pelo nome
    java.util.List<ProdutoEntity> findByEmpresaAndTipoAndInativoFalseOrderByNome(Integer empresa, ProdutoTipo tipo);

    // SKU único na empresa (quando informado)
    boolean existsByEmpresaAndSkuIgnoreCaseAndIdNot(Integer empresa, String sku, Integer id);

    // Saldo por update atômico (o banco soma sobre o valor atual; est_atual é updatable = false na entidade):
    // quantidade positiva = entrada (compra, entrada), negativa = saída (venda). Só produto com controle de estoque
    // ativo muda; o saldo pode ficar negativo (a venda não é barrada por falta de saldo)
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE simples.tab_produto SET est_atual = est_atual + :quantidade WHERE id = :id AND est_ativo = true",
            nativeQuery = true)
    int movimentarEstoque(@Param("id") Integer id, @Param("quantidade") double quantidade);
}
