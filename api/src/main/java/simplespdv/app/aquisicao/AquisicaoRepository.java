package simplespdv.app.aquisicao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AquisicaoRepository extends JpaRepository<AquisicaoEntity, Integer> {
    Optional<AquisicaoEntity> findByEmpresaAndChave(Integer empresa, String chave);

    List<AquisicaoEntity> findByEmpresaOrderByEmissaoDescIdDesc(Integer empresa);
}
