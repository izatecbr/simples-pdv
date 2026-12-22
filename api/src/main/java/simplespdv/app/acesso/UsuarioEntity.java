package simplespdv.app.acesso;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import lombok.ToString;

// quem entra no sistema: admin faz tudo; sem admin, só as rotas com @Todos
@Data
@Entity
@Table(name = "tab_usuario", schema = "acesso")
public class UsuarioEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Integer id;
    private String login;
    private String nome;
    @ToString.Exclude
    private String senha;
    private boolean admin;
    private boolean inativo;
    // de vendas no mês, como atendente (R$; 0 = sem meta)
    private double meta;
}
