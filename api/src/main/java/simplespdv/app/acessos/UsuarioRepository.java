package simplespdv.app.acessos;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<UsuarioEntity, Integer> {

    Optional<UsuarioEntity> findByLogin(String login);

    List<UsuarioEntity> findByEmpresaOrderByNome(Integer empresa);

    // admins ativos da loja: ela nunca fica sem nenhum
    long countByEmpresaAndAdminTrueAndInativoFalse(Integer empresa);
}
