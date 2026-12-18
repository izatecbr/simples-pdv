package simplespdv.app.operacoes.lancamento;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.app.operacoes.operacao.OperacaoTipo;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

// Lançamentos no caixa (Movimentações › Receber e Pagar), já baixados na hora. Só o administrador
@RestController
@RequestMapping("/lancamentos")
@RequiredArgsConstructor
public class LancamentoResource {
    private final LancamentoService service;

    // body: { "descricao": "Troco inicial", "valor": 100, "meio": "R", "nominal": { "id": 1 }, "observacao": "" }
    @PostMapping("/receitas")
    public ResponseEntity<Response> receber(@RequestBody LancamentoRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.lancar(OperacaoTipo.R, requisicao), "Recebimento lançado"));
    }

    // body: como o da receita; nominal = fornecedor (opcional)
    @PostMapping("/despesas")
    public ResponseEntity<Response> pagar(@RequestBody LancamentoRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.lancar(OperacaoTipo.D, requisicao), "Pagamento lançado"));
    }
}
