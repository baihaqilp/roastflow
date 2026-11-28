package com.flx.porto.roastflow.security.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

class JwtConfigurationTest {

    @Configuration
    @EnableConfigurationProperties(SecurityProperties.class)
    static class PropertiesOnly {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesOnly.class, JwtConfiguration.class)
            .withPropertyValues("roastflow.security.jwt.issuer=roastflow");

    @Test
    void shouldRefuseToStartWithoutSecret() {
        runner.run(context -> assertThat(context).hasFailed()
                .getFailure().hasStackTraceContaining("must be at least 32 bytes"));
    }

    @Test
    void shouldRefuseToStartWithShortSecret() {
        runner.withPropertyValues("roastflow.security.jwt.secret=too-short")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().hasStackTraceContaining("ROASTFLOW_JWT_SECRET"));
    }

    @Test
    void shouldStartWithLongEnoughSecret() {
        runner.withPropertyValues("roastflow.security.jwt.secret=a-secret-that-is-definitely-32-bytes")
                .run(context -> assertThat(context).hasSingleBean(JwtDecoder.class));
    }
}
