package simplespdv.app.desempenho;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import simplespdv.app.comercializacao.VendaEntity;

import java.time.LocalDate;
import java.util.List;

// as somas do Desempenho, pelo período AAMM ou pelo dia. Cada linha é um Object[]
public interface DesempenhoRepository extends Repository<VendaEntity, Integer> {
    String ITENS = " from VendaItemEntity i where i.venda.empresa = :empresa and i.periodo.numero between :de and :ate ";

    // por período: [periodo, vendas, valor]
    @Query("""
            select v.periodo.numero, count(v), sum(v.total) from VendaEntity v
             where v.empresa = :empresa and v.periodo.numero between :de and :ate
             group by v.periodo.numero""")
    List<Object[]> vendas(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // itens vendidos por período: [periodo, quantidade]
    @Query("select i.periodo.numero, sum(i.quantidade)" + ITENS + "group by i.periodo.numero")
    List<Object[]> itens(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // por produto: [produto, quantidade, valor]
    @Query("select i.produto, sum(i.quantidade), sum(i.total)" + ITENS + "group by i.produto")
    List<Object[]> porProduto(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // por produto e período (a matriz): [produto, periodo, quantidade, valor]
    @Query("select i.produto, i.periodo.numero, sum(i.quantidade), sum(i.total)" + ITENS + "group by i.produto, i.periodo.numero")
    List<Object[]> porProdutoEPeriodo(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // por produto desde um dia: [produto, quantidade]
    @Query("select i.produto, sum(i.quantidade) from VendaItemEntity i where i.venda.empresa = :empresa and i.dia >= :desde group by i.produto")
    List<Object[]> vendidoDesde(@Param("empresa") Integer empresa, @Param("desde") LocalDate desde);

    // por atendente e período (nulo: autoatendimento): [atendente, periodo, vendas, valor]
    @Query("""
            select v.atendente, v.periodo.numero, count(v), sum(v.total) from VendaEntity v
             where v.empresa = :empresa and v.periodo.numero between :de and :ate
             group by v.atendente, v.periodo.numero""")
    List<Object[]> porAtendente(@Param("empresa") Integer empresa, @Param("de") int de, @Param("ate") int ate);

    // por dia e hora: [dia, hora (0 a 23), vendas, valor]
    @Query("""
            select v.data.dia, hour(v.data.hora), count(v), sum(v.total) from VendaEntity v
             where v.empresa = :empresa and v.data.dia between :de and :ate
             group by v.data.dia, hour(v.data.hora)""")
    List<Object[]> porHora(@Param("empresa") Integer empresa, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    // o dia da primeira venda da loja (nulo: nenhuma)
    @Query("select min(v.data.dia) from VendaEntity v where v.empresa = :empresa")
    LocalDate primeiraVenda(@Param("empresa") Integer empresa);

    // o que está no depósito, na unidade do produto (saldo da mercadoria x fator): [produto, quantidade]
    @Query("""
            select m.conversao.produto, sum(m.saldo * m.conversao.fator) from MercadoriaEntity m
             where m.empresa = :empresa and m.conversao.produto is not null
             group by m.conversao.produto""")
    List<Object[]> deposito(@Param("empresa") Integer empresa);
}
