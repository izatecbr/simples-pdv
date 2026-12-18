package simplespdv.app.cadastros.cep;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

// consulta de CEP (cadastro de cliente e fornecedor): todos os usuários logados
@Todos
@RestController
@RequestMapping("/ceps")
@RequiredArgsConstructor
public class CepWebservice {
    private final CepService service;

    @GetMapping("/{cep}")
    public Response endereco(@PathVariable String cep) {
        return ResponseFactory.ok(service.endereco(cep), "CEP localizado");
    }

    // cepNumero = "01310100--1000": o domicílio com o endereço montado
    @GetMapping("/domicilio/{cepNumero}")
    public Response domicilio(@PathVariable String cepNumero) {
        return ResponseFactory.ok(service.domicilio(cepNumero), "Endereço localizado");
    }
}
