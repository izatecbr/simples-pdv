package simplespdv.app.aquisicao;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

import java.util.Map;

/**
 * Aquisição › Notas de compra:
 *   GET  /aquisicoes                  as notas (da mais recente)
 *   GET  /aquisicoes/{id}             a nota com os itens e o vínculo de cada mercadoria (a conferência)
 *   POST /aquisicoes                  importa pela chave de acesso {chave} (situação I: o saldo ainda não mexe)
 *   POST /aquisicoes/xml              importa pelo arquivo {xml}
 *   POST /aquisicoes/{id}/conclusao   conclui a conferência: soma no saldo das mercadorias (situação C)
 *   POST /aquisicoes/{id}/vinculos    vincula as mercadorias da nota aos produtos que já existem; devolve as que não deu e o motivo
 *   PUT  /aquisicoes/{id}/lotes       o lote e a validade dos itens {itens: [{item, numero, validade}]}, em qualquer situação
 */
@Todos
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

    @PostMapping
    public Response importarChave(@RequestBody Map<String, String> requisicao) {
        return importada(service.importarChave(requisicao.get("chave")));
    }

    @PostMapping("/xml")
    public Response importarXml(@RequestBody Map<String, String> requisicao) {
        return importada(service.importarXml(requisicao.get("xml")));
    }

    private static Response importada(AquisicaoService.AquisicaoResumo nota) {
        return ResponseFactory.ok(nota, "Nota nº " + nota.numero() + " importada: confira e conclua para entrar no estoque");
    }

    @PostMapping("/{id}/vinculos")
    public Response vincularTodas(@PathVariable Integer id) {
        return ResponseFactory.ok(service.vincularTodas(id));
    }

    @PutMapping("/{id}/lotes")
    public Response lotes(@PathVariable Integer id, @RequestBody AquisicaoService.LotesRequest requisicao) {
        return ResponseFactory.ok(service.gravarLotes(id, requisicao), "Lotes gravados");
    }

    @PostMapping("/{id}/conclusao")
    public Response concluir(@PathVariable Integer id) {
        return ResponseFactory.ok(service.concluir(id), "Nota concluída: o estoque das mercadorias foi atualizado");
    }
}
