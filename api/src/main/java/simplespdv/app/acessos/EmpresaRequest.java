package simplespdv.app.acessos;

import lombok.Data;
import simplespdv.app.comum.Endereco;

// Configurações › Empresa: os dados da loja (vão no cabeçalho dos impressos)
@Data
public class EmpresaRequest {
    private String nome;
    private String fantasia;
    private String cpfCnpj;
    private String telefone;
    private String email;
    private Endereco endereco;
}
