package simplespdv.app.cadastros.fornecedor.resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.app.cadastros.fornecedor.FornecedorService;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

@RestController
@RequestMapping("/fornecedores")
public class FornecedorResource {
    @Autowired
    private FornecedorService service;

    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody FornecedorRequest requisicao) {
        return ResponseEntity.status(201)
                .body(ResponseFactory.create(service.incluir(requisicao), "Fornecedor incluído com sucesso"));
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody FornecedorRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Fornecedor alterado com sucesso");
    }

    @GetMapping("/{id}")
    public Response buscar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.buscarEntity(id), "Fornecedor localizado com sucesso");
    }

    @GetMapping
    public Response listar(@RequestParam(value = "localiza", required = false) String localiza, Pageable pageable) {
        return ResponseFactory.ok(service.listar(localiza, pageable));
    }
}
