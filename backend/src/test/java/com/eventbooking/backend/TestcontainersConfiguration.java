package com.eventbooking.backend;

import io.jsonwebtoken.Jwts;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Base64;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    DynamicPropertyRegistrar testJwtProperties() {
        String signingKey = Base64.getEncoder().encodeToString(Jwts.SIG.HS256.key().build().getEncoded());
        return registry -> {
            registry.add("jwt.secret", () -> signingKey);
            registry.add("jwt.expiration", () -> 3600000L);
        };
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(
                DockerImageName.parse("postgres:17"));
    }
}
