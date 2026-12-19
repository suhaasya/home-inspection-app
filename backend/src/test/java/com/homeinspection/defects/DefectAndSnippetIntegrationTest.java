package com.homeinspection.defects;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import com.homeinspection.snippets.CommentSnippetService;
import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DefectAndSnippetIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CommentSnippetService commentSnippetService;

    private String inspectorToken;
    private String adminToken;
    private String inspectionId;
    private String itemId;

    @BeforeEach
    void setupInspection() throws Exception {
        assertThat(commentSnippetService.countSeededSnippets()).isGreaterThanOrEqualTo(35);

        adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String email = "defect.be06." + UUID.randomUUID() + "@acme.com";
        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Defect Inspector",
                                  "email": "%s",
                                  "role": "INSPECTOR",
                                  "temporary_password": "TempPassword1!"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());
        String tempToken = loginAs(email, "TempPassword1!");
        mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"current_password\":\"TempPassword1!\",\"new_password\":\"InspectorPass123!\"}"))
                .andExpect(status().isOk());
        inspectorToken = loginAs(email, "InspectorPass123!");

        MvcResult inspection = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"1 Defect Rd\",\"client_name\":\"Client\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        inspectionId = objectMapper.readTree(inspection.getResponse().getContentAsString()).get("id").asText();

        MvcResult sections = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections?expand[]=data.items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andReturn();
        itemId = objectMapper.readTree(sections.getResponse().getContentAsString())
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
    void creatingDefectMarksItemDeficientAndInspectionInProgress() throws Exception {
        mockMvc.perform(post("/v1/inspections/" + inspectionId + "/items/" + itemId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "severity": "SAFETY_HAZARD",
                                  "title": "Missing GFCI",
                                  "description": "No GFCI observed.",
                                  "recommendation": "Install GFCI protection."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(startsWith("def_")))
                .andExpect(jsonPath("$.object").value("defect"))
                .andExpect(jsonPath("$.severity").value("SAFETY_HAZARD"));

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections?expand[]=data.items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].status").value("DEFICIENT"))
                .andExpect(jsonPath("$.data[0].items[0].defect_count").value(1));

        mockMvc.perform(get("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.defect_counts.safety_hazard").value(1));

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/defects?expand[]=data.photos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].photos").isArray());
    }

    @Test
    void commentSnippetReadsForInspectorWritesBlockedForAdminOnly() throws Exception {
        mockMvc.perform(get("/v1/comment_snippets?section_key=electrical&limit=5")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("list"))
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(post("/v1/comment_snippets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "section_key": "general",
                                  "title": "Blocked",
                                  "default_severity": "MINOR",
                                  "description": "x",
                                  "recommendation": "y"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        String idemKey = "snippet-" + UUID.randomUUID();
        MvcResult adminCreate = mockMvc.perform(post("/v1/comment_snippets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "section_key": "general",
                                  "title": "Admin Snippet",
                                  "default_severity": "MONITOR",
                                  "description": "Monitor condition.",
                                  "recommendation": "Track over time."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(startsWith("snp_")))
                .andReturn();
        String snippetId = objectMapper.readTree(adminCreate.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/comment_snippets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "section_key": "general",
                                  "title": "Admin Snippet",
                                  "default_severity": "MONITOR",
                                  "description": "Monitor condition.",
                                  "recommendation": "Track over time."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"));

        mockMvc.perform(delete("/v1/comment_snippets/" + snippetId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }

    @Test
    void defectDeleteReturnsStripeDeletedObject() throws Exception {
        MvcResult create = mockMvc.perform(post("/v1/inspections/" + inspectionId + "/items/" + itemId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "severity": "MINOR",
                                  "title": "Cosmetic crack",
                                  "description": "Hairline crack observed.",
                                  "recommendation": "Monitor."
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String defectId = objectMapper.readTree(create.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/defects/" + defectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated crack note\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated crack note"));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId + "/defects/" + defectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("defect"))
                .andExpect(jsonPath("$.deleted").value(true));

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }
}