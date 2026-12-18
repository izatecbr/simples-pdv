package simplespdv.app.acessos;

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
 * Usuários da loja (o admin gerencia) e a troca da própria senha (todos). Regras simples: login único, senha com pelo
 * menos 4 caracteres, ninguém se inativa nem tira o próprio admin e a loja nunca fica sem um admin ativo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {
    private static final int SENHA_MINIMO = 4;

    private final UsuarioRepository repository;
    private final RequisicaoInfo requisicaoInfo;
    private final PasswordEncoder passwordEncoder;

    public List<UsuarioResponse> listar() {
        return repository.findByEmpresaOrderByNome(requisicaoInfo.getEmpresa()).stream().map(UsuarioResponse::de).toList();
    }

    // quem pode atender no PDV (todos os ativos da loja): só id e nome
    public List<AtendenteResponse> atendentes() {
        return repository.findByEmpresaOrderByNome(requisicaoInfo.getEmpresa()).stream()
                .filter(u -> !u.isInativo())
                .map(u -> new AtendenteResponse(u.getId(), u.getNome()))
                .toList();
    }

    @Transactional
    public Integer incluir(UsuarioRequest dados) {
        String login = dados.getLogin() == null ? "" : dados.getLogin().trim().toLowerCase(Locale.ROOT);
        if (!login.matches("[a-z0-9._@+-]{3,70}"))
            throw new RegistroIncompativelException("Login: de 3 a 70 letras minúsculas, números, ponto, hífen, sublinhado ou @ (sem espaço)");
        if (repository.findByLogin(login).isPresent())
            throw new RegistroIncompativelException("Já existe um usuário com o login " + login);
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setLogin(login);
        usuario.setEmpresa(requisicaoInfo.getEmpresa());
        preencher(usuario, dados);
        usuario.setSenha(hash(dados.getSenha()));
        repository.save(usuario);
        log.info("Usuário {} incluído por {}", login, requisicaoInfo.getLogin());
        return usuario.getId();
    }

    @Transactional
    public Integer alterar(Integer id, UsuarioRequest dados) {
        UsuarioEntity usuario = buscar(id);
        boolean eu = usuario.getId().equals(requisicaoInfo.getUsuario());
        if (eu && (dados.isInativo() || !dados.isAdmin()))
            throw new RegistroIncompativelException("Você não pode inativar nem tirar o próprio acesso de administrador");
        boolean deixaDeSerAdminAtivo = usuario.isAdmin() && !usuario.isInativo() && (!dados.isAdmin() || dados.isInativo());
        if (deixaDeSerAdminAtivo && repository.countByEmpresaAndAdminTrueAndInativoFalse(usuario.getEmpresa()) <= 1)
            throw new RegistroIncompativelException("A loja precisa de pelo menos um administrador ativo");
        preencher(usuario, dados);
        repository.save(usuario);
        log.info("Usuário {} alterado por {}", usuario.getLogin(), requisicaoInfo.getLogin());
        return id;
    }

    // o admin define a senha de qualquer usuário da loja (ex.: esqueceu)
    @Transactional
    public Integer redefinirSenha(Integer id, SenhaRequest dados) {
        UsuarioEntity usuario = buscar(id);
        usuario.setSenha(hash(dados == null ? null : dados.getNova()));
        repository.save(usuario);
        log.info("Senha de {} redefinida por {}", usuario.getLogin(), requisicaoInfo.getLogin());
        return id;
    }

    // a própria senha: confere a atual antes
    @Transactional
    public Integer trocarMinhaSenha(SenhaRequest dados) {
        UsuarioEntity usuario = buscar(requisicaoInfo.getUsuario());
        if (dados == null || dados.getAtual() == null || !passwordEncoder.matches(dados.getAtual(), usuario.getSenha()))
            throw new RegistroIncompativelException("A senha atual não confere");
        if (passwordEncoder.matches(dados.getNova() == null ? "" : dados.getNova(), usuario.getSenha()))
            throw new RegistroIncompativelException("A nova senha precisa ser diferente da atual");
        usuario.setSenha(hash(dados.getNova()));
        repository.save(usuario);
        log.info("Usuário {} trocou a própria senha", usuario.getLogin());
        return usuario.getId();
    }

    private UsuarioEntity buscar(Integer id) {
        return repository.findById(id == null ? 0 : id)
                .filter(u -> Objects.equals(u.getEmpresa(), requisicaoInfo.getEmpresa()))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Usuário", id));
    }

    private void preencher(UsuarioEntity usuario, UsuarioRequest dados) {
        String nome = dados.getNome() == null ? "" : dados.getNome().trim();
        if (nome.isEmpty())
            throw new RegistroIncompativelException("Informe o nome");
        usuario.setNome(Textos.ajusta(nome, 70));
        usuario.setAdmin(dados.isAdmin());
        usuario.setInativo(dados.isInativo());
        if (dados.getMeta() < 0)
            throw new RegistroIncompativelException("A meta não pode ser negativa");
        usuario.setMeta(Math.round(dados.getMeta() * 100) / 100.0);
    }

    private String hash(String senha) {
        if (senha == null || senha.length() < SENHA_MINIMO)
            throw new RegistroIncompativelException("A senha precisa ter pelo menos " + SENHA_MINIMO + " caracteres");
        return passwordEncoder.encode(senha);
    }
}
