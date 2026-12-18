package simplespdv.app.operacoes.operacao;

import simplespdv.app.comum.Nominal;
import simplespdv.app.comum.Data;
import simplespdv.app.comum.Periodo;
import simplespdv.app.operacoes.operacao.item.OperacaoItemEntity;
import simplespdv.app.operacoes.pagamento.PagamentoEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@lombok.Data
@Entity
@Table(name = "tab_operacao", schema = "simples",
        uniqueConstraints = @UniqueConstraint(columnNames = {"empresa_id", "protocolo"}))
// Toda movimentação da loja é uma operação: venda (V), aquisição (A, gera o a pagar) e entrada no estoque sem
// financeiro (E). fiscal = o vínculo com a nota da venda (OperacaoFiscal)
public class OperacaoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;

    @Embedded
    private Data data;

    @Embedded
    private Nominal nominal;

    @Enumerated(EnumType.STRING)
    private OperacaoTipo tipo;

    @Enumerated(EnumType.STRING)
    private OperacaoStatus status = OperacaoStatus.C;

    private String localizador;

    // número do documento: na aquisição, o da nota do fornecedor
    private String numero;

    // chave de acesso da nota do fornecedor (aquisição): única na loja
    private String protocolo;

    private String titulo;

    private String detalhe;

    private String observacao;

    @Embedded
    private OperacaoValor valor;

    @Embedded
    @Setter(AccessLevel.NONE)
    private Periodo periodo = Periodo.of();

    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "operacao_id")
    private List<PagamentoEntity> pagamentos = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "operacao_id")
    private List<OperacaoItemEntity> itens = new ArrayList<>();

    // quem atendeu (venda: o logado ou o escolhido no PDV); usuario = quem registrou
    @Column(name = "atendente_id")
    private Integer atendente;

    @Column(name = "usuario_id")
    private Integer usuario;

    @Column(name = "empresa_id")
    private Integer empresa;

    @Embedded
    private OperacaoCancelamento cancelamento;

    @Embedded
    private OperacaoFiscal fiscal;

    public void atualizarRestante() {
        OperacaoMovimento movimentoDaOperacao = tipo == null ? null : tipo.getMovimento();
        if (valor == null)
            valor = new OperacaoValor();
        double aberto = pagamentos.stream()
                .filter(PagamentoEntity::isEmAberto)
                .filter(p -> movimentoDaOperacao == null || p.getMovimento() == movimentoDaOperacao)
                .mapToDouble(PagamentoEntity::getTotal)
                .sum();
        valor.setRestante(Math.round(aberto * 100) / 100.0);
    }
}
