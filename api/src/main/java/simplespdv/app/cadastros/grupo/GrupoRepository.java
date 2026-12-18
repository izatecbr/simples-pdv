package simplespdv.app.cadastros.grupo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import simplespdv.app.cadastros.grupo.resource.GrupoResponse;

public interface GrupoRepository extends JpaRepository<GrupoEntity, Integer> {
    Page<GrupoResponse> findByEmpresaAndLocalizaContaining(Integer empresa, String localiza, Pageable pageable);

    Page<GrupoResponse> findByEmpresaAndInativoFalseAndLocalizaContaining(Integer empresa, String localiza, Pageable pageable);

    // grupo escolhido no produto: tem que ser da empresa
    boolean existsByIdAndEmpresa(Integer id, Integer empresa);

    // nome único entre os grupos da empresa e entre os subgrupos do mesmo grupo (comparado pelo localiza: sem acento
    // e em maiúsculas). Ex.: "Outros" pode existir em Bebidas e em Granel
    @Query("""
            select count(g) > 0 from GrupoEntity g
             where g.empresa = :empresa and g.localiza = :localiza and g.id <> :id
               and ((:pai is null and g.pai is null) or g.pai = :pai)""")
    boolean nomeEmUso(Integer empresa, String localiza, Integer id, Integer pai);

    // o grupo tem subgrupos (não pode virar subgrupo)
    boolean existsByPai(Integer pai);

    // subgrupo escolhido no produto: da empresa e do grupo do produto
    boolean existsByIdAndEmpresaAndPai(Integer id, Integer empresa, Integer pai);
}
