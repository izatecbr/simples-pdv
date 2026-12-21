package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

// os produtos, para o vínculo da mercadoria (busca por nome ou código de barras)
@RestController
@RequestMapping("/produtos")
@RequiredArgsConstructor
public class ProdutoResource {
    private final ProdutoRepository repository;
    private final EmpresaService empresaService;

    @GetMapping
    public Response buscar(@RequestParam(value = "termo", required = false) String termo) {
        String t = termo == null ? "" : termo.trim();
        return ResponseFactory.ok(repository.buscar(empresaService.atual().getId(), t).stream().limit(30).toList());
    }
}
