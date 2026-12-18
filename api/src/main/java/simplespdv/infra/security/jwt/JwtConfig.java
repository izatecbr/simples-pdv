package simplespdv.infra.security.jwt;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Base64;

// chave do token (JWT_SECRET): base64 de pelo menos 64 bytes, o que o HS512 exige. Ex.: openssl rand -base64 64
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtConfig {
    private static final int BYTES_MINIMO = 64;

    private String secretKey;

    // chave curta ou inválida: a API nem sobe (melhor que o login falhar depois com erro 500)
    @PostConstruct
    void conferir() {
        byte[] chave;
        try {
            chave = secretKey == null || secretKey.isBlank() ? new byte[0] : Base64.getDecoder().decode(secretKey.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_SECRET não é base64 válido. Gere com: openssl rand -base64 64");
        }
        if (chave.length < BYTES_MINIMO)
            throw new IllegalStateException("JWT_SECRET ausente ou curta (mínimo " + BYTES_MINIMO + " bytes). Gere com: openssl rand -base64 64");
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }
}
