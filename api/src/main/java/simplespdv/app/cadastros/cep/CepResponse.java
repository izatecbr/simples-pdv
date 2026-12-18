package simplespdv.app.cadastros.cep;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

// endereço do CEP como o ViaCEP devolve (erro = true: CEP inexistente)
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CepResponse {
    private String cep;
    private String logradouro;
    private String complemento;
    private String bairro;
    private String localidade;
    private String uf;
    private Integer ibge;
    private boolean erro;
}
