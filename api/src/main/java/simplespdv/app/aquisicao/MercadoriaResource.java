package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

/**
 * Aquisição › Mercadorias:
 *   GET    /mercadorias?termo=&semVinculo=   a lista (nome, código, código de barras ou fornecedor)
 *   PUT    /mercadorias/{id}/conversao       vincula a um produto {produto, fator}
 *   DELETE /mercadorias/{id}/conversao       desfaz o vínculo
 *   POST   /mercadorias/{id}/produto         cria o produto a partir dela e vincula {nome, preco, fator}
 */
@RestController
@RequestMapping("/mercadorias")
@RequiredArgsConstructor
public class MercadoriaResource {
    private final MercadoriaService service;

    @GetMapping
    public Response listar(@RequestParam(value = "termo", required = false) String termo,
                           @RequestParam(value = "semVinculo", defaultValue = "false") boolean semVinculo) {
        return ResponseFactory.ok(service.listar(termo, semVinculo));
    }

    @PutMapping("/{id}/conversao")
    public Response vincular(@PathVariable Integer id, @RequestBody MercadoriaService.ConversaoRequest requisicao) {
        return ResponseFactory.ok(service.vincular(id, requisicao), "Mercadoria vinculada ao produto");
    }

    @DeleteMapping("/{id}/conversao")
    public Response desvincular(@PathVariable Integer id) {
        return ResponseFactory.ok(service.desvincular(id), "Vínculo desfeito");
    }

    @PostMapping("/{id}/produto")
    public Response criarProduto(@PathVariable Integer id, @RequestBody MercadoriaService.NovoProdutoRequest requisicao) {
        return ResponseFactory.ok(service.criarProduto(id, requisicao), "Produto criado e vinculado");
    }
}
