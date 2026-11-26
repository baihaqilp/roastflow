package com.flx.porto.roastflow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class TestDatasourceIsolationTest {

    private final ApplicationContextRunner configOnly = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void shouldNotResolveDevelopmentDatasourceUrlInTests() {

        configOnly.run(context -> {
            assertThat(context.getEnvironment().getProperty("spring.datasource.url")).isEmpty();
            assertThat(context.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"))
                    .as("main application.yaml must still be loaded")
                    .isEqualTo("validate");
        });
    }

    @Test
    void shouldFailToCreateDataSourceWithoutTestcontainersConnection() {

        // Hikari connects lazily, so a broken guard fails this test without touching any database.
        configOnly
                .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class))
                .run(context -> assertThat(context)
                        .hasFailed()
                        .getFailure()
                        .hasStackTraceContaining("Failed to determine a suitable driver class"));
    }
}
