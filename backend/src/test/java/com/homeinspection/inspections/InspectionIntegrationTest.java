package com.homeinspection.inspections;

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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InspectionIntegrationTest extends AbstractIntegrationTest {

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

    private String createInspectorWithToken(String adminToken, String email) throws Exception {
        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Inspector",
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
        return loginAs(email, "InspectorPass123!");
    }

    @Test
    void inspectorCreatesListsPatchesAndSoftDeletesDraftOnly() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String inspectorToken = createInspectorWithToken(adminToken, "alice.be04@acme.com");

        String idemKey = "inspection-create-" + UUID.randomUUID();
        MvcResult createResult = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "property_address": "742 Evergreen Terrace",
                                  "client_name": "Homer Simpson",
                                  "property_type": "SINGLE_FAMILY"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(startsWith("ins_")))
                .andExpect(jsonPath("$.object").value("inspection"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.inspector").isString())
                .andReturn();

        String inspectionId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "property_address": "742 Evergreen Terrace",
                                  "client_name": "Homer Simpson",
                                  "property_type": "SINGLE_FAMILY"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(inspectionId));

        mockMvc.perform(get("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("list"))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].progress.total_items").value(40));

        mockMvc.perform(patch("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("non_draft_delete_forbidden"));

        mockMvc.perform(patch("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DRAFT\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/v1/inspections/" + inspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("inspection"))
                .andExpect(jsonPath("$.deleted").value(true));

        mockMvc.perform(get("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void adminListsFiltersExpandsAndDeletesAnyInspection() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String bobToken = createInspectorWithToken(adminToken, "bob.be04@acme.com");
        String carolToken = createInspectorWithToken(adminToken, "carol.be04@acme.com");

        MvcResult bobCreate = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"Bob St\",\"client_name\":\"Bob Client\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String bobInspectionId = objectMapper.readTree(bobCreate.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + carolToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"Carol Ave\",\"client_name\":\"Carol Client\"}"))
                .andExpect(status().isCreated());

        MvcResult bobMe = mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andReturn();
        String bobUserId = objectMapper.readTree(bobMe.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/v1/inspections?search=Bob&expand[]=data.inspector&inspector=" + bobUserId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].inspector.object").value("user"))
                .andExpect(jsonPath("$.data[0].inspector.email").value("bob.be04@acme.com"));

        mockMvc.perform(get("/v1/inspections/" + bobInspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + carolToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(delete("/v1/inspections/" + bobInspectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));

        mockMvc.perform(get("/v1/inspections?inspector=" + bobUserId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void cursorPaginationReturnsHasMore() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String inspectorToken = createInspectorWithToken(adminToken, "cursor.be04@acme.com");

        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(post("/v1/inspections")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"property_address\":\"Addr " + i + "\",\"client_name\":\"Client " + i + "\"}"))
                    .andExpect(status().isCreated());
        }

        MvcResult page1 = mockMvc.perform(get("/v1/inspections?limit=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.has_more").value(true))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andReturn();

        JsonNode data = objectMapper.readTree(page1.getResponse().getContentAsString()).get("data");
        String cursor = data.get(1).get("id").asText();

        mockMvc.perform(get("/v1/inspections?limit=2&starting_after=" + cursor)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.has_more").value(false))
                .andExpect(jsonPath("$.data", hasSize(1)));
    }
}