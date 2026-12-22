package simplespdv.app.acesso;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.BusinessMessage;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.security.Todos;
import simplespdv.infra.security.jwt.JwtManager;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Login (público: /acessos/** é liberado no WebSecurityConfig): o administrador da instalação (admin, senha em
 * simples.admin.senha, padrão "open") ou um usuário cadastrado. A sessão leva a empresa da instalação, quando cadastrada.
 *   POST /acessos/login      {usuario, senha}
 *   POST /acessos/renovacao  outra sessão no lugar da atual, ainda válida: o autoatendimento fica aberto o dia todo
 */
@Todos
@RestController
@RequiredArgsConstructor
public class AcessoResource {
    static final String LOGIN = "admin";
    private static final int HORAS_SESSAO = 10;

    private final JwtManager jwtManager;
    private final EmpresaService empresaService;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final RequisicaoInfo requisicaoInfo;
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
        String login = requisicao == null || requisicao.getUsuario() == null ? "" : requisicao.getUsuario().trim().toLowerCase(Locale.ROOT);
        String senha = requisicao == null || requisicao.getSenha() == null ? "" : requisicao.getSenha();
        if (LOGIN.equals(login)) {
            if (!senhaAdmin.equals(senha))
                throw new BusinessException(BusinessMessage.E110);
        } else if (!passwordEncoder.matches(senha, usuarioRepository.findByLogin(login).map(UsuarioEntity::getSenha).orElse("")))
            throw new BusinessException(BusinessMessage.E110);
        return ResponseFactory.ok(sessao(login), "Login realizado com sucesso");
    }

    @PostMapping("/acessos/renovacao")
    public Response renovar() {
        if (requisicaoInfo.getLogin() == null)
            throw new BusinessException(BusinessMessage.E110);
        return ResponseFactory.ok(sessao(requisicaoInfo.getLogin()));
    }

    private Sessao sessao(String login) {
        SessaoUsuario usuario = LOGIN.equals(login) ? new SessaoUsuario(0, "Administrador", true)
                : usuarioRepository.findByLogin(login).map(u -> {
                    if (u.isInativo())
                        throw new BusinessException(BusinessMessage.E109);
                    return new SessaoUsuario(u.getId(), u.getNome(), u.isAdmin());
                }).orElseThrow(() -> new BusinessException(BusinessMessage.E110));
        SessaoEmpresa empresa = empresaService.buscar()
                .map(e -> new SessaoEmpresa(e.getId(), e.getFantasia() != null ? e.getFantasia() : e.getRazao(), e.getCnpj()))
                .orElse(new SessaoEmpresa(null, "Empresa não cadastrada", null));
        Map<String, Object> claims = new HashMap<>();
        claims.put("usuario", usuario.id());
        claims.put("admin", usuario.admin());
        if (empresa.id() != null) {
            claims.put("empresa", empresa.id());
            claims.put("empresas", List.of(empresa.id()));
        }
        LocalDateTime expira = LocalDateTime.now().plusHours(HORAS_SESSAO);
        String token = jwtManager.validar(login, expira, claims, List.of(usuario.admin() ? "ADMIN" : "USER"));
        return new Sessao(token, expira, usuario, empresa, List.of(empresa));
    }
}
