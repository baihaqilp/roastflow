package com.flx.porto.roastflow.security.config;

import com.flx.porto.roastflow.common.exception.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Clock;
import java.time.OffsetDateTime;

@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfiguration {

    private static final String OWNER = "OWNER";
    private static final String PROCESSING_OPERATOR = "PROCESSING_OPERATOR";
    private static final String ROASTING_OPERATOR = "ROASTING_OPERATOR";
    private static final String CASHIER = "CASHIER";

    // Deny by default: every route needs a rule below, and anything unlisted is refused.
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            ObjectMapper objectMapper,
            @Value("${springdoc.api-docs.enabled:false}") boolean apiDocsEnabled
    ) throws Exception {
        http
                // API calls carry a bearer header, which browsers never attach on their own. The one cookie (refresh token)
                // is SameSite=Strict, scoped to /api/v1/auth and checked with Sec-Fetch-Site in AuthController.
                .csrf(csrf -> csrf.disable())
                // Frontend and API share one origin behind Caddy, so no cross-origin access is granted (ADR-029).
                .cors(cors -> cors.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    // A browser cannot attach a bearer token when opening Swagger UI, so the docs are public while enabled.
                    if (apiDocsEnabled) {
                        auth.requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    }
                    auth
                                .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/change-password").authenticated()
                                .requestMatchers("/api/v1/processing-batches/**").hasAnyRole(OWNER, PROCESSING_OPERATOR)
                                .requestMatchers(HttpMethod.GET, "/api/v1/cherry-lots/**").hasAnyRole(OWNER, PROCESSING_OPERATOR)
                                .requestMatchers("/api/v1/roasting-batches/**", "/api/v1/roasted-coffee-lots/**",
                                        "/api/v1/packaging-runs/**").hasAnyRole(OWNER, ROASTING_OPERATOR)
                                // Disposition notes may name the buyer and the price, so they stay with the owner (ADR-021).
                                .requestMatchers(HttpMethod.GET, "/api/v1/green-bean-lots/*/dispositions").hasRole(OWNER)
                                .requestMatchers(HttpMethod.GET, "/api/v1/green-bean-lots/**").hasAnyRole(OWNER, ROASTING_OPERATOR)
                                // Cashiers sell and reopen receipts; cancelling and the daily takings stay with the owner (ADR-031).
                                .requestMatchers(HttpMethod.GET, "/api/v1/sales/summary").hasRole(OWNER)
                                .requestMatchers(HttpMethod.POST, "/api/v1/sales/*/cancel").hasRole(OWNER)
                                .requestMatchers("/api/v1/sales", "/api/v1/sales/**").hasAnyRole(OWNER, CASHIER)
                                // Cashiers print invoices with the letterhead; only the owner edits it.
                                .requestMatchers(HttpMethod.GET, "/api/v1/business-profile").hasAnyRole(OWNER, CASHIER)
                                // Prices, supplier contacts, sorting, weighing and reconciliation stay with the owner.
                                .requestMatchers("/api/v1/**").hasRole(OWNER)
                                .anyRequest().denyAll();
                })
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(objectMapper, request, response, HttpStatus.UNAUTHORIZED, "Authentication required")))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                writeError(objectMapper, request, response, HttpStatus.UNAUTHORIZED, "Authentication required"))
                        .accessDeniedHandler((request, response, exception) ->
                                writeError(objectMapper, request, response, HttpStatus.FORBIDDEN, "Access denied")));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public Clock clock() {
        // Instants (tokens) are zone-free; LocalDate.now(clock) must be the business day, so the JVM zone (TZ) applies.
        return Clock.systemDefaultZone();
    }

    private static void writeError(ObjectMapper objectMapper, HttpServletRequest request, HttpServletResponse response,
                                   HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        if (status == HttpStatus.UNAUTHORIZED) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                OffsetDateTime.now(), status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }
}
