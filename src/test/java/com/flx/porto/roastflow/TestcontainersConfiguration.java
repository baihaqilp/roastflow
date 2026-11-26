package com.flx.porto.roastflow;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

// Single source of the test database; tests that share a Spring context also share this container.
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	// Pinned to the production major version; never use "latest".
	static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18");

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(POSTGRES_IMAGE);
	}

}
