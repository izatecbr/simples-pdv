package simplespdv.app.acessos;

import simplespdv.infra.security.Todos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// login: público (/acessos/** é liberado no WebSecurityConfig)
@Todos
@RestController
@RequiredArgsConstructor
@Tag(name = "Acessos", description = "Login")
public class AcessoWebservice {
    private final AcessoService service;

    @PostMapping("/acessos/login")
    @Operation(summary = "Login: devolve o token, o usuário e a loja")
    public Response login(@RequestBody LoginRequest request) {
        return ResponseFactory.ok(service.login(request), "Login realizado com sucesso");
    }
}
