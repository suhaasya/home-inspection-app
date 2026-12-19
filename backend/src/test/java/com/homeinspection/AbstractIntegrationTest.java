package com.homeinspection;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("home_inspection_test")
            .withUsername("postgres")
            .withPassword("postgres");

    static final GenericContainer<?> MINIO = new GenericContainer<>(
            DockerImageName.parse("cgr.dev/chainguard/minio:latest"))
            .withCommand("server", "/data", "--console-address", ":9001")
            .withEnv("MINIO_ROOT_USER", "minioadmin")
            .withEnv("MINIO_ROOT_PASSWORD", "minioadmin")
            .withExposedPorts(9000);

    static {
        POSTGRES.start();
        MINIO.start();
    }

    @DynamicPropertySource
    static void configureTestInfrastructure(DynamicPropertyRegistry registry) {
        String minioEndpoint = "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000);
        registry.add("app.storage.internal-endpoint", () -> minioEndpoint);
        registry.add("app.storage.public-endpoint", () -> minioEndpoint);
        registry.add("app.storage.auto-create-bucket", () -> "true");
        registry.add("app.storage.bucket", () -> "home-inspection-media-test");
    }
}