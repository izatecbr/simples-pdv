package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

/**
 * Aquisição › Mercadorias:
 *   GET    /mercadorias?termo=&semVinculo=   a lista (descrição, código, código de barras ou fornecedor)
 *   GET    /mercadorias/{id}/vinculo         o que o modal mostra: o produto que já existe ou o novo preenchido, e o fator
 *   PUT    /mercadorias/{id}/vinculo         vincula {produto, fator} (já existe) ou {novo, fator} (cria e vincula)
 *   DELETE /mercadorias/{id}/vinculo         desfaz o vínculo (o produto continua)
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

    // o vínculo faz parte da conferência da nota: todos
    @Todos
    @GetMapping("/{id}/vinculo")
    public Response proposta(@PathVariable Integer id) {
        return ResponseFactory.ok(service.proposta(id));
    }

    @Todos
    @PutMapping("/{id}/vinculo")
    public Response vincular(@PathVariable Integer id, @RequestBody MercadoriaService.VinculoRequest requisicao) {
        return ResponseFactory.ok(service.vincular(id, requisicao), "Mercadoria vinculada ao produto");
    }

    @DeleteMapping("/{id}/vinculo")
    public Response desvincular(@PathVariable Integer id) {
        return ResponseFactory.ok(service.desvincular(id), "Vínculo desfeito");
    }
}
