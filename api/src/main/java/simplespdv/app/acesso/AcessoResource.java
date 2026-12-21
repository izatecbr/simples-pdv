package simplespdv.app.acesso;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.BusinessMessage;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.Todos;
import simplespdv.infra.security.jwt.JwtManager;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Login (público: /acessos/** é liberado no WebSecurityConfig). Nesta fase do núcleo novo, sem tabela de usuários: um
 * administrador fixo (simples.admin.senha, padrão "open"). A sessão leva a empresa da instalação, quando cadastrada
 */
@Todos
@RestController
@RequiredArgsConstructor
public class AcessoResource {
    private static final String LOGIN = "admin";
    private static final int HORAS_SESSAO = 10;

    private final JwtManager jwtManager;
    private final EmpresaService empresaService;
    @Value("${simples.admin.senha:open}")
    private String senhaAdmin;

    @Data
    public static class LoginRequest {
        private String usuario;
        private String senha;
    }

    public record SessaoUsuario(Integer id, String nome, boolean admin) {
    }

    public record SessaoEmpresa(Integer id, String nome, String cnpj) {
    }

    public record Sessao(String token, LocalDateTime dataHoraExpiracao, SessaoUsuario usuario, SessaoEmpresa empresa,
                         List<SessaoEmpresa> empresas) {
    }

    @PostMapping("/acessos/login")
    public Response login(@RequestBody LoginRequest requisicao) {
        if (requisicao == null || !LOGIN.equalsIgnoreCase(texto(requisicao.getUsuario())) || !senhaAdmin.equals(requisicao.getSenha()))
            throw new BusinessException(BusinessMessage.E110);
        SessaoEmpresa empresa = empresaService.buscar()
                .map(e -> new SessaoEmpresa(e.getId(), e.getFantasia() != null ? e.getFantasia() : e.getRazao(), e.getCnpj()))
                .orElse(new SessaoEmpresa(null, "Empresa não cadastrada", null));
        Map<String, Object> claims = new HashMap<>();
        claims.put("usuario", 0);
        claims.put("admin", true);
        if (empresa.id() != null) {
            claims.put("empresa", empresa.id());
            claims.put("empresas", List.of(empresa.id()));
        }
        LocalDateTime expira = LocalDateTime.now().plusHours(HORAS_SESSAO);
        String token = jwtManager.validar(LOGIN, expira, claims, List.of("ADMIN"));
        return ResponseFactory.ok(new Sessao(token, expira, new SessaoUsuario(0, "Administrador", true), empresa, List.of(empresa)),
                "Login realizado com sucesso");
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
