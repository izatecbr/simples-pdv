package simplespdv.app.acessos;

import lombok.Data;

@Data
public class SessaoUsuarioResponse {
    private Integer id;
    private String nome;
    private boolean admin;
}
