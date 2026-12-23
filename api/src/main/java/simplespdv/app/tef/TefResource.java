package simplespdv.app.tef;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

/**
 * A maquininha. Pagar e acompanhar são de todos (o autoatendimento); o resto é do administrador (tela Maquininha):
 *   POST /tef                       começa o pagamento {meio, valor}: responde na hora, com o id
 *   GET  /tef/{id}                  a situação dele
 *   GET  /tef                       as últimas operações
 *   POST /tef/avulsas               cobrança sem venda {meio, valor, parcelas, rede, segurar}
 *   POST /tef/administrativas       abre o menu do PayGo
 *   POST /tef/{id}/cancelamento     cancela uma avulsa confirmada
 *   POST /tef/{id}/confirmacao | desfazimento   decide a que ficou segurada
 */
@RestController
@RequestMapping("/tef")
@RequiredArgsConstructor
public class TefResource {
    private final TefService service;

    public record PagamentoRequest(String meio, Double valor) {
    }

    @Todos
    @PostMapping
    public Response pagar(@RequestBody PagamentoRequest d) {
        return ResponseFactory.ok(service.pagar(d.meio(), d.valor()));
    }

    @Todos
    @GetMapping("/{id}")
    public Response situacao(@PathVariable Integer id) {
        return ResponseFactory.ok(service.situacao(id));
    }

    @GetMapping
    public Response painel() {
        return ResponseFactory.ok(service.painel());
    }

    @PostMapping("/avulsas")
    public Response avulsa(@RequestBody TefService.AvulsaRequest d) {
        return ResponseFactory.ok(service.avulsa(d));
    }

    @PostMapping("/administrativas")
    public Response administrativa() {
        return ResponseFactory.ok(service.administrativa());
    }

    @PostMapping("/{id}/cancelamento")
    public Response cancelar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.cancelar(id));
    }

    @PostMapping("/{id}/confirmacao")
    public Response confirmar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.decidir(id, true));
    }

    @PostMapping("/{id}/desfazimento")
    public Response desfazer(@PathVariable Integer id) {
        return ResponseFactory.ok(service.decidir(id, false));
    }
}
