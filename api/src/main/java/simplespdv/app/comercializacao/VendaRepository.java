package simplespdv.app.comercializacao;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VendaRepository extends JpaRepository<VendaEntity, Integer> {
    Optional<VendaEntity> findByCodigo(String codigo);

    // da mais recente. de/ate já vêm como limites do intervalo
    @Query("select v from VendaEntity v where v.empresa = :empresa and v.registro >= :de and v.registro < :ate order by v.registro desc, v.id desc")
    List<VendaEntity> periodo(@Param("empresa") Integer empresa, @Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate, Limit limite);

    // direto no banco (duas vendas ao mesmo tempo não se perdem). Pode ficar negativo: o cliente está com o item na mão, e o
    // saldo negativo mostra que faltou repor
    @Modifying(flushAutomatically = true)
    @Query("update ProdutoEntity p set p.saldo = p.saldo - :quantidade where p.id = :id")
    void baixarProduto(@Param("id") Integer id, @Param("quantidade") double quantidade);
}
