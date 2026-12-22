package simplespdv.app.desempenho;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

import java.time.LocalDate;

/**
 * Comercialização › Desempenho (só o administrador). Cada aba da tela chama a sua consulta quando é aberta:
 *   GET /desempenho/vendas?ano=       os 12 meses do ano (ausente = o atual)
 *   GET /desempenho/ranking?de=&ate=  os produtos no intervalo de períodos (AAMM, ex.: 2612), com a curva ABC
 *   GET /desempenho/matriz?ano=       produto x mês do ano
 *   GET /desempenho/metas?periodo=    cada produto contra a meta do mês (AAMM)
 *   GET /desempenho/atendentes/mes?periodo=  cada atendente no mês (AAMM), com a meta e a projeção
 *   GET /desempenho/atendentes/ano?ano=      atendente x mês do ano
 *   GET /desempenho/horarios?tipo=&dia=      as vendas por hora no DIA, na SEMANA (segunda a domingo) ou no MES do dia informado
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

    @GetMapping("/metas")
    public Response metas(@RequestParam("periodo") int periodo) {
        return ResponseFactory.ok(service.metas(periodo));
    }

    @GetMapping("/atendentes/mes")
    public Response atendentesMes(@RequestParam("periodo") int periodo) {
        return ResponseFactory.ok(service.atendentesMes(periodo));
    }

    @GetMapping("/atendentes/ano")
    public Response atendentesAno(@RequestParam(value = "ano", required = false) Integer ano) {
        return ResponseFactory.ok(service.atendentesAno(ano));
    }

    @GetMapping("/horarios")
    public Response horarios(@RequestParam("tipo") DesempenhoService.Intervalo tipo, @RequestParam("dia") LocalDate dia) {
        return ResponseFactory.ok(service.horarios(tipo, dia));
    }

    @GetMapping("/estoque")
    public Response estoque() {
        return ResponseFactory.ok(service.estoque());
    }
}
