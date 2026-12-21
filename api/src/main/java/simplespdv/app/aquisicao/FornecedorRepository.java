package simplespdv.app.aquisicao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FornecedorRepository extends JpaRepository<FornecedorEntity, Integer> {
    Optional<FornecedorEntity> findByEmpresaAndCnpj(Integer empresa, String cnpj);
}
