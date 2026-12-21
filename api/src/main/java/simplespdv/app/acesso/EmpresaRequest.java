package simplespdv.app.acesso;

import lombok.Data;

// os dados da empresa (a senha do certificado: só quando informada; vazia mantém a atual)
@Data
public class EmpresaRequest {
    private String cnpj;
    private String razao;
    private String fantasia;
    private String ie;
    private String uf;
    private String ambiente;
    private String certSenha;
}
