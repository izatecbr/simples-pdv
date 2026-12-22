package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

/**
 * Comercialização › Produtos › Repor estoque:
 *   GET  /produtos/{id}/reposicao   as compras com saldo no depósito: a que vence antes primeiro, depois as sem validade, da mais antiga
 *   POST /produtos/{id}/reposicao   transfere {itens: [{item, quantidade}]} (na unidade da mercadoria)
 */
@Todos
@RestController
@RequestMapping("/produtos/{id}/reposicao")
@RequiredArgsConstructor
public class ReposicaoResource {
    private final ReposicaoService service;

    @GetMapping
    public Response consultar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.consultar(id));
    }

    @PostMapping
    public Response repor(@PathVariable Integer id, @RequestBody ReposicaoService.ReposicaoRequest requisicao) {
        return ResponseFactory.ok(service.repor(id, requisicao), "Estoque reposto");
    }
}
