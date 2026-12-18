package simplespdv.app.acessos;

import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.BusinessMessage;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.security.jwt.JwtManager;
import simplespdv.infra.util.Validacoes;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// login: usuário e senha (bcrypt) -> token JWT com o usuário, a loja e se é admin
@Service
@RequiredArgsConstructor
public class AcessoService {
    private static final int HORAS_SESSAO = 10;

    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtManager jwtManager;

    @Transactional(readOnly = true)
    public SessaoResponse login(LoginRequest request) {
        if (request == null || !Validacoes.requerido(request.getUsuario()))
            throw new BusinessException(BusinessMessage.E101, "usuario");
        if (!Validacoes.requerido(request.getSenha()))
            throw new BusinessException(BusinessMessage.E101, "senha");

        // login inexistente responde como senha errada: não revela quais logins existem
        UsuarioEntity usuario = usuarioRepository.findByLogin(request.getUsuario().trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new BusinessException(BusinessMessage.E110));
        if (!passwordEncoder.matches(request.getSenha(), usuario.getSenha()))
            throw new BusinessException(BusinessMessage.E110);
        if (usuario.isInativo())
            throw new RegistroIncompativelException("Usuário inativo: fale com o administrador");
        return sessao(usuario);
    }

    private SessaoResponse sessao(UsuarioEntity usuario) {
        EmpresaEntity loja = empresaRepository.findById(usuario.getEmpresa())
                .orElseThrow(() -> new RegistroIncompativelException("Usuário sem loja: confira o cadastro"));
        SessaoEmpresaResponse empresa = new SessaoEmpresaResponse(loja.getId(), loja.getFantasia(), loja.getCpfCnpj());

        Map<String, Object> claims = new HashMap<>();
        claims.put("usuario", usuario.getId());
        claims.put("empresa", loja.getId());
        claims.put("empresas", List.of(loja.getId()));
        claims.put("admin", usuario.isAdmin());
        LocalDateTime expira = LocalDateTime.now().plusHours(HORAS_SESSAO);
        String token = jwtManager.validar(usuario.getLogin(), expira, claims, List.of("ADMIN"));

        SessaoUsuarioResponse sessaoUsuario = new SessaoUsuarioResponse();
        sessaoUsuario.setId(usuario.getId());
        sessaoUsuario.setNome(usuario.getNome());
        sessaoUsuario.setAdmin(usuario.isAdmin());
        SessaoResponse sessao = new SessaoResponse();
        sessao.setToken(token);
        sessao.setDataHoraExpiracao(expira);
        sessao.setUsuario(sessaoUsuario);
        sessao.setEmpresa(empresa);
        sessao.setEmpresas(List.of(empresa));
        return sessao;
    }
}
