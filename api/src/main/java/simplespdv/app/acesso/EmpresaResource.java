package simplespdv.app.acesso;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

// Sistema › Empresa: os dados da empresa da instalação (sem cadastro: corpo vazio)
@RestController
@RequestMapping("/empresa")
@RequiredArgsConstructor
public class EmpresaResource {
    private final EmpresaService service;

    @GetMapping
    public Response buscar() {
        return ResponseFactory.ok(service.buscar().orElse(null));
    }

    @PutMapping
    public Response salvar(@RequestBody EmpresaRequest requisicao) {
        return ResponseFactory.ok(service.salvar(requisicao), "Empresa gravada com sucesso");
    }
}
