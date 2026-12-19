package com.homeinspection.common.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.PostMapping;

@Configuration
@ConditionalOnProperty(prefix = "app.openapi", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OpenApiConfig {

    @Bean
    public OpenAPI homeInspectionOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Home Inspection API")
                        .version("v1")
                        .description("""
                                REST API with Stripe-style conventions: snake_case JSON, prefixed ULIDs, \
                                cursor list pagination, expand[] query params, and structured error envelopes.

                                Authenticate with POST /v1/auth/login, then click Authorize and paste \
                                auth_session.access_token as a Bearer JWT."""))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT access_token from POST /v1/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean
    public OperationCustomizer idempotencyKeyOnPostOperations() {
        return (operation, handlerMethod) -> {
            if (handlerMethod.getMethod().getAnnotation(PostMapping.class) == null) {
                return operation;
            }
            boolean alreadyDeclared = operation.getParameters() != null
                    && operation.getParameters().stream()
                    .anyMatch(parameter -> "Idempotency-Key".equals(parameter.getName()));
            if (alreadyDeclared) {
                return operation;
            }
            operation.addParametersItem(new Parameter()
                    .in("header")
                    .name("Idempotency-Key")
                    .required(false)
                    .description(
                            "Optional. Replays identical POST bodies within 24h (response header Idempotent-Replayed: true)."
                    ));
            return operation;
        };
    }
}