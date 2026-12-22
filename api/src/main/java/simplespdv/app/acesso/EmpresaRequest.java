package simplespdv.app.acesso;

import lombok.Data;

// os dados da empresa
@Data
public class EmpresaRequest {
    private String cnpj;
    private String razao;
    private String fantasia;
    private String ie;
    private String uf;
}
