package simplespdv.app.operacoes.pagamento;

import simplespdv.app.comum.Nominal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import simplespdv.app.comum.Periodo;
import simplespdv.app.operacoes.operacao.OperacaoMovimento;

import java.time.LocalDate;

@Entity
@Table(name = "tab_operacao_pagto", schema = "simples")
@Data
public class PagamentoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(length = 1)
    private MeioPagamento meio;

    private LocalDate data = LocalDate.now();

    private LocalDate vencimento = LocalDate.now();

    private LocalDate prazo= LocalDate.now();

    private String documento;
    @Enumerated(EnumType.STRING)
    @Column(length = 1)
    private OperacaoMovimento movimento;

    @Embedded
    private Nominal nominal;

    private double valor;

    private double acrescimo;

    private double desconto;

    private double realizado;

    private boolean cancelado;

    private String observacao;

    @Column(name = "usuario_id")
    private Integer usuario;

    @Column(name = "empresa_id")
    private Integer empresa;

    @Embedded
    @Setter(AccessLevel.NONE)
    private Periodo periodo = Periodo.of();

    // sempre presente: realizada = false enquanto a compensação é futura (Z a prazo: o a pagar da compra)
    @Embedded
    private Compensacao compensacao = new Compensacao();


    public double getTotal() {
        return valor + acrescimo - desconto;
    }

    /**
     * Pago? Quem decide é a compensação (cpsc_realizada), não o meio: Z (a prazo) é de compensação futura até a
     * baixa; os demais meios já nascem compensados.
     */
    public boolean isRealizado() {
        return compensacao != null && compensacao.isRealizada();
    }

    // em aberto: nem cancelado nem compensado (previsto)
    public boolean isEmAberto() {
        return !cancelado && !isRealizado();
    }

    // baixa: o meio efetivo, o valor que entrou, o dia e quem baixou
    public void compensar(MeioPagamento meioEfetivo, double valorPago, LocalDate dia, Integer operador) {
        if (compensacao == null)
            compensacao = new Compensacao();
        compensacao.setRealizada(true);
        compensacao.setMeio(meioEfetivo);
        compensacao.setValor(valorPago);
        compensacao.setData(dia);
        compensacao.setOperador(operador);
        meio = meioEfetivo;
        realizado = valorPago;
        data = dia;
    }
}
