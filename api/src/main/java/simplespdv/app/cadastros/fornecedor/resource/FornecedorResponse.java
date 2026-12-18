package simplespdv.app.cadastros.fornecedor.resource;

import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;

public interface FornecedorResponse {
    Integer getId();
    String getNome();
    String getCpfCnpj();
    String getEmail();
    Celular getCelular();
    Domicilio getDomicilio();
}
