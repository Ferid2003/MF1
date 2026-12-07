package farid.aghazada.resource_processor;

import java.time.Instant;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.core.Authentication;

/**
 * Tests don't reach the config server, so the "internal" Keycloak client isn't registered.
 * Registers it here and hands out a pre-issued token, so no call to Keycloak is ever made.
 * Plain @Configuration in test sources, so every @SpringBootTest picks it up via component scan.
 */
@Configuration
public class TestOAuthClientConfig {

    private static final ClientRegistration INTERNAL = ClientRegistration.withRegistrationId("internal")
            .clientId("test")
            .clientSecret("test")
            .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
            .tokenUri("http://localhost/unused")
            .build();

    @Bean
    ClientRegistrationRepository clientRegistrationRepository() {
        return new InMemoryClientRegistrationRepository(INTERNAL);
    }

    @Bean
    OAuth2AuthorizedClientService authorizedClientService() {
        OAuth2AuthorizedClient client = new OAuth2AuthorizedClient(INTERNAL, "test",
                new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "test",
                        Instant.now(), Instant.now().plusSeconds(86400)));
        return new OAuth2AuthorizedClientService() {
            @SuppressWarnings("unchecked")
            public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String id, String principal) {
                return (T) client;
            }
            public void saveAuthorizedClient(OAuth2AuthorizedClient c, Authentication p) { }
            public void removeAuthorizedClient(String id, String principal) { }
        };
    }
}
