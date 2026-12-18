package simplespdv.app.acessos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// a loja da sessão (cpfCnpj: cabeçalho de impressos, só dígitos; o front formata)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SessaoEmpresaResponse {
    private Integer id;
    private String nome;
    private String cpfCnpj;
}
