package simplespdv.app.tef;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TefRepository extends JpaRepository<TefEntity, Integer> {
    Optional<TefEntity> findByNumero(long numero);

    List<TefEntity> findByStatusInOrderById(Collection<String> status);

    List<TefEntity> findAllByOrderByIdDesc(Limit limite);

    @Query("select coalesce(max(t.numero), 0) from TefEntity t")
    long ultimoNumero();

    // só muda se ainda estiver na situação esperada: a venda e o desfazimento nunca ficam os dois com a mesma operação
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update TefEntity t set t.status = :para where t.id = :id and t.status = :de")
    int mudar(@Param("id") Integer id, @Param("de") String de, @Param("para") String para);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("update TefEntity t set t.status = 'VD' where t.id = :id and t.status = 'AP' and t.avulsa = false and t.meio = :meio and abs(t.valor - :valor) < 0.005")
    int usar(@Param("id") Integer id, @Param("meio") String meio, @Param("valor") double valor);
}
