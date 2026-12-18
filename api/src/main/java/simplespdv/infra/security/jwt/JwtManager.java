package simplespdv.infra.security.jwt;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
@Component
public class JwtManager {
    public static final String HEADER_AUTHORIZATION = "Authorization";
    public static final String ROLES_AUTHORITIES = "authorities";
    @Autowired
    private JwtConfig config;
    public String validar(String subject, Map<String, Object> claims, List<String> roles) {
        return validar(subject, 8, claims,roles);
    }

    public String validar(String subject, Integer expirationHours, Map<String, Object> claims, List<String> roles) {
        return validar(subject,  LocalDateTime.now().plusHours(expirationHours), claims,roles);
    }

    public String validar(String subject, LocalDateTime expiration, Map<String, Object> claims, List<String> roles) {
        return Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .setSubject(subject)
                .setIssuedAt(java.sql.Timestamp.valueOf(LocalDateTime.now()))
                .setExpiration(java.sql.Timestamp.valueOf(expiration))
                .addClaims(claims)
                .signWith(SignatureAlgorithm.HS512, config.getSecretKey())
                .claim(ROLES_AUTHORITIES, roles)
                .compact();
    }

    public String generateSecretKey() {
        return new String(Base64.getEncoder().encode(Keys.secretKeyFor(SignatureAlgorithm.HS512).getEncoded()));
    }

    public JwtObject validar(String token)
            throws ExpiredJwtException, UnsupportedJwtException, MalformedJwtException, SignatureException {

        JwtObject object = new JwtObject();
        //token = token.replace(prefix, "");

        //verifica as credencias, expiração e perfis do usuário que serão usados no etapa de filtro de requisição
        Claims claims = Jwts.parser().setSigningKey(config.getSecretKey()).parseClaimsJws(token).getBody();
        object.setSubject(claims.getSubject());
        object.setExpiration(claims.getExpiration().toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime());
        object.setIssuedAt(claims.getIssuedAt().toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime());
        object.setRoles(checkRoles( (List) claims.get(ROLES_AUTHORITIES)));
        object.setClaims(claims);
        return object;

    }
    private List<String> checkRoles( List<String> roles) {
        return roles.stream().map(s -> "ROLE_".concat(s.replaceAll("ROLE_",""))).collect(Collectors.toList());
    }
}