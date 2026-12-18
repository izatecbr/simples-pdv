package simplespdv.infra.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.*;

import java.nio.file.Path;

/**
 * A API e a web no mesmo endereço: os serviços (pacote simplespdv.app) em /api e a pasta da web (simples.web) na raiz,
 * com o index.html em "/". Assim basta subir o jar e abrir http://localhost:9191 (sem nginx nem servidor de front).
 */
@Configuration
@EnableWebMvc
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {
    public static final String PREFIXO_API = "/api";

    // admin faz tudo; sem admin, só as rotas com @Todos
    private final AcessoInterceptor acessoInterceptor;

    @Value("${simples.web:./web}")
    private String pastaWeb;

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(PREFIXO_API, HandlerTypePredicate.forBasePackage("simplespdv.app"));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(acessoInterceptor).addPathPatterns(PREFIXO_API + "/**");
    }

    // os arquivos da web direto da pasta, sem cache (sem build: atualizou a pasta, o F5 já pega). "/" é o WebInicio
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String local = Path.of(pastaWeb).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/**").addResourceLocations(local.endsWith("/") ? local : local + "/").setCachePeriod(0);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry
                .addMapping("/**")
                .allowedMethods("*")
                .allowedOrigins("*")
        ;
    }
}
