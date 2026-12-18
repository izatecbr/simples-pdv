package simplespdv.app.cadastros.cep;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import simplespdv.app.comum.Domicilio;
import simplespdv.infra.business.RegistroIncompativelException;

/**
 * CEP pelo ViaCEP (https://viacep.com.br), consultado na hora: sem tabela de cache (o endereço fica gravado no
 * cadastro do cliente ou do fornecedor). CEP inexistente ou ViaCEP fora do ar: mensagem para o usuário digitar.
 */
@Slf4j
@Service
public class CepService {
    private final RestClient viaCep = RestClient.create("https://viacep.com.br");

    public CepResponse endereco(String cep) {
        String digitos = cep == null ? "" : cep.replaceAll("\\D", "");
        if (digitos.length() != 8)
            throw new RegistroIncompativelException("Informe o CEP com 8 dígitos");
        CepResponse resposta;
        try {
            resposta = viaCep.get().uri("/ws/{cep}/json/", digitos).retrieve().body(CepResponse.class);
        } catch (RestClientException e) {
            log.warn("ViaCEP sem resposta para o CEP {}: {}", digitos, e.getMessage());
            throw new RegistroIncompativelException("Não foi possível consultar o CEP agora: digite o endereço");
        }
        if (resposta == null || resposta.isErro())
            throw new RegistroIncompativelException("CEP " + digitos + " não localizado: confira ou digite o endereço");
        resposta.setCep(digitos);
        return resposta;
    }

    // "cep--numero" -> o domicílio com o endereço montado (logradouro, número, bairro, cidade/UF) e o IBGE
    public Domicilio domicilio(String cepNumero) {
        String[] partes = cepNumero == null ? new String[0] : cepNumero.split("--", 2);
        String numero = partes.length > 1 ? partes[1].trim() : "";
        if (numero.isEmpty())
            throw new RegistroIncompativelException("Informe o CEP e o número");
        CepResponse cep = endereco(partes[0]);
        Domicilio domicilio = new Domicilio();
        domicilio.setCep(cep.getCep());
        domicilio.setIbge(cep.getIbge());
        domicilio.setNumero(numero);
        domicilio.setEndereco("%s, nº %s Bairro: %s - %s/%s".formatted(cep.getLogradouro(), numero, cep.getBairro(),
                cep.getLocalidade(), cep.getUf()));
        return domicilio;
    }
}
