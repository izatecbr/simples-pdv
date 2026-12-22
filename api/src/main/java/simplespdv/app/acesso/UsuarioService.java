package simplespdv.app.acesso;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Os usuários da loja, cadastrados pelo administrador: login único, senha com pelo menos 4 caracteres e ninguém se inativa nem
 * tira o próprio admin. O administrador da instalação (admin) não fica na tabela: a loja nunca fica trancada para fora
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {
    private static final int SENHA_MINIMO = 4;

    private final UsuarioRepository repository;
    private final EmpresaService empresaService;
    private final RequisicaoInfo requisicaoInfo;
    private final PasswordEncoder passwordEncoder;

    // senha: só na inclusão (depois, pela rota da senha). admin e inativo ausentes = não
    public record UsuarioRequest(String login, String nome, String senha, Boolean admin, Boolean inativo) {
    }

    public record SenhaRequest(String nova) {
    }

    public record UsuarioResponse(Integer id, String login, String nome, boolean admin, boolean inativo) {
    }

    public List<UsuarioResponse> listar() {
        return repository.findByEmpresaOrderByNome(empresaService.atual().getId()).stream().map(UsuarioService::resposta).toList();
    }

    @Transactional
    public UsuarioResponse incluir(UsuarioRequest dados) {
        String login = dados.login() == null ? "" : dados.login().trim().toLowerCase(Locale.ROOT);
        if (!login.matches("[a-z0-9._@+-]{3,70}"))
            throw new RegistroIncompativelException("Login: de 3 a 70 letras minúsculas, números, ponto, hífen, sublinhado ou @ (sem espaço)");
        if (AcessoResource.LOGIN.equals(login) || repository.findByLogin(login).isPresent())
            throw new RegistroIncompativelException("Já existe um usuário com o login " + login);
        UsuarioEntity u = new UsuarioEntity();
        u.setLogin(login);
        u.setEmpresa(empresaService.atual().getId());
        preencher(u, dados);
        u.setSenha(hash(dados.senha()));
        repository.save(u);
        log.info("Usuário {} incluído por {}", login, requisicaoInfo.getLogin());
        return resposta(u);
    }

    @Transactional
    public UsuarioResponse alterar(Integer id, UsuarioRequest dados) {
        UsuarioEntity u = buscar(id);
        if (u.getId().equals(requisicaoInfo.getUsuario()) && (sim(dados.inativo()) || !sim(dados.admin())))
            throw new RegistroIncompativelException("Você não pode inativar nem tirar o próprio acesso de administrador");
        preencher(u, dados);
        repository.save(u);
        log.info("Usuário {} alterado por {}", u.getLogin(), requisicaoInfo.getLogin());
        return resposta(u);
    }

    @Transactional
    public void definirSenha(Integer id, SenhaRequest dados) {
        UsuarioEntity u = buscar(id);
        u.setSenha(hash(dados == null ? null : dados.nova()));
        repository.save(u);
        log.info("Senha de {} definida por {}", u.getLogin(), requisicaoInfo.getLogin());
    }

    private UsuarioEntity buscar(Integer id) {
        Integer empresa = empresaService.atual().getId();
        return repository.findById(id == null ? 0 : id)
                .filter(u -> Objects.equals(u.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Usuário", id));
    }

    private static void preencher(UsuarioEntity u, UsuarioRequest dados) {
        if (dados.nome() == null || dados.nome().isBlank())
            throw new RegistroIncompativelException("Informe o nome");
        u.setNome(Textos.ajusta(dados.nome().trim(), 70));
        u.setAdmin(sim(dados.admin()));
        u.setInativo(sim(dados.inativo()));
    }

    private String hash(String senha) {
        if (senha == null || senha.length() < SENHA_MINIMO)
            throw new RegistroIncompativelException("A senha precisa ter pelo menos " + SENHA_MINIMO + " caracteres");
        // o limite do bcrypt
        if (senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new RegistroIncompativelException("A senha é longa demais");
        return passwordEncoder.encode(senha);
    }

    private static boolean sim(Boolean valor) {
        return Boolean.TRUE.equals(valor);
    }

    private static UsuarioResponse resposta(UsuarioEntity u) {
        return new UsuarioResponse(u.getId(), u.getLogin(), u.getNome(), u.isAdmin(), u.isInativo());
    }
}
