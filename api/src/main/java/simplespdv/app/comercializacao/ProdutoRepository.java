package simplespdv.app.comercializacao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProdutoRepository extends JpaRepository<ProdutoEntity, Integer> {

    // a busca do vínculo: pelo nome (contém) ou pelo SKU (código de barras) exato
    @Query("""
            select p from ProdutoEntity p
             where p.empresa = :empresa
               and (:termo = '' or lower(p.nome) like lower(concat('%', :termo, '%')) or p.sku = :termo)
             order by p.nome""")
    List<ProdutoEntity> buscar(@Param("empresa") Integer empresa, @Param("termo") String termo);

    Optional<ProdutoEntity> findFirstByEmpresaAndSku(Integer empresa, String sku);
}
