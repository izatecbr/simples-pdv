package simplespdv.app.cadastros.produto.conversao;

import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// Conversões entre produtos (cadastro) e a transferência interna de estoque por elas, com o histórico
@RestController
@RequestMapping("/produtos/conversoes")
@RequiredArgsConstructor
public class ProdutoConversaoResource {
    private final ProdutoConversaoService service;

    @GetMapping
    public Response listar() {
        return ResponseFactory.ok(service.listar());
    }

    // body: { "origem": 1, "destino": 2, "fator": 10 }
    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody ConversaoRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.incluir(requisicao), "Conversão incluída"));
    }

    // body: { "fator": 10 } (origem e destino não mudam)
    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody ConversaoRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Conversão alterada");
    }

    @DeleteMapping("/{id}")
    public Response inativar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.inativar(id), "Conversão inativada");
    }

    // body: { "quantidade": 1, "observacao": "fardo aberto" } (na unidade da origem)
    @PostMapping("/{id}/transferencias")
    public ResponseEntity<Response> transferir(@PathVariable Integer id, @RequestBody TransferenciaRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.transferir(id, requisicao), "Transferência feita"));
    }

    // histórico de todas as transferências da empresa, da mais recente
    @GetMapping("/transferencias")
    public Response historico(Pageable pageable) {
        return ResponseFactory.ok(service.historico(pageable));
    }
}
