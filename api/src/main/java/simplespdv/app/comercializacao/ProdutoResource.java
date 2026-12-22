package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

/**
 * Comercialização › Produtos:
 *   GET  /produtos?termo=   a lista (descrição ou SKU exato)
 *   GET  /produtos/{id}     um produto
 *   POST /produtos          inclui
 *   PUT  /produtos/{id}     altera
 */
@Todos
@RestController
@RequestMapping("/produtos")
@RequiredArgsConstructor
public class ProdutoResource {
    private final ProdutoService service;

    @GetMapping
    public Response listar(@RequestParam(value = "termo", required = false) String termo) {
        return ResponseFactory.ok(service.listar(termo));
    }

    @GetMapping("/{id}")
    public Response detalhe(@PathVariable Integer id) {
        return ResponseFactory.ok(service.detalhe(id));
    }

    @PostMapping
    public Response incluir(@RequestBody ProdutoRequest requisicao) {
        return ResponseFactory.ok(service.resposta(service.salvar(null, requisicao)), "Produto incluído");
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody ProdutoRequest requisicao) {
        return ResponseFactory.ok(service.resposta(service.salvar(id, requisicao)), "Produto alterado");
    }
}
