package simplespdv.app.cadastros.produto.conversao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProdutoConversaoRepository extends JpaRepository<ProdutoConversaoEntity, Integer> {
    List<ProdutoConversaoEntity> findByEmpresaAndInativoFalseOrderByOrigemNomeAscDestinoNomeAsc(Integer empresa);

    Optional<ProdutoConversaoEntity> findByIdAndEmpresa(Integer id, Integer empresa);

    // o par é único (ativo ou não): incluir de novo reativa
    Optional<ProdutoConversaoEntity> findByEmpresaAndOrigemIdAndDestinoId(Integer empresa, Integer origem, Integer destino);
}
