package simplespdv.app.operacoes.movimentacao;

import simplespdv.infra.security.Todos;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

// Financeiro › Movimentações: as operações do período
@RestController
@RequiredArgsConstructor
public class MovimentacaoResource {
    private final MovimentacaoService service;

    @Todos
    @GetMapping("/movimentacoes")
    public Response listar(@RequestParam(value = "de", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                           @RequestParam(value = "ate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                           Pageable pageable) {
        return ResponseFactory.ok(service.listar(de, ate, pageable));
    }

}
