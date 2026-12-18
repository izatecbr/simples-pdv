package simplespdv.app.operacoes.aquisicao;

import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Compra do fornecedor (com pagamento) e entrada no estoque (sem financeiro)
@RestController
@RequestMapping("/aquisicoes")
@RequiredArgsConstructor
public class AquisicaoResource {
    private final AquisicaoService service;

    @PostMapping("/compras")
    public ResponseEntity<Response> comprar(@RequestBody CompraRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.comprar(requisicao), "Compra lançada com sucesso"));
    }

    // as entradas avulsas (operação E), as mais recentes primeiro
    @GetMapping("/entradas")
    public Response entradas(Pageable pageable) {
        return ResponseFactory.ok(service.entradas(pageable));
    }

    @PostMapping("/entradas")
    public ResponseEntity<Response> entrada(@RequestBody EntradaRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.entrada(requisicao), "Entrada lançada com sucesso"));
    }
}
