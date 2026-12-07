package farid.aghazada.resource_processor;

import io.micrometer.observation.ObservationRegistry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;

@SpringBootApplication
@EnableDiscoveryClient
@EnableResilientMethods
public class ResourceProcessorApplication {

	public static void main(String[] args) {
		SpringApplication.run(ResourceProcessorApplication.class, args);
	}

	// Built by hand, so Boot doesn't instrument it: pass the registry so service-to-service calls
	// are observed and carry the trace header (traceparent) to the next service.
	// The OAuth2 interceptor adds "Authorization: Bearer <this service's own token>" to every call:
	// client_credentials grant, logged in to Keycloak as itself, token cached and renewed on expiry.
	// AuthorizedClientService-based manager works off the request thread (this app only runs Rabbit listeners).
	@Bean
	@LoadBalanced
	RestClient.Builder loadBalancedRestClientBuilder(ObservationRegistry observationRegistry,
			ClientRegistrationRepository registrations, OAuth2AuthorizedClientService authorizedClients) {
		var oauth = new OAuth2ClientHttpRequestInterceptor(
				new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients));
		oauth.setClientRegistrationIdResolver(request -> "internal");
		return RestClient.builder().observationRegistry(observationRegistry).requestInterceptor(oauth);
	}

	// ponytail: @Primary plain builder so Eureka's registry-fetch transport doesn't
	// pick up the @LoadBalanced one and try to resolve "eureka-service" via LB.
	@Bean
	@Primary
	RestClient.Builder restClientBuilder() {
		return RestClient.builder();
	}
}
