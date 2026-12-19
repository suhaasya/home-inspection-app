package com.homeinspection.contract;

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

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiContractIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void responsesExposeRequestIdPrefixedIdsAndEpochTimestamps() throws Exception {
        mockMvc.perform(get("/v1/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", startsWith("req_")))
                .andExpect(jsonPath("$.object").value("health"))
                .andExpect(jsonPath("$.created").value(greaterThan(1_700_000_000)));

        String adminToken = IntegrationTestSupport.login(
                mockMvc, objectMapper, "admin@homeinspection.local", "Admin123!");
        String inspectorToken = IntegrationTestSupport.onboardInspector(
                mockMvc, objectMapper, adminToken, "contract." + UUID.randomUUID() + "@acme.com");

        MvcResult create = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"1 Contract Way\",\"client_name\":\"Client\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Request-Id", startsWith("req_")))
                .andExpect(jsonPath("$.id", startsWith("ins_")))
                .andExpect(jsonPath("$.created").value(greaterThan(1_700_000_000)))
                .andExpect(jsonPath("$.updated").value(greaterThan(1_700_000_000)))
                .andReturn();

        String inspectionId = objectMapper.readTree(create.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/v1/inspections?limit=1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("list"))
                .andExpect(jsonPath("$.has_more").isBoolean())
                .andExpect(jsonPath("$.data[0].id", startsWith("ins_")));

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "?expand[]=bogus")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.type").value("invalid_request_error"))
                .andExpect(jsonPath("$.error.code").value("expand_invalid"))
                .andExpect(jsonPath("$.error.param").value("expand"))
                .andExpect(jsonPath("$.error.request_id", startsWith("req_")));
    }

    @Test
    void idempotencyReplayAndMismatchFollowContract() throws Exception {
        String adminToken = IntegrationTestSupport.login(
                mockMvc, objectMapper, "admin@homeinspection.local", "Admin123!");
        String inspectorToken = IntegrationTestSupport.onboardInspector(
                mockMvc, objectMapper, adminToken, "idem." + UUID.randomUUID() + "@acme.com");

        String idemKey = "contract-" + UUID.randomUUID();
        String body = "{\"property_address\":\"Idem Ln\",\"client_name\":\"Client\"}";

        MvcResult first = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        String inspectionId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.id").value(inspectionId));

        mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"Different\",\"client_name\":\"Client\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.type").value("idempotency_error"))
                .andExpect(jsonPath("$.error.code").value("idempotency_key_reused"));
    }

    @Test
    void deleteResponsesUseDeletedEnvelope() throws Exception {
        String adminToken = IntegrationTestSupport.login(
                mockMvc, objectMapper, "admin@homeinspection.local", "Admin123!");
        String inspectorToken = IntegrationTestSupport.onboardInspector(
                mockMvc, objectMapper, adminToken, "del." + UUID.randomUUID() + "@acme.com");

        MvcResult create = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"Delete Me\",\"client_name\":\"Client\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode inspection = objectMapper.readTree(create.getResponse().getContentAsString());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                        "/v1/inspections/" + inspection.get("id").asText())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("inspection"))
                .andExpect(jsonPath("$.deleted").value(true));
    }
}