package simplespdv.app.acessos;

import lombok.Data;

// troca de senha: atual (só quando é a própria) e a nova
@Data
public class SenhaRequest {
    private String atual;
    private String nova;
}
