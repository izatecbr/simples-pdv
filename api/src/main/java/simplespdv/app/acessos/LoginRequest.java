package simplespdv.app.acessos;

import lombok.Data;

@Data
public class LoginRequest {
    private String usuario;
    private String senha;
}
