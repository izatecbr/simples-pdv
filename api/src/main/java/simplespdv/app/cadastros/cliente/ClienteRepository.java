package simplespdv.app.cadastros.cliente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import simplespdv.app.cadastros.cliente.resource.ClienteResponse;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<ClienteEntity, Integer> {
    Page<ClienteResponse> findByEmpresaAndLocalizaContaining(Integer empresa, String localiza, Pageable pageable);

    Optional<ClienteEntity> findByIdAndEmpresa(Integer id, Integer empresa);

    // duplicidade na empresa (na inclusão o id é 0)
    boolean existsByEmpresaAndCelularNumeroAndIdNot(Integer empresa, String numero, Integer id);

    boolean existsByEmpresaAndCpfCnpjAndIdNot(Integer empresa, String cpfCnpj, Integer id);

    boolean existsByEmpresaAndEmailAndIdNot(Integer empresa, String email, Integer id);

    Optional<ClienteEntity> findFirstByEmpresaAndEmail(Integer empresa, String email);

    // o cliente pelo celular (único na loja)
    Optional<ClienteEntity> findFirstByEmpresaAndCelularNumero(Integer empresa, String numero);
}
