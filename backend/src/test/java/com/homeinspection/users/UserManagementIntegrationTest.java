package com.homeinspection.users;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserManagementIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAs(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("access_token").asText();
    }

    private String getUserIdFromMe(String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asText();
    }

    @Test
    void adminOnboardsEditsResetsDeactivatesAndReactivatesInspectorWithIdempotency() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String idemKey = "create-user-" + UUID.randomUUID();
        String payload = """
                {
                  "name": "Jane Inspector",
                  "email": "jane.be02@acme.com",
                  "phone": "+1-555-0101",
                  "license_number": "HI-5001",
                  "role": "INSPECTOR"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(startsWith("usr_")))
                .andExpect(jsonPath("$.object").value("user"))
                .andExpect(jsonPath("$.role").value("INSPECTOR"))
                .andExpect(jsonPath("$.must_change_password").value(true))
                .andExpect(jsonPath("$.temporary_password").isString())
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String inspectorId = created.get("id").asText();
        String tempPassword = created.get("temporary_password").asText();
        assertThat(tempPassword).hasSize(12);

        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(inspectorId));

        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.type").value("conflict_error"))
                .andExpect(jsonPath("$.error.code").value("email_already_exists"))
                .andExpect(jsonPath("$.error.param").value("email"));

        mockMvc.perform(get("/v1/users/" + inspectorId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inspection_count").value(0));

        mockMvc.perform(patch("/v1/users/" + inspectorId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Jane Updated\",\"license_number\":\"HI-5002\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Jane Updated"))
                .andExpect(jsonPath("$.license_number").value("HI-5002"));

        String inspectorToken = loginAs("jane.be02@acme.com", tempPassword);

        mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"current_password\":\"" + tempPassword + "\",\"new_password\":\"InspectorPass123!\"}"))
                .andExpect(status().isOk());

        String freshInspectorToken = loginAs("jane.be02@acme.com", "InspectorPass123!");

        mockMvc.perform(post("/v1/users/" + inspectorId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.is_active").value(false));

        mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + freshInspectorToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("account_deactivated"));

        mockMvc.perform(post("/v1/users/" + inspectorId + "/activate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.is_active").value(true));

        MvcResult resetResult = mockMvc.perform(post("/v1/users/" + inspectorId + "/reset_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("password_reset"))
                .andExpect(jsonPath("$.must_change_password").value(true))
                .andReturn();

        String newTempPassword = objectMapper.readTree(resetResult.getResponse().getContentAsString())
                .get("temporary_password").asText();
        assertThat(newTempPassword).hasSize(12);
        loginAs("jane.be02@acme.com", newTempPassword);
    }

    @Test
    void adminSelfProtectionGuardrailsAndCursorPaginationWork() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String adminId = getUserIdFromMe(adminToken);

        mockMvc.perform(post("/v1/users/" + adminId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("self_action_forbidden"));

        mockMvc.perform(patch("/v1/users/" + adminId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"INSPECTOR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("self_action_forbidden"))
                .andExpect(jsonPath("$.error.param").value("role"));

        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(post("/v1/users")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Page User " + i + "\",\"email\":\"page" + i + ".be02@acme.com\",\"role\":\"INSPECTOR\"}"))
                    .andExpect(status().isCreated());
        }

        MvcResult page1 = mockMvc.perform(get("/v1/users?search=page&role=INSPECTOR&limit=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("list"))
                .andExpect(jsonPath("$.has_more").value(true))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andReturn();

        JsonNode p1Data = objectMapper.readTree(page1.getResponse().getContentAsString()).get("data");
        String cursor = p1Data.get(1).get("id").asText();

        mockMvc.perform(get("/v1/users?search=page&role=INSPECTOR&limit=2&starting_after=" + cursor)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.has_more").value(false))
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    @Test
    void inspectorCanEditOwnProfileButIsForbiddenFromAdminUserRoutes() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        MvcResult createResult = mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bob Field",
                                  "email": "bob.be02@acme.com",
                                  "role": "INSPECTOR",
                                  "temporary_password": "TempPassword1!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String bobId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        String tempToken = loginAs("bob.be02@acme.com", "TempPassword1!");
        MvcResult changed = mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"current_password\":\"TempPassword1!\",\"new_password\":\"BobSecret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String bobToken = objectMapper.readTree(changed.getResponse().getContentAsString()).get("access_token").asText();

        mockMvc.perform(patch("/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bob Updated\",\"phone\":\"+1-555-9999\",\"license_number\":\"HI-8888\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bob Updated"))
                .andExpect(jsonPath("$.phone").value("+1-555-9999"))
                .andExpect(jsonPath("$.license_number").value("HI-8888"))
                .andExpect(jsonPath("$.role").value("INSPECTOR"));

        mockMvc.perform(get("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(post("/v1/users/" + bobId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));
    }
}
