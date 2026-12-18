package simplespdv.app.operacoes.pagamento;

import simplespdv.infra.security.Todos;
import simplespdv.app.operacoes.operacao.OperacaoMovimento;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

// Financeiro: os pagamentos (recebimentos e pagamentos, previstos e realizados) e os totais por meio. A baixa do que
// está a prazo vem na próxima etapa
@RestController
@RequiredArgsConstructor
public class PagamentoResource {
    private final PagamentoService service;

    // Financeiro: movimento R = recebimentos | D = pagamentos; previsto = a prazo pelo vencimento | realizado = pagos
    @Todos
    @GetMapping("/pagamentos")
    public Response listar(@RequestParam(value = "movimento", defaultValue = "R") OperacaoMovimento movimento,
                           @RequestParam(value = "previsto", defaultValue = "true") boolean previsto,
                           @RequestParam(value = "todos", defaultValue = "false") boolean todos,
                           @RequestParam(value = "localiza", required = false) String localiza,
                           @RequestParam(value = "de", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                           @RequestParam(value = "ate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                           Pageable pageable) {
        return ResponseFactory.ok(service.listar(todos ? null : movimento, previsto, localiza, de, ate, pageable));
    }

    @Todos
    @GetMapping("/pagamentos/totais")
    public Response totalizar(@RequestParam(value = "movimento", defaultValue = "R") OperacaoMovimento movimento,
                              @RequestParam(value = "previsto", defaultValue = "true") boolean previsto,
                              @RequestParam(value = "localiza", required = false) String localiza,
                              @RequestParam(value = "de", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                              @RequestParam(value = "ate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return ResponseFactory.ok(service.totalizar(movimento, previsto, localiza, de, ate));
    }
}
