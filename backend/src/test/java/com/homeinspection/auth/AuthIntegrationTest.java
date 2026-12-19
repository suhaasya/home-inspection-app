package com.homeinspection.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import com.homeinspection.users.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PrefixedIdGenerator idGenerator;

    @Autowired
    private AdminSeeder adminSeeder;

    @Test
    void seededAdminLoginRefreshRotationAndLogoutWorkEndToEnd() throws Exception {
        long adminCountBefore = userRepository.count();
        adminSeeder.run(null);
        assertThat(userRepository.count()).isEqualTo(adminCountBefore);

        MvcResult loginResult = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@homeinspection.local","password":"Admin123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("auth_session"))
                .andExpect(jsonPath("$.expires_in").value(900))
                .andExpect(jsonPath("$.user.id").value(startsWith("usr_")))
                .andExpect(jsonPath("$.user.object").value("user"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.must_change_password").value(false))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.get("access_token").asText();
        String refreshToken1 = loginJson.get("refresh_token").asText();

        mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@homeinspection.local"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        MvcResult refreshResult = mockMvc.perform(post("/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"" + refreshToken1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("auth_session"))
                .andReturn();

        String refreshToken2 = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("refresh_token").asText();
        assertThat(refreshToken2).isNotEqualTo(refreshToken1);

        mockMvc.perform(post("/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"" + refreshToken1 + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.type").value("authentication_error"))
                .andExpect(jsonPath("$.error.code").value("invalid_refresh_token"));

        mockMvc.perform(post("/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"" + refreshToken2 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("auth_session"))
                .andExpect(jsonPath("$.revoked").value(true));

        mockMvc.perform(post("/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"" + refreshToken2 + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("invalid_refresh_token"));
    }

    @Test
    void deactivatedInspectorIsBlockedImmediatelyEvenWithUnexpiredJwt() throws Exception {
        UserEntity inspector = userRepository.save(new UserEntity(
                idGenerator.generate(IdPrefix.USR),
                "Active Inspector",
                "deactivate.test@homeinspection.local",
                passwordEncoder.encode("TempPass123!"),
                null,
                "HI-9001",
                UserRole.INSPECTOR,
                true,
                false,
                Instant.now()
        ));

        MvcResult loginResult = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"deactivate.test@homeinspection.local","password":"TempPass123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String accessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("access_token").asText();

        inspector.setActive(false, Instant.now());
        userRepository.save(inspector);

        mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.type").value("authentication_error"))
                .andExpect(jsonPath("$.error.code").value("account_deactivated"));
    }

    @Test
    void mustChangePasswordBlocksOtherEndpointsUntilPasswordChanged() throws Exception {
        userRepository.save(new UserEntity(
                idGenerator.generate(IdPrefix.USR),
                "New Inspector",
                "firstlogin.test@homeinspection.local",
                passwordEncoder.encode("TempPass123!"),
                null,
                "HI-9002",
                UserRole.INSPECTOR,
                true,
                true,
                Instant.now()
        ));

        MvcResult loginResult = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"firstlogin.test@homeinspection.local","password":"TempPass123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.must_change_password").value(true))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.get("access_token").asText();
        String oldRefreshToken = loginJson.get("refresh_token").asText();

        mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v1/some_protected_resource")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"))
                .andExpect(jsonPath("$.error.code").value("password_change_required"));

        MvcResult changeResult = mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"current_password":"TempPass123!","new_password":"NewStrongPass456!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("auth_session"))
                .andExpect(jsonPath("$.user.must_change_password").value(false))
                .andReturn();

        String newAccessToken = objectMapper.readTree(changeResult.getResponse().getContentAsString())
                .get("access_token").asText();

        mockMvc.perform(post("/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"" + oldRefreshToken + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("invalid_refresh_token"));

        mockMvc.perform(get("/v1/some_protected_resource")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource_missing"));
    }

    @Test
    void invalidCredentialsReturn401AuthenticationError() throws Exception {
        mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@homeinspection.local","password":"WrongPassword!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.type").value("authentication_error"))
                .andExpect(jsonPath("$.error.code").value("invalid_credentials"));
    }
}
