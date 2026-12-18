package simplespdv.app.operacoes.pagamento;

import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PagamentoRepository extends JpaRepository<PagamentoEntity, Integer> {

    // movimento nulo = os dois (o caixa do dia no Ext: entradas e saídas juntas)
    // Financeiro: previsto = compensação futura (Z a prazo) pelo vencimento | realizado = compensados
    // pelo dia do pagamento. Quem decide é a compensação (cpsc_realizada), não o meio. Cancelados não entram
    String PREVISTOS = """
            from OperacaoEntity o join o.pagamentos p
            where p.empresa = :empresa and (:movimento is null or p.movimento = :movimento) and p.cancelado = false
              and p.compensacao.realizada = false
              and p.vencimento between :de and :ate
              and upper(concat(coalesce(p.nominal.nome, o.nominal.nome, ''), ' ', coalesce(o.titulo, ''))) like concat('%', :nome, '%')
            """;
    String REALIZADOS = """
            from OperacaoEntity o join o.pagamentos p
            where p.empresa = :empresa and (:movimento is null or p.movimento = :movimento) and p.cancelado = false
              and p.compensacao.realizada = true
              and coalesce(p.compensacao.data, p.data) between :de and :ate
              and upper(concat(coalesce(p.nominal.nome, o.nominal.nome, ''), ' ', coalesce(o.titulo, ''))) like concat('%', :nome, '%')
            """;
    String LINHA = """
            select new simplespdv.app.operacoes.pagamento.PagamentoFinanceiroResponse(
                p.id, o.id, o.tipo, o.status, p.movimento, p.meio, coalesce(p.nominal.nome, o.nominal.nome), o.titulo, p.documento,
                p.vencimento, p.prazo, coalesce(p.compensacao.data, p.data), p.valor + p.acrescimo - p.desconto, o.localizador)
            """;
    String TOTAL = "select new simplespdv.app.operacoes.pagamento.TotalMeioResponse(p.meio, sum(p.valor + p.acrescimo - p.desconto)) ";

    @Query(value = LINHA + PREVISTOS + " order by p.vencimento, p.id", countQuery = "select count(p) " + PREVISTOS)
    Page<PagamentoFinanceiroResponse> listarPrevistos(@Param("empresa") Integer empresa, @Param("movimento") OperacaoMovimento movimento,
                                                      @Param("nome") String nome, @Param("de") LocalDate de, @Param("ate") LocalDate ate,
                                                      Pageable pageable);

    @Query(value = LINHA + REALIZADOS + " order by coalesce(p.compensacao.data, p.data) desc, p.id desc", countQuery = "select count(p) " + REALIZADOS)
    Page<PagamentoFinanceiroResponse> listarRealizados(@Param("empresa") Integer empresa, @Param("movimento") OperacaoMovimento movimento,
                                                       @Param("nome") String nome, @Param("de") LocalDate de, @Param("ate") LocalDate ate,
                                                       Pageable pageable);

    // o caixa (Movimentações): na mesma ordem das operações (dia, operação) para a conferência lado a lado
    @Query(value = LINHA + REALIZADOS + " order by coalesce(p.compensacao.data, p.data), o.id, p.id", countQuery = "select count(p) " + REALIZADOS)
    Page<PagamentoFinanceiroResponse> listarCaixa(@Param("empresa") Integer empresa, @Param("movimento") OperacaoMovimento movimento,
                                                  @Param("nome") String nome, @Param("de") LocalDate de, @Param("ate") LocalDate ate,
                                                  Pageable pageable);

    @Query(TOTAL + PREVISTOS + " group by p.meio")
    List<TotalMeioResponse> totalizarPrevistos(@Param("empresa") Integer empresa, @Param("movimento") OperacaoMovimento movimento,
                                               @Param("nome") String nome, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    @Query(TOTAL + REALIZADOS + " group by p.meio")
    List<TotalMeioResponse> totalizarRealizados(@Param("empresa") Integer empresa, @Param("movimento") OperacaoMovimento movimento,
                                                @Param("nome") String nome, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

}
