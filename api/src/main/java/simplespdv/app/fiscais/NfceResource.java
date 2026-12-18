package simplespdv.app.fiscais;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

import java.util.Map;

/**
 * NFC-e da venda (pelo izapay-nfe), para o PDV do operador:
 *   POST /operacoes/{id}/nfce            emite ({cpfCnpj} opcional); a mesma venda devolve a nota que já existe
 *   GET  /operacoes/{id}/nfce            a nota guardada na venda
 *   POST /operacoes/{id}/nfce/consulta   a situação na SEFAZ
 *   GET  /operacoes/{id}/nfce/xml        o XML autorizado (o cupom é montado a partir dele)
 */
@Todos
@RestController
@RequestMapping("/operacoes/{id}/nfce")
@RequiredArgsConstructor
public class NfceResource {
    private final NfceService service;

    @PostMapping
    public Response emitir(@PathVariable Integer id, @RequestBody(required = false) Map<String, String> requisicao) {
        NotaFiscal nota = service.emitir(id, requisicao == null ? null : requisicao.get("cpfCnpj"));
        String mensagem = switch (nota.getStatus() == null ? "" : nota.getStatus()) {
            case "AU" -> "NFC-e nº " + nota.getNumero() + " autorizada";
            case "DN" -> "NFC-e denegada: " + nota.getMotivo();
            case "PE" -> "NFC-e pendente: " + nota.getMotivo();
            default -> "NFC-e não autorizada: " + nota.getMotivo();
        };
        return ResponseFactory.ok(nota, mensagem);
    }

    @GetMapping
    public Response buscar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.buscar(id));
    }

    @PostMapping("/consulta")
    public Response consultar(@PathVariable Integer id) {
        return ResponseFactory.ok(service.consultar(id));
    }

    @GetMapping("/xml")
    public ResponseEntity<byte[]> xml(@PathVariable Integer id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_XML)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("nfce-" + id + ".xml").build().toString())
                .body(service.xml(id));
    }
}
