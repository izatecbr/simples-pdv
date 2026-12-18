package simplespdv.app.acessos;

import lombok.Data;

// cadastro de usuário (admin). senha: só na inclusão (depois, pela rota de senha)
@Data
public class UsuarioRequest {
    private String login;
    private String nome;
    private String senha;
    private boolean admin;
    private boolean inativo;
    // meta de vendas do mês (R$) como atendente; 0 = sem meta
    private double meta;
}
