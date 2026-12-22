package simplespdv.app.aquisicao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TransferenciaRepository extends JpaRepository<TransferenciaEntity, Integer> {

    // o que há no depósito para o produto: os itens de notas concluídas, com saldo, das mercadorias vinculadas a ele; a
    // compra mais antiga primeiro
    @Query("""
            select i from AquisicaoItemEntity i join fetch i.aquisicao a join fetch i.mercadoria m
             where a.empresa = :empresa and a.situacao = 'C' and m.conversao.produto = :produto and i.saldo > 0
             order by a.emissao, i.id""")
    List<AquisicaoItemEntity> lotes(@Param("empresa") Integer empresa, @Param("produto") Integer produto);

    @Query("select count(m) from MercadoriaEntity m where m.empresa = :empresa and m.conversao.produto = :produto")
    long vinculadas(@Param("empresa") Integer empresa, @Param("produto") Integer produto);

    @Query("""
            select count(i) from AquisicaoItemEntity i
             where i.aquisicao.empresa = :empresa and i.aquisicao.situacao = 'I' and i.mercadoria.conversao.produto = :produto""")
    long porConferir(@Param("empresa") Integer empresa, @Param("produto") Integer produto);

    // os três saldos mudam direto no banco. O do item só baixa se ainda houver (0 = outra reposição levou antes)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AquisicaoItemEntity i set i.saldo = i.saldo - :quantidade where i.id = :id and i.saldo >= :quantidade")
    int baixarItem(@Param("id") Integer id, @Param("quantidade") double quantidade);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MercadoriaEntity m set m.saldo = m.saldo - :quantidade where m.id = :id")
    void baixarMercadoria(@Param("id") Integer id, @Param("quantidade") double quantidade);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ProdutoEntity p set p.saldo = p.saldo + :entrada where p.id = :id")
    void subirProduto(@Param("id") Integer id, @Param("entrada") double entrada);
}
