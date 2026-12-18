package simplespdv.infra.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Rota liberada para TODOS os usuários logados (admin ou não). Sem ela, a rota é só do administrador (ver
 * AcessoInterceptor): tudo nasce restrito e abre por demanda. No método vale para ele; na classe, para todas as rotas
 * do Resource. As rotas públicas (sem usuário logado: apps das lojas, Pix, webhooks, login) não passam por aqui.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface Todos {
}
