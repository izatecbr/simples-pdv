package simplespdv.infra.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.SignatureException;
import io.jsonwebtoken.UnsupportedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.filter.OncePerRequestFilter;
import simplespdv.infra.security.jwt.JwtManager;
import simplespdv.infra.security.jwt.JwtObject;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

//https://blog.stackademic.com/how-to-overcome-spring-request-scope-issue-for-child-threads-ad3e2a30bf42
@Service
public class JwtFilter extends OncePerRequestFilter {
    // empresa escolhida pelo usuário que acessa mais de uma (multi-tenant: a base vem do endereço, a empresa daqui)
    public static final String HEADER_EMPRESA = "x-empresa";
    @Autowired
    private JwtManager jwtManager;
    @Autowired
    private RequisicaoInfo requisicaoInfo;
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        //obtem o token da request com AUTHORIZATION
        String token =  request.getHeader(JwtManager.HEADER_AUTHORIZATION);
        //esta implementação só esta validando a integridade do token
        try {
            if(token!=null && !token.isEmpty()) {
                JwtObject tokenObject  = jwtManager.validar(token);
                List<SimpleGrantedAuthority> authorities = authorities(tokenObject.getRoles());
                UsernamePasswordAuthenticationToken userToken =
                        new UsernamePasswordAuthenticationToken(
                                tokenObject.getSubject(),
                                null,
                                authorities);
                SecurityContextHolder.getContext().setAuthentication(userToken);
                Object empresa = tokenObject.getClaim("empresa");
                Object usuario = tokenObject.getClaim("usuario");

                requisicaoInfo.setLogin(tokenObject.getSubject());
                requisicaoInfo.setAdmin(Boolean.TRUE.equals(tokenObject.getClaim("admin")));

                if (empresa != null) {
                    requisicaoInfo.setEmpresa(Integer.valueOf(empresa.toString()));
                    requisicaoInfo.setEmpresaPadrao(Integer.valueOf(empresa.toString()));
                }
                if (usuario != null) requisicaoInfo.setUsuario(Integer.valueOf(usuario.toString()));
                // empresas que ele acessa (token antigo, sem a lista: só a padrão)
                if (tokenObject.getClaim("empresas") instanceof Collection<?> lista)
                    requisicaoInfo.setEmpresas(lista.stream().map(e -> Integer.valueOf(e.toString())).toList());
                else if (empresa != null)
                    requisicaoInfo.setEmpresas(List.of(Integer.valueOf(empresa.toString())));

                // empresa escolhida pelo usuário (x-empresa): só entre as do token; fora delas = 403
                String escolhida = request.getHeader(HEADER_EMPRESA);
                if (escolhida != null && !escolhida.isBlank()) {
                    Integer id = empresaPermitida(escolhida.trim(), tokenObject.getClaim("empresas"), empresa);
                    if (id == null) {
                        response.setStatus(HttpStatus.FORBIDDEN.value());
                        return;
                    }
                    requisicaoInfo.setEmpresa(id);
                }

            }else {
                SecurityContextHolder.clearContext();
            }
            filterChain.doFilter(request, response);
        }catch (ExpiredJwtException | UnsupportedJwtException | MalformedJwtException | SignatureException e) {
            e.printStackTrace();
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return;
        }
    }
    // a empresa do header, se estiver entre as do token (token antigo, sem "empresas": só a padrão)
    private static Integer empresaPermitida(String valor, Object empresasDoToken, Object padrao) {
        Integer id;
        try {
            id = Integer.valueOf(valor);
        } catch (NumberFormatException e) {
            return null;
        }
        if (empresasDoToken instanceof Collection<?> lista)
            return lista.stream().anyMatch(e -> String.valueOf(e).equals(String.valueOf(id))) ? id : null;
        return padrao != null && String.valueOf(padrao).equals(String.valueOf(id)) ? id : null;
    }

    /*private List<SimpleGrantedAuthority> authorities(List<String> roles){
        return roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .collect(Collectors.toList());
    }*/
    private List<SimpleGrantedAuthority> authorities(List<String> roles){
        return roles.stream().map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
    }
}