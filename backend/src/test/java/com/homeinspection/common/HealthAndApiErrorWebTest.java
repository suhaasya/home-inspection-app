package com.homeinspection.common;

import com.homeinspection.auth.JwtAuthenticationFilter;
import com.homeinspection.auth.JwtService;
import com.homeinspection.common.error.GlobalExceptionHandler;
import com.homeinspection.common.health.HealthController;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.idempotency.IdempotencyFilter;
import com.homeinspection.common.idempotency.IdempotencyService;
import com.homeinspection.common.json.JacksonConfig;
import com.homeinspection.common.openapi.OpenApiProperties;
import com.homeinspection.common.security.SecurityConfig;
import com.homeinspection.common.web.RequestIdFilter;
import com.homeinspection.users.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {HealthController.class, HealthAndApiErrorWebTest.TestEchoController.class})
@Import({
        JacksonConfig.class,
        PrefixedIdGenerator.class,
        RequestIdFilter.class,
        JwtAuthenticationFilter.class,
        IdempotencyFilter.class,
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        HealthAndApiErrorWebTest.TestEchoController.class
})
@EnableConfigurationProperties(OpenApiProperties.class)
@TestPropertySource(properties = "app.openapi.enabled=false")
class HealthAndApiErrorWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IdempotencyService idempotencyService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @RestController
    static class TestEchoController {
        record EchoRequest(@NotBlank String propertyAddress) {
        }

        @PostMapping("/v1/test_echo")
        Map<String, Object> echo(@Valid @RequestBody EchoRequest body) {
            return Map.of("object", "echo", "property_address", body.propertyAddress());
        }
    }

    @Test
    void healthEndpointReturnsPayloadWithRequestIdAndEpochTimestamp() throws Exception {
        mockMvc.perform(get("/v1/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", startsWith("req_")))
                .andExpect(jsonPath("$.object").value("health"))
                .andExpect(jsonPath("$.status").value("up"))
                .andExpect(jsonPath("$.service").value("home-inspection-api"))
                .andExpect(jsonPath("$.created").value(greaterThan(1700000000)));
    }

    @Test
    void unauthenticatedProtectedEndpointReturnsAuthenticationError() throws Exception {
        mockMvc.perform(get("/v1/unknown"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Request-Id", startsWith("req_")))
                .andExpect(jsonPath("$.error.type").value("authentication_error"))
                .andExpect(jsonPath("$.error.code").value("authentication_required"))
                .andExpect(jsonPath("$.error.request_id").value(startsWith("req_")));
    }

    @Test
    @WithMockUser(username = "usr_01TEST")
    void validationErrorMapsFieldToSnakeCaseParam() throws Exception {
        mockMvc.perform(post("/v1/test_echo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.type").value("invalid_request_error"))
                .andExpect(jsonPath("$.error.code").value("parameter_missing"))
                .andExpect(jsonPath("$.error.param").value("property_address"))
                .andExpect(jsonPath("$.error.request_id").value(startsWith("req_")));
    }

    @Test
    @WithMockUser(username = "usr_01TEST")
    void idempotencyReplayReturnsCachedResponseWithHeader() throws Exception {
        when(idempotencyService.acquire(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new IdempotencyService.Replay(
                        200,
                        "{\"object\":\"echo\",\"property_address\":\"123 Main St\"}",
                        MediaType.APPLICATION_JSON_VALUE
                ));

        mockMvc.perform(post("/v1/test_echo")
                        .header("Idempotency-Key", "idem-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"123 Main St\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.property_address").value("123 Main St"));
    }

    @Test
    @WithMockUser(username = "usr_01TEST")
    void idempotencyMismatchReturns400IdempotencyError() throws Exception {
        when(idempotencyService.acquire(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new IdempotencyService.Mismatch());

        mockMvc.perform(post("/v1/test_echo")
                        .header("Idempotency-Key", "idem-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"Different Address\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.type").value("idempotency_error"))
                .andExpect(jsonPath("$.error.code").value("idempotency_key_reused"));
    }

    @Test
    @WithMockUser(username = "usr_01TEST")
    void idempotencyInFlightReturns409LockTimeout() throws Exception {
        when(idempotencyService.acquire(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new IdempotencyService.InFlight());

        mockMvc.perform(post("/v1/test_echo")
                        .header("Idempotency-Key", "idem-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"123 Main St\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.type").value("idempotency_error"))
                .andExpect(jsonPath("$.error.code").value("lock_timeout"));
    }
}