package simplespdv.app.cadastros.produto;

import simplespdv.infra.security.Todos;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/produtos")
@RequiredArgsConstructor
public class ProdutoResource {
    private final ProdutoService service;

    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody ProdutoRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.incluir(requisicao), "Produto incluído com sucesso"));
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody ProdutoRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Produto alterado com sucesso");
    }

    @GetMapping("/{id}")
    public Response buscar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.buscarEntity(id), "Produto localizado com sucesso");
    }

    // os fornecedores do produto e o código dele em cada um (vínculos criados pelas notas de compra)
    @GetMapping("/{id}/fornecedores")
    public Response fornecedores(@PathVariable Integer id) {
        return ResponseFactory.ok(service.fornecedores(id));
    }

    // tipo: um ou vários (P produto, S serviço); ausente = todos | estoque=true: só os que controlam estoque
    @Todos
    @GetMapping
    public Response listar(@RequestParam(value = "localiza", required = false) String localiza,
                           @RequestParam(value = "tipo", required = false) List<ProdutoTipo> tipo,
                           @RequestParam(value = "estoque", defaultValue = "false") boolean estoque,
                           Pageable pageable) {
        return ResponseFactory.ok(service.listar(localiza, tipo, estoque, pageable));
    }
}
