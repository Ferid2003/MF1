package farid.aghazada.song_service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Tests don't reach the config server, so there's no jwk-set-uri and no JwtDecoder.
 * This one accepts any bearer token as an ADMIN+USER caller. Plain @Configuration in test
 * sources, so every @SpringBootTest picks it up via component scan.
 */
@Configuration
public class TestSecurityConfig {

    public static final String BEARER = "Bearer test";

    @Bean
    JwtDecoder jwtDecoder() {
        return token -> Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject("test")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "USER")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
