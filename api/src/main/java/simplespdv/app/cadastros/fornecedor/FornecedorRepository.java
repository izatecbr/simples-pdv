package simplespdv.app.cadastros.fornecedor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import simplespdv.app.cadastros.fornecedor.resource.FornecedorResponse;

import java.util.Optional;

public interface FornecedorRepository extends JpaRepository<FornecedorEntity, Integer> {
    Page<FornecedorResponse> findByEmpresaAndLocalizaContaining(Integer empresa, String localiza, Pageable pageable);

    // emitente da nota de compra: procurado pelo CNPJ (gravado sem pontuação) dentro da empresa
    Optional<FornecedorEntity> findFirstByEmpresaAndCpfCnpj(Integer empresa, String cpfCnpj);

    boolean existsByIdAndEmpresa(Integer id, Integer empresa);

    // duplicidade na empresa (na inclusão o id é 0)
    boolean existsByEmpresaAndCpfCnpjAndIdNot(Integer empresa, String cpfCnpj, Integer id);
}
