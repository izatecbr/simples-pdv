package simplespdv.app.comercializacao;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import simplespdv.app.comum.Periodo;

import java.util.ArrayList;
import java.util.List;

// a venda paga. codigo = o identificador criado pelo PDV: a mesma venda nunca grava duas vezes, e é a operação da nota
@Data
@Entity
@Table(name = "tab_venda", schema = "comercializacao")
public class VendaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String codigo;
    @Embedded
    private simplespdv.app.comum.Data data;
    @Embedded
    private Periodo periodo;
    // o do consumidor, só quando ele pede na nota
    private String cpf;
    private double total;
    // foi estornada: os pagamentos se repetem com o valor negativo
    private boolean estornada;
    // já foi enviada ao ERP
    private boolean integrada;
    @Embedded
    private VendaNota nota;
    @Column(name = "empresa_id")
    private Integer empresa;
    // o usuário que atendeu, quando informado (nulo: o cliente comprou sozinho)
    @Column(name = "atendente_id")
    private Integer atendente;
    @OneToMany(mappedBy = "venda", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id")
    @BatchSize(size = 100)
    private List<VendaItemEntity> itens = new ArrayList<>();
    @OneToMany(mappedBy = "venda", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("id")
    @BatchSize(size = 100)
    private List<VendaPagamentoEntity> pagamentos = new ArrayList<>();
}
