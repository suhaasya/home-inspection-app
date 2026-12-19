package com.homeinspection.checklist;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChecklistIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String inspectorToken;
    private String inspectionId;
    private String sectionId;
    private String standardItemId;

    @BeforeEach
    void createInspectionWithChecklist() throws Exception {
        String inspectorEmail = "checklist.be05." + UUID.randomUUID() + "@acme.com";
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Checklist Inspector",
                                  "email": "%s",
                                  "role": "INSPECTOR",
                                  "temporary_password": "TempPassword1!"
                                }
                                """.formatted(inspectorEmail)))
                .andExpect(status().isCreated());
        String tempToken = loginAs(inspectorEmail, "TempPassword1!");
        mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"current_password\":\"TempPassword1!\",\"new_password\":\"InspectorPass123!\"}"))
                .andExpect(status().isOk());
        inspectorToken = loginAs(inspectorEmail, "InspectorPass123!");

        MvcResult createResult = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "property_address": "123 Checklist Lane",
                                  "client_name": "Test Client"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        inspectionId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        MvcResult sectionsResult = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("list"))
                .andExpect(jsonPath("$.has_more").value(false))
                .andExpect(jsonPath("$.data", hasSize(10)))
                .andExpect(jsonPath("$.data[0].section_key").value("roof_attic"))
                .andReturn();

        JsonNode firstSection = objectMapper.readTree(sectionsResult.getResponse().getContentAsString())
                .get("data").get(0);
        sectionId = firstSection.get("id").asText();

        MvcResult expanded = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections?expand[]=data.items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items", hasSize(4)))
                .andReturn();
        standardItemId = objectMapper.readTree(expanded.getResponse().getContentAsString())
                .get("data").get(0).get("items").get(0).get("id").asText();
    }

    private String loginAs(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("access_token").asText();
    }

    @Test
    void firstItemEditTransitionsInspectionToInProgressAndTracksProgress() throws Exception {
        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/items/" + standardItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INSPECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INSPECTED"))
                .andExpect(jsonPath("$.section_progress.completed_items").value(1))
                .andExpect(jsonPath("$.section_progress.total_items").value(4));

        mockMvc.perform(get("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.progress.completed_items").value(1))
                .andExpect(jsonPath("$.progress.total_items").value(40));
    }

    @Test
    void notInspectedRequiresReasonAndSectionNotesPersist() throws Exception {
        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/items/" + standardItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NOT_INSPECTED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.param").value("not_inspected_reason"));

        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/sections/" + sectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notes": "Steep pitch limited attic access.",
                                  "descriptors": { "roofing_material": ["Asphalt Shingle"] }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notes").value("Steep pitch limited attic access."))
                .andExpect(jsonPath("$.has_notes").value(true));
    }

    @Test
    void customItemIdempotencyCreateAndDelete() throws Exception {
        String idemKey = "custom-item-" + UUID.randomUUID();
        MvcResult createResult = mockMvc.perform(post("/v1/inspections/" + inspectionId + "/sections/" + sectionId + "/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Skylight\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.is_custom").value(true))
                .andExpect(jsonPath("$.id").value(startsWith("itm_")))
                .andReturn();
        String customItemId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/inspections/" + inspectionId + "/sections/" + sectionId + "/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Skylight\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(customItemId));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId + "/items/" + standardItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("standard_item_protected"));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId + "/items/" + customItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("inspection_item"))
                .andExpect(jsonPath("$.deleted").value(true));
    }
}