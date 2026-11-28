package com.flx.porto.roastflow.security.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Set;

@Configuration
public class OpenApiConfiguration {

    private static final String BEARER = "bearer-jwt";

    // Must match the permitAll rules in SecurityConfiguration.
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout");

    @Bean
    public OpenAPI roastFlowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("RoastFlow API")
                        .version("v1")
                        .description("Coffee processing and roastery management. Log in with POST /api/v1/auth/login "
                                + "and use the access token as a bearer token."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    public OpenApiCustomizer publicEndpointsWithoutToken() {
        return openApi -> openApi.getPaths().forEach((path, item) -> {
            if (PUBLIC_PATHS.contains(path)) {
                item.readOperations().forEach(operation -> operation.setSecurity(List.of()));
            }
        });
    }
}
