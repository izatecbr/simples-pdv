package simplespdv.app.cadastros.produto.lote;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

// Lotes e validades (opcionais): lista, inclusão (lançado não se altera nem se exclui) e o "Atualizar saldos", que
// confere os lotes com o estoque atual
@RestController
@RequestMapping("/produtos/lotes")
@RequiredArgsConstructor
public class ProdutoLoteResource {
    private final ProdutoLoteService service;

    // todos=true: também os de saldo zero
    @GetMapping
    public Response listar(@RequestParam(value = "todos", defaultValue = "false") boolean todos) {
        return ResponseFactory.ok(service.listar(todos));
    }

    // body: { "produto": 1, "validade": "2027-01-20", "quantidade": 12, "codigo": "L123", "fabricacao": null, "observacao": "" }
    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody LoteRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.incluir(requisicao), "Lote incluído"));
    }

    @GetMapping("/atualizacao")
    public Response ultimaAtualizacao() {
        return ResponseFactory.ok(service.ultimaAtualizacao());
    }

    @PostMapping("/atualizacao")
    public Response atualizarSaldos() {
        return ResponseFactory.ok(service.atualizarSaldos(), "Saldos dos lotes atualizados");
    }
}
