package simplespdv.app.aquisicao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MercadoriaRepository extends JpaRepository<MercadoriaEntity, Integer> {

    Optional<MercadoriaEntity> findByFornecedorIdAndCodigo(Integer fornecedor, String codigo);

    // outra mercadoria já vinculada com o mesmo código de barras da unidade (o mesmo item de outro fornecedor)
    Optional<MercadoriaEntity> findFirstByEmpresaAndEanUnidadeAndConversaoProdutoNotNull(Integer empresa, String eanUnidade);

    // a lista: pelo nome, código ou código de barras; semVinculo = só as que ainda não têm produto
    @Query("""
            select m from MercadoriaEntity m
             where m.empresa = :empresa
               and (:termo = '' or lower(m.nome) like lower(concat('%', :termo, '%')) or m.codigo = :termo
                    or m.ean = :termo or m.eanUnidade = :termo or lower(m.fornecedor.nome) like lower(concat('%', :termo, '%')))
               and (:semVinculo = false or m.conversao.produto is null)
             order by m.nome""")
    List<MercadoriaEntity> listar(@Param("empresa") Integer empresa, @Param("termo") String termo, @Param("semVinculo") boolean semVinculo);
}
