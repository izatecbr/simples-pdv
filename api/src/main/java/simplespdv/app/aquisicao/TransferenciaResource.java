package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

import java.time.LocalDate;

/**
 * Aquisição › Transferências (o histórico do Repor estoque), da mais recente:
 *   GET /transferencias?de=&ate=&produto=   os três opcionais: um intervalo (de todos), um produto (desde sempre) ou os dois
 */
@Todos
@RestController
@RequestMapping("/transferencias")
@RequiredArgsConstructor
public class TransferenciaResource {
    private final ReposicaoService service;

    @GetMapping
    public Response listar(@RequestParam(value = "de", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                           @RequestParam(value = "ate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                           @RequestParam(value = "produto", required = false) Integer produto) {
        return ResponseFactory.ok(service.historico(de, ate, produto));
    }
}
