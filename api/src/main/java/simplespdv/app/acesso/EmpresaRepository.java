package simplespdv.app.acesso;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmpresaRepository extends JpaRepository<EmpresaEntity, Integer> {
    // uma empresa por instalação: a primeira
    Optional<EmpresaEntity> findFirstByOrderById();
}
