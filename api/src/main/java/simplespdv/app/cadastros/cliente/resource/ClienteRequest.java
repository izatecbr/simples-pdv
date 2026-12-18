package simplespdv.app.cadastros.cliente.resource;

import lombok.Data;
import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;

import java.time.LocalDate;

// obrigatórios: nome e celular (número; WhatsApp sim ou não)
@Data
public class ClienteRequest {
    private String nome;
    private String cpfCnpj;
    private Celular celular;
    private String email;
    private LocalDate aniversario;
    private Domicilio domicilio;
}
