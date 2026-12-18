package simplespdv.app.operacoes.operacao;

import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// Ações sobre a operação já gravada (qualquer tipo)
@RestController
@RequestMapping("/operacoes")
@RequiredArgsConstructor
public class OperacaoResource {
    private final CancelamentoService cancelamentoService;
    private final OperacaoConsultaService consultaService;

    // a operação com itens e pagamentos (ex.: o detalhe da venda ou da entrada)
    @GetMapping("/{id}")
    public Response buscar(@PathVariable Integer id) {
        return ResponseFactory.ok(consultaService.buscar(id), "Operação localizada");
    }

    // body: { "observacao": "..." } (vazio = sem observação)
    @PatchMapping("/{id}/observacao")
    public Response alterarObservacao(@PathVariable Integer id, @RequestBody Map<String, String> corpo) {
        return ResponseFactory.ok(consultaService.alterarObservacao(id, corpo.get("observacao")), "Observação gravada");
    }

    // status L e os pagamentos a prazo em aberto cancelados; com pagamento recebido, recusa (estorno antes)
    @PatchMapping("/{id}/cancelamento")
    public Response cancelar(@PathVariable Integer id) {
        return ResponseFactory.ok(cancelamentoService.cancelar(id), "Operação cancelada com sucesso");
    }
}
