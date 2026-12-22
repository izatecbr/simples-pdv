package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

import java.time.LocalDate;

/**
 * Comercialização › Vendas:
 *   GET  /vendas?de=&ate=     as vendas (da mais recente), com a situação da nota
 *   POST /vendas              grava a venda já paga {codigo, meio, total, itens: [{produto, quantidade}]} e baixa o saldo
 *   POST /vendas/{id}/nota    emite a NFC-e (ou tenta de novo). Sempre responde a venda: a situação está na nota
 */
@RestController
@RequestMapping("/vendas")
@RequiredArgsConstructor
public class VendaResource {
    private final VendaService service;

    @GetMapping
    public Response listar(@RequestParam(value = "de", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                           @RequestParam(value = "ate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return ResponseFactory.ok(service.listar(de, ate));
    }

    @PostMapping
    public Response vender(@RequestBody VendaService.VendaRequest requisicao) {
        return ResponseFactory.ok(service.vender(requisicao), "Venda concluída");
    }

    @PostMapping("/{id}/nota")
    public Response emitir(@PathVariable Integer id) {
        return ResponseFactory.ok(service.emitir(id));
    }
}
