package simplespdv.app.cadastros.produto.conversao;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProdutoTransferenciaRepository extends JpaRepository<ProdutoTransferenciaEntity, Integer> {
    Page<ProdutoTransferenciaEntity> findByEmpresaOrderByIdDesc(Integer empresa, Pageable pageable);
}
