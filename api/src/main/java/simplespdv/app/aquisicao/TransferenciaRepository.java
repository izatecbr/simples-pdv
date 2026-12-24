package simplespdv.app.aquisicao;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TransferenciaRepository extends JpaRepository<TransferenciaEntity, Integer> {

    // o que há no depósito para o produto: os itens de notas concluídas, com saldo, das mercadorias vinculadas a ele. O
    // que vence antes vem primeiro; sem validade, depois, pela compra mais antiga
    @Query("""
            select i from AquisicaoItemEntity i join fetch i.aquisicao a join fetch i.mercadoria m
             where a.empresa = :empresa and a.situacao = 'C' and m.conversao.produto = :produto and i.saldo > 0
             order by i.lote.validade nulls last, a.emissao, i.id""")
    List<AquisicaoItemEntity> lotes(@Param("empresa") Integer empresa, @Param("produto") Integer produto);

    @Query("select count(m) from MercadoriaEntity m where m.empresa = :empresa and m.conversao.produto = :produto")
    long vinculadas(@Param("empresa") Integer empresa, @Param("produto") Integer produto);

    @Query("""
            select count(i) from AquisicaoItemEntity i
             where i.aquisicao.empresa = :empresa and i.aquisicao.situacao = 'I' and i.mercadoria.conversao.produto = :produto""")
    long porConferir(@Param("empresa") Integer empresa, @Param("produto") Integer produto);

    // o histórico, da mais recente. de/ate já vêm como limites do intervalo; produto 0 = todos
    @Query("""
            select new simplespdv.app.aquisicao.TransferenciaResponse(t.id, t.registro, p.id, p.nome, p.unidade, f.nome, m.nome,
                   m.unidade, a.id, a.numero, t.quantidade, t.fator, t.entrada, i.preco,
                   t.lote.numero, t.lote.validade)
              from TransferenciaEntity t
              join ProdutoEntity p on p.id = t.produto
              join MercadoriaEntity m on m.id = t.mercadoria
              join m.fornecedor f
              join AquisicaoEntity a on a.id = t.aquisicao
              join AquisicaoItemEntity i on i.id = t.item
             where t.empresa = :empresa and t.registro >= :de and t.registro < :ate and (:produto = 0 or t.produto = :produto)
             order by t.registro desc, t.id desc""")
    List<TransferenciaResponse> historico(@Param("empresa") Integer empresa, @Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate,
                                          @Param("produto") Integer produto, Limit limite);

    List<TransferenciaEntity> findByItem(Integer item);

    // os três saldos mudam direto no banco. O do item só baixa se ainda houver (0 = outra reposição levou antes)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AquisicaoItemEntity i set i.saldo = i.saldo - :quantidade where i.id = :id and i.saldo >= :quantidade")
    int baixarItem(@Param("id") Integer id, @Param("quantidade") double quantidade);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MercadoriaEntity m set m.saldo = m.saldo - :quantidade where m.id = :id")
    void baixarMercadoria(@Param("id") Integer id, @Param("quantidade") double quantidade);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ProdutoEntity p set p.estoque.atual = p.estoque.atual + :entrada where p.id = :id")
    void subirProduto(@Param("id") Integer id, @Param("entrada") double entrada);
}
