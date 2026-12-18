package simplespdv.app.acessos;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Setter;

// quem entra no sistema: admin faz tudo; sem admin (operador do caixa) só as rotas com @Todos
@lombok.Data
@Entity
@Table(name = "tab_usuario", schema = "simples")
public class UsuarioEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;
    private String login;
    private String nome;
    private String senha;
    private boolean inativo;
    private boolean admin;
    // meta de vendas do mês (R$) como atendente; 0 = sem meta
    private double meta;
    @Column(name = "empresa_id")
    private Integer empresa;
}
