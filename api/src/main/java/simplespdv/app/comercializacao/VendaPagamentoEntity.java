package simplespdv.app.comercializacao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Setter;
import lombok.ToString;

// uma forma de pagamento da venda. Hoje é uma só; dividida em várias, a soma é o total da venda
@Data
@Entity
@Table(name = "tab_venda_pagamento", schema = "comercializacao")
public class VendaPagamentoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venda_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private VendaEntity venda;
    private String meio;
    private double valor;
    // quando entrou (o da venda) ou saiu (o do estorno, com o valor negativo)
    @Embedded
    private simplespdv.app.comum.Data data;
    // a operação da maquininha (nulo: simulado)
    @Column(name = "tef_id")
    private Integer tef;
}
