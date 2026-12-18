package simplespdv.app.operacoes.performance;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

// Performance (só o administrador), em três óticas: Vendas, Produtos e Atendentes. Cada painel da tela chama a sua consulta, quando
// é aberto. Períodos em AAMM (ex.: 2612); ano com 4 dígitos (ex.: 2026)
@RestController
@RequestMapping("/performance")
@RequiredArgsConstructor
public class PerformanceResource {
    private final PerformanceService service;

    // os 12 meses do ano (ausente = o atual) e o melhor mês
    @GetMapping("/vendas-mensais")
    public Response vendasMensais(@RequestParam(value = "ano", required = false) Integer ano) {
        return ResponseFactory.ok(service.vendasMensais(ano));
    }

    // o ranking dos produtos no intervalo de períodos, com a curva ABC
    @GetMapping("/produtos/ranking")
    public Response ranking(@RequestParam("de") int de, @RequestParam("ate") int ate) {
        return ResponseFactory.ok(service.ranking(de, ate));
    }

    // a matriz Produto x mês do ano (ausente = o atual)
    @GetMapping("/produtos/matriz")
    public Response matriz(@RequestParam(value = "ano", required = false) Integer ano) {
        return ResponseFactory.ok(service.matriz(ano));
    }

    // periodo = AAMM; ausente = o mês atual
    @GetMapping("/produtos/metas")
    public Response metas(@RequestParam(value = "periodo", required = false) Integer periodo) {
        return ResponseFactory.ok(service.metas(periodo));
    }

    // os atendentes no mês: periodo = AAMM; ausente = o mês atual
    @GetMapping("/atendentes/mes")
    public Response atendentesMes(@RequestParam(value = "periodo", required = false) Integer periodo) {
        return ResponseFactory.ok(service.atendentesMes(periodo));
    }

    // a matriz Atendente x mês do ano (ausente = o atual)
    @GetMapping("/atendentes/ano")
    public Response atendentesAno(@RequestParam(value = "ano", required = false) Integer ano) {
        return ResponseFactory.ok(service.atendentesAno(ano));
    }

    @GetMapping("/produtos/estoque")
    public Response estoque() {
        return ResponseFactory.ok(service.estoque());
    }
}
