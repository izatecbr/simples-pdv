package simplespdv.app.cadastros.produto.lote;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Lote de um produto: a validade, quanto entrou e quanto ainda resta (o saldo). Opcional: a loja informa só o que quer
 * controlar (normalmente no produto de compra, o fardo fechado), e a soma dos saldos nunca passa do estoque do produto
 * (a diferença é o estoque "sem lote"). O saldo é um termômetro: acompanha o estoque quando a loja aciona "Atualizar
 * saldos" (ver ProdutoLoteService.atualizarSaldos).
 */
@lombok.Data
@Entity
@Table(name = "tab_produto_lote", schema = "simples")
public class ProdutoLoteEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Column(name = "produto_id")
    private Integer produto;
    // lote do fabricante (pode não ter)
    private String codigo;
    @Column(name = "dt_fabricacao")
    private LocalDate fabricacao;
    @Column(name = "dt_validade")
    private LocalDate validade;
    @Column(name = "qtd_entrada")
    private double entrada;
    @Column(name = "qtd_saldo")
    private double saldo;
    // a entrada de origem (nota/avulsa), só informativo
    @Column(name = "operacao_id")
    private Integer operacao;
    private String observacao;
    // quando o lote foi informado
    @Column(name = "dt_dia")
    private LocalDate dia;
    @Column(name = "usuario_id")
    private Integer usuario;
    @Column(name = "empresa_id")
    private Integer empresa;
}
