package com.homeinspection.common.health;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/v1/health")
public class HealthController {

    public record HealthResponse(
            String object,
            String status,
            String service,
            Instant created
    ) {
    }

    @GetMapping
    @SecurityRequirements
    public HealthResponse health() {
        return new HealthResponse("health", "up", "home-inspection-api", Instant.now());
    }
}
