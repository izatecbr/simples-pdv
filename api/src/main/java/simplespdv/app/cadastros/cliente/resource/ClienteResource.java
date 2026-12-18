package simplespdv.app.cadastros.cliente.resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.app.cadastros.cliente.ClienteService;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

@RestController
@RequestMapping("/clientes")
public class ClienteResource {
    @Autowired
    private ClienteService service;

    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody ClienteRequest requisicao) {
        return ResponseEntity.status(201)
                .body(ResponseFactory.create(service.incluir(requisicao), "Cliente incluído com sucesso"));
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody ClienteRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Cliente alterado com sucesso");
    }

    // só a anotação rápida do cliente (ex.: galões x validades): { "adicionais": "..." }
    @PatchMapping("/{id}/adicionais")
    public Response alterarAdicionais(@PathVariable Integer id, @RequestBody java.util.Map<String, String> corpo) {
        return ResponseFactory.ok(service.alterarAdicionais(id, corpo.get("adicionais")), "Adicionais gravados");
    }

    @GetMapping("/{id}")
    public Response buscar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.buscarEntity(id), "Cliente localizado com sucesso");
    }

    @GetMapping
    public Response listar(@RequestParam(value = "localiza", required = false) String localiza, Pageable pageable) {
        return ResponseFactory.ok(service.listar(localiza, pageable));
    }
}
