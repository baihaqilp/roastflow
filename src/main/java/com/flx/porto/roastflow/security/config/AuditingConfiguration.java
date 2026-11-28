package com.flx.porto.roastflow.security.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.UUID;

// Kept out of the application class so MVC slice tests do not need a JPA context.
@Configuration
@EnableJpaAuditing(auditorAwareRef = "currentAuditor")
public class AuditingConfiguration {

    // The token subject is the user id; work without a logged-in user (startup, tests calling services) stays unattributed.
    @Bean
    public AuditorAware<UUID> currentAuditor() {
        return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(authentication -> UUID.fromString(authentication.getName()));
    }
}
