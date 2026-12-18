package simplespdv.app.operacoes.aquisicao;

import simplespdv.app.operacoes.operacao.OperacaoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.time.LocalTime;

// Entradas avulsas no estoque (operação E, sem financeiro): a lista, as mais recentes primeiro
public interface EntradaRepository extends Repository<OperacaoEntity, Integer> {

    @Query(value = """
            select new simplespdv.app.operacoes.aquisicao.EntradaRepository$Linha(
                o.id, o.localizador, o.data.dia, o.data.hora, coalesce(o.nominal.nome, ''), o.numero, o.observacao,
                (select count(i) from o.itens i where i.removido = false), cast(o.status as string))
            from OperacaoEntity o
            where o.empresa = :empresa and o.tipo = simplespdv.app.operacoes.operacao.OperacaoTipo.E
            order by o.data.dia desc, o.id desc
            """,
            countQuery = """
            select count(o) from OperacaoEntity o
            where o.empresa = :empresa and o.tipo = simplespdv.app.operacoes.operacao.OperacaoTipo.E
            """)
    Page<Linha> listar(Integer empresa, Pageable pageable);

    record Linha(Integer id, String localizador, LocalDate dia, LocalTime hora, String fornecedor, String documento,
                 String observacao, Long itens, String status) {
    }
}
