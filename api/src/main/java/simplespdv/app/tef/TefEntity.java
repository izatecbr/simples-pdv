package simplespdv.app.tef;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

import java.time.LocalDateTime;

// uma operação na maquininha (os status estão na migration V2__tef.sql)
@Data
@Entity
@Table(name = "tab_tef", schema = "comercializacao")
public class TefEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private long numero;
    private String tipo;
    private String status;
    private boolean avulsa;
    private boolean confirmar = true;
    private String meio;
    private double valor;
    private int parcelas = 1;
    private String rede;
    private String controle;
    private String nsu;
    private String autorizacao;
    @Column(name = "comprovante_dia")
    private String comprovanteDia;
    @Column(name = "comprovante_hora")
    private String comprovanteHora;
    private String cartao;
    private String mensagem;
    @Column(name = "via_cliente")
    private String viaCliente;
    @Column(name = "via_loja")
    private String viaLoja;
    @Embedded
    private simplespdv.app.comum.Data data;
    @Column(name = "dt_resposta")
    private LocalDateTime resposta;
    // a venda que este cancelamento desfaz
    @Column(name = "original_id")
    private Integer original;
}
