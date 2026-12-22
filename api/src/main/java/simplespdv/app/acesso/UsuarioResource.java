package simplespdv.app.acesso;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

/**
 * Sistema › Empresa › Usuários (só o administrador):
 *   GET   /usuarios             a lista
 *   POST  /usuarios             inclui {login, nome, senha, admin}
 *   PUT   /usuarios/{id}        altera {nome, admin, inativo}
 *   PATCH /usuarios/{id}/senha  define a senha {nova}
 */
@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioResource {
    private final UsuarioService service;

    @GetMapping
    public Response listar() {
        return ResponseFactory.ok(service.listar());
    }

    @PostMapping
    public Response incluir(@RequestBody UsuarioService.UsuarioRequest requisicao) {
        return ResponseFactory.ok(service.incluir(requisicao), "Usuário incluído");
    }

    @PutMapping("/{id}")
    public Response alterar(@PathVariable Integer id, @RequestBody UsuarioService.UsuarioRequest requisicao) {
        return ResponseFactory.ok(service.alterar(id, requisicao), "Usuário alterado");
    }

    @PatchMapping("/{id}/senha")
    public Response definirSenha(@PathVariable Integer id, @RequestBody UsuarioService.SenhaRequest requisicao) {
        service.definirSenha(id, requisicao);
        return ResponseFactory.ok(id, "Senha definida");
    }
}
