package simplespdv.app.acessos;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

// Configurações › Empresa: os dados da loja da sessão (consultar: todos; alterar: admin)
@RestController
@RequestMapping("/empresa")
@RequiredArgsConstructor
public class EmpresaResource {
    private final EmpresaService service;

    @Todos
    @GetMapping
    public Response consultar() {
        return ResponseFactory.ok(service.atual());
    }

    @PutMapping
    public Response alterar(@RequestBody EmpresaRequest requisicao) {
        return ResponseFactory.ok(service.alterar(requisicao), "Dados da empresa gravados");
    }
}
