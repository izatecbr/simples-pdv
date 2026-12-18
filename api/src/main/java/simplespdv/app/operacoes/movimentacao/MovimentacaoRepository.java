package simplespdv.app.operacoes.movimentacao;

import simplespdv.app.operacoes.operacao.OperacaoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

// Operações da empresa no período (pelo dia da operação), sem as canceladas, na ordem de data e id
public interface MovimentacaoRepository extends Repository<OperacaoEntity, Integer> {

    String FILTRO = """
            from OperacaoEntity o
            where o.empresa = :empresa and o.data.dia between :de and :ate
              and o.status <> simplespdv.app.operacoes.operacao.OperacaoStatus.L
            """;

    @Query(value = """
            select new simplespdv.app.operacoes.movimentacao.MovimentacaoResponse(
                o.id, o.localizador, o.data.dia, o.titulo, o.nominal.nome, o.valor.atual, o.tipo, o.valor.restante,
                o.fiscal.tipo, o.fiscal.numero, o.fiscal.autorizada)
            """ + FILTRO + " order by o.data.dia, o.id",
            countQuery = "select count(o) " + FILTRO)
    Page<MovimentacaoResponse> listar(@Param("empresa") Integer empresa, @Param("de") LocalDate de, @Param("ate") LocalDate ate,
                                      Pageable pageable);
}
