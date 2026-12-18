package simplespdv.app.cadastros.produto.lote;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProdutoLoteRepository extends JpaRepository<ProdutoLoteEntity, Integer> {

    Optional<ProdutoLoteEntity> findByIdAndEmpresa(Integer id, Integer empresa);

    // a tela: os lotes da empresa, da validade mais próxima
    List<ProdutoLoteEntity> findByEmpresaOrderByValidadeAscIdAsc(Integer empresa);

    // os que ainda têm saldo (a atualização e a regra "soma dos saldos <= estoque")
    List<ProdutoLoteEntity> findByEmpresaAndSaldoGreaterThanOrderByValidadeAscIdAsc(Integer empresa, double saldo);

    List<ProdutoLoteEntity> findByEmpresaAndProdutoAndSaldoGreaterThan(Integer empresa, Integer produto, double saldo);
}
