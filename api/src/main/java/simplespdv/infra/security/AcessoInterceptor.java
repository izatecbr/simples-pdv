package simplespdv.infra.security;

import simplespdv.infra.business.AcessoRestritoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Dois cenários de acesso: o administrador faz tudo; o usuário sem admin (o operador do caixa) só as rotas com @Todos.
 * Tudo nasce restrito e abre por demanda. Sem usuário logado (rota pública: o login)
 * não há o que conferir aqui: quem barra é o Spring Security. Negado: AcessoRestritoException (409 com a mensagem,
 * como os demais erros de negócio: o front mostra a mensagem e NÃO desloga)
 */
@Component
@RequiredArgsConstructor
public class AcessoInterceptor implements HandlerInterceptor {
    private final RequisicaoInfo requisicaoInfo;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod metodo))
            return true;
        if (requisicaoInfo.getLogin() == null || requisicaoInfo.isAdmin())
            return true;
        if (AnnotatedElementUtils.hasAnnotation(metodo.getMethod(), Todos.class)
                || AnnotatedElementUtils.hasAnnotation(metodo.getBeanType(), Todos.class))
            return true;
        throw new AcessoRestritoException();
    }
}
