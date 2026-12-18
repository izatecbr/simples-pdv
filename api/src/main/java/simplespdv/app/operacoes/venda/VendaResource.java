package simplespdv.app.operacoes.venda;

import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// Venda do PDV: itens e pagamentos em vários meios, numa operação concluída (a consulta é pelas Movimentações)
@RestController
@RequestMapping("/vendas")
@RequiredArgsConstructor
public class VendaResource {
    private final VendaService service;

    @Todos
    @PostMapping
    public ResponseEntity<Response> concluir(@RequestBody VendaRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.concluir(requisicao), "Venda concluída com sucesso"));
    }
}
