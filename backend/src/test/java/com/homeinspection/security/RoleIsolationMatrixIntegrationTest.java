package com.homeinspection.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import com.homeinspection.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RoleIsolationMatrixIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void inspectorCannotAccessAnotherInspectorsInspectionOrAdminWrites() throws Exception {
        String adminToken = IntegrationTestSupport.login(
                mockMvc, objectMapper, "admin@homeinspection.local", "Admin123!");
        String inspectorAToken = IntegrationTestSupport.onboardInspector(
                mockMvc, objectMapper, adminToken, "iso.a." + UUID.randomUUID() + "@acme.com");
        String inspectorBToken = IntegrationTestSupport.onboardInspector(
                mockMvc, objectMapper, adminToken, "iso.b." + UUID.randomUUID() + "@acme.com");
        String inspectorAId = IntegrationTestSupport.userId(mockMvc, objectMapper, inspectorAToken);

        MvcResult inspection = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"A Property\",\"client_name\":\"A Client\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String inspectionId = objectMapper.readTree(inspection.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(post("/v1/inspections/" + inspectionId + "/pdf_jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(get("/v1/inspections?inspector=" + inspectorAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(get("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(put("/v1/company_settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company_name\":\"X\",\"default_disclaimer\":\"Y\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(post("/v1/comment_snippets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "section_key": "roof_attic",
                                  "title": "Test",
                                  "default_severity": "MINOR",
                                  "description": "d",
                                  "recommendation": "r"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));
    }

    @Test
    void adminSelfDemotionGuardrailRejectsRoleChange() throws Exception {
        String adminToken = IntegrationTestSupport.login(
                mockMvc, objectMapper, "admin@homeinspection.local", "Admin123!");
        String adminId = IntegrationTestSupport.userId(mockMvc, objectMapper, adminToken);

        mockMvc.perform(patch("/v1/users/" + adminId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"INSPECTOR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("self_action_forbidden"))
                .andExpect(jsonPath("$.error.param").value("role"));
    }
}