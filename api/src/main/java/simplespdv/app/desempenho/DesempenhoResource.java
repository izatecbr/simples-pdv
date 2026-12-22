package simplespdv.app.desempenho;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

/**
 * Comercialização › Desempenho (só o administrador). Cada aba da tela chama a sua consulta quando é aberta:
 *   GET /desempenho/vendas?ano=       os 12 meses do ano (ausente = o atual)
 *   GET /desempenho/ranking?de=&ate=  os produtos no intervalo de períodos (AAMM, ex.: 2612), com a curva ABC
 *   GET /desempenho/matriz?ano=       produto x mês do ano
 *   GET /desempenho/estoque           a loja, o depósito e quantos dias duram
 */
@RestController
@RequestMapping("/desempenho")
@RequiredArgsConstructor
public class DesempenhoResource {
    private final DesempenhoService service;

    @GetMapping("/vendas")
    public Response vendas(@RequestParam(value = "ano", required = false) Integer ano) {
        return ResponseFactory.ok(service.vendas(ano));
    }

    @GetMapping("/ranking")
    public Response ranking(@RequestParam("de") int de, @RequestParam("ate") int ate) {
        return ResponseFactory.ok(service.ranking(de, ate));
    }

    @GetMapping("/matriz")
    public Response matriz(@RequestParam(value = "ano", required = false) Integer ano) {
        return ResponseFactory.ok(service.matriz(ano));
    }

    @GetMapping("/estoque")
    public Response estoque() {
        return ResponseFactory.ok(service.estoque());
    }
}
