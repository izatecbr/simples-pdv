package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.app.tef.TefService;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Comercialização › Vendas. A lista é só do administrador; vender e a nota, de todos (o autoatendimento):
 *   GET  /vendas?de=&ate=     as vendas (da mais recente), com a situação da nota
 *   POST /vendas              grava a venda já paga {codigo, total, itens: [{produto, quantidade}], pagamentos: [{meio, valor, tef}], cpf, atendente} e baixa o saldo
 *   POST /vendas/{id}/nota    emite a NFC-e (ou tenta de novo). Sempre responde a venda: a situação está na nota
 *   GET  /vendas/{id}/nota/xml  o XML autorizado (o cupom é montado a partir dele)
 */
@RestController
@RequestMapping("/vendas")
@RequiredArgsConstructor
public class VendaResource {
    private final VendaService service;
    private final TefService tefService;

    @GetMapping
    public Response listar(@RequestParam(value = "de", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                           @RequestParam(value = "ate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return ResponseFactory.ok(service.listar(de, ate));
    }

    @Todos
    @PostMapping
    public Response vender(@RequestBody VendaService.VendaRequest requisicao) {
        try {
            VendaService.VendaResponse venda;
            try {
                venda = service.vender(requisicao);
            } catch (DataIntegrityViolationException e) {
                // a mesma venda chegou duas vezes ao mesmo tempo e a outra gravou: agora ela já existe e é a resposta
                venda = service.vender(requisicao);
            }
            return ResponseFactory.ok(venda, "Venda concluída");
        } catch (RuntimeException e) {
            // paga e não gravada: o cliente recebe o dinheiro de volta
            if (requisicao != null && requisicao.pagamentos() != null)
                tefService.abandonar(requisicao.pagamentos().stream().filter(Objects::nonNull).map(VendaService.Pagamento::tef).toList());
            throw e;
        } finally {
            tefService.resolverDepois();
        }
    }

    @Todos
    @PostMapping("/{id}/nota")
    public Response emitir(@PathVariable Integer id) {
        return ResponseFactory.ok(service.emitir(id));
    }

    @Todos
    @GetMapping("/{id}/nota/xml")
    public ResponseEntity<byte[]> xml(@PathVariable Integer id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(service.xml(id));
    }
}
