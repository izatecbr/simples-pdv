package simplespdv.app.cadastros.cliente;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;
import simplespdv.infra.util.Textos;

import java.time.LocalDate;

// Cliente da loja: o celular é único na loja (quando informado)
@Data
@Entity
@Table(name = "tab_cliente", schema = "simples",
        uniqueConstraints = @UniqueConstraint(columnNames = {"empresa_id", "cel_numero"}))
public class ClienteEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    @Column(name = "empresa_id")
    private Integer empresa;
    private String nome;
    private String email;
    @Column(name = "cpf_cnpj")
    private String cpfCnpj;
    private LocalDate aniversario;
    @Embedded
    private Celular celular = new Celular();
    @Embedded
    private Domicilio domicilio = new Domicilio();
    private String localiza;
    // anotações livres sobre o cliente
    private String adicionais;

    @PrePersist
    @PreUpdate
    private void definirLocaliza() {
        this.localiza = Textos.localiza(150, cpfCnpj, nome, celular == null ? null : celular.getNumero());
    }
}
