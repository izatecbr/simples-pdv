package simplespdv.app.operacoes.performance;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import simplespdv.app.operacoes.operacao.OperacaoEntity;

import java.util.List;

// As somas da Performance, só de vendas concluídas (V, C) e itens não removidos, pelo período AAMM (índice
// ix_item_periodo). Cada linha é um Object[]
public interface PerformanceRepository extends Repository<OperacaoEntity, Integer> {

    String VENDAS = """
            from OperacaoEntity o join o.itens i
             where o.empresa = :empresa
               and o.tipo = simplespdv.app.operacoes.operacao.OperacaoTipo.V
               and o.status = simplespdv.app.operacoes.operacao.OperacaoStatus.C
               and i.removido = false
               and i.periodo.numero between :de and :ate
            """;

    // por produto no intervalo de períodos: [produto, nome, quantidade, valor]
    @Query("select i.produto.id, max(i.produto.nome), sum(i.quantidade), sum(i.valor.total) " + VENDAS + " group by i.produto.id")
    List<Object[]> porProduto(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // por produto e período (a matriz): [produto, periodo, quantidade, valor]
    @Query("select i.produto.id, i.periodo.numero, sum(i.quantidade), sum(i.valor.total) " + VENDAS + " group by i.produto.id, i.periodo.numero")
    List<Object[]> porProdutoEPeriodo(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // itens vendidos por período: [periodo, quantidade]
    @Query("select i.periodo.numero, sum(i.quantidade) " + VENDAS + " group by i.periodo.numero")
    List<Object[]> itensPorPeriodo(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // vendas (quantidade de operações) e faturamento (com o desconto/acréscimo do total) por período: [periodo, vendas, valor]
    @Query("""
            select o.periodo.numero, count(o), sum(o.valor.atual) from OperacaoEntity o
             where o.empresa = :empresa
               and o.tipo = simplespdv.app.operacoes.operacao.OperacaoTipo.V
               and o.status = simplespdv.app.operacoes.operacao.OperacaoStatus.C
               and o.periodo.numero between :de and :ate
             group by o.periodo.numero""")
    List<Object[]> vendasPorPeriodo(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // por atendente e período: [atendente, periodo, vendas, valor] (venda antiga sem atendente: quem registrou)
    @Query("""
            select coalesce(o.atendente, o.usuario), o.periodo.numero, count(o), sum(o.valor.atual) from OperacaoEntity o
             where o.empresa = :empresa
               and o.tipo = simplespdv.app.operacoes.operacao.OperacaoTipo.V
               and o.status = simplespdv.app.operacoes.operacao.OperacaoStatus.C
               and o.periodo.numero between :de and :ate
             group by coalesce(o.atendente, o.usuario), o.periodo.numero""")
    List<Object[]> vendasPorAtendente(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);
}
