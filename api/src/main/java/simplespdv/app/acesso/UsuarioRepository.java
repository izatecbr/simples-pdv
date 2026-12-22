package simplespdv.app.acesso;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<UsuarioEntity, Integer> {
    Optional<UsuarioEntity> findByLogin(String login);

    List<UsuarioEntity> findByEmpresaOrderByNome(Integer empresa);
}
