package simplespdv.app.cadastros.fornecedor.resource;

import lombok.Data;
import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;

@Data
public class FornecedorRequest {
    private String nome;
    private String cpfCnpj;
    private String email;
    // opcional: o fornecedor que vem pela nota não traz celular
    private Celular celular;
    private Domicilio domicilio;
}
