package simplespdv.app.acessos;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;

// Configurações › Usuários (só admin) e a troca da própria senha (todos)
@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioResource {
    private final UsuarioService service;

    @GetMapping
    public Response listar() {
        return ResponseFactory.ok(service.listar());
    }

    // a escolha do atendente no PDV (todos)
    @Todos
    @GetMapping("/atendentes")
    public Response atendentes() {
        return ResponseFactory.ok(service.atendentes());
    }

    @PostMapping
    public ResponseEntity<Response> incluir(@RequestBody UsuarioRequest requisicao) {
        return ResponseEntity.status(201).body(ResponseFactory.create(service.incluir(requisicao), "Usuário incluído com sucesso"));
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody UsuarioRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Usuário alterado com sucesso");
    }

    @PatchMapping("/{id}/senha")
    public Response redefinirSenha(@PathVariable Integer id, @RequestBody SenhaRequest requisicao) {
        return ResponseFactory.ok(service.redefinirSenha(id, requisicao), "Senha redefinida com sucesso");
    }

    @Todos
    @PatchMapping("/senha")
    public Response trocarMinhaSenha(@RequestBody SenhaRequest requisicao) {
        return ResponseFactory.ok(service.trocarMinhaSenha(requisicao), "Senha alterada com sucesso");
    }
}
