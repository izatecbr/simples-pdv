package simplespdv.app.cadastros.grupo.resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.app.cadastros.grupo.GrupoService;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

@RestController
@RequestMapping("/grupos")
public class GrupoResource {
    @Autowired
    private GrupoService service;

    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody GrupoRequest requisicao) {
        return ResponseEntity.status(201)
                .body(ResponseFactory.create(service.incluir(requisicao), "Grupo incluído com sucesso"));
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody GrupoRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Grupo alterado com sucesso");
    }

    @DeleteMapping("/{id}")
    public Response excluir(@PathVariable Integer id) {
        service.excluir(id);
        return ResponseFactory.ok(id, "Grupo excluído com sucesso");
    }

    @GetMapping("/{id}")
    public Response buscar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.buscarEntity(id), "Grupo localizado com sucesso");
    }

    // ativos=true: só os ativos (escolha no cadastro de produtos)
    @GetMapping
    public Response listar(@RequestParam(value = "localiza", required = false) String localiza,
                           @RequestParam(value = "ativos", defaultValue = "false") boolean ativos,
                           Pageable pageable) {
        return ResponseFactory.ok(service.listar(localiza, ativos, pageable));
    }
}
