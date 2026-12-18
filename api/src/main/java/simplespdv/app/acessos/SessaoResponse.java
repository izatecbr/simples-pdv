package simplespdv.app.acessos;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

// empresas: a loja numa lista (o mesmo formato da API do IzaPay, que tem várias)
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SessaoResponse {
    private String token;
    private LocalDateTime dataHoraExpiracao;
    private SessaoUsuarioResponse usuario;
    private SessaoEmpresaResponse empresa;
    private List<SessaoEmpresaResponse> empresas;
}
