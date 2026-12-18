package simplespdv.app.acessos;

import lombok.Data;

// usuário na lista (sem a senha)
@Data
public class UsuarioResponse {
    private Integer id;
    private String login;
    private String nome;
    private boolean admin;
    private boolean inativo;
    private double meta;

    static UsuarioResponse de(UsuarioEntity usuario) {
        UsuarioResponse resposta = new UsuarioResponse();
        resposta.id = usuario.getId();
        resposta.login = usuario.getLogin();
        resposta.nome = usuario.getNome();
        resposta.admin = usuario.isAdmin();
        resposta.inativo = usuario.isInativo();
        resposta.meta = usuario.getMeta();
        return resposta;
    }
}
