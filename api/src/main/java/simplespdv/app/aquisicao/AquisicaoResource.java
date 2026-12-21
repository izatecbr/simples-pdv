package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

import java.util.Map;

/**
 * Aquisição › Notas de compra:
 *   GET  /aquisicoes                  as notas (da mais recente)
 *   GET  /aquisicoes/{id}             a nota com os itens e o vínculo de cada mercadoria (a conferência)
 *   POST /aquisicoes/xml              importa o XML {xml} (situação I: o saldo ainda não mexe)
 *   POST /aquisicoes/{id}/conclusao   conclui a conferência: soma no saldo das mercadorias (situação C)
 */
@RestController
@RequestMapping("/aquisicoes")
@RequiredArgsConstructor
public class AquisicaoResource {
    private final AquisicaoService service;

    @GetMapping
    public Response listar() {
        return ResponseFactory.ok(service.listar());
    }

    @GetMapping("/{id}")
    public Response detalhe(@PathVariable Integer id) {
        return ResponseFactory.ok(service.detalhe(id));
    }

    @PostMapping("/xml")
    public Response importar(@RequestBody Map<String, String> requisicao) {
        AquisicaoService.AquisicaoResumo nota = service.importarXml(requisicao == null ? null : requisicao.get("xml"));
        return ResponseFactory.ok(nota, "Nota nº " + nota.numero() + " importada: confira e conclua para entrar no estoque");
    }

    @PostMapping("/{id}/conclusao")
    public Response concluir(@PathVariable Integer id) {
        return ResponseFactory.ok(service.concluir(id), "Nota concluída: o estoque das mercadorias foi atualizado");
    }
}
