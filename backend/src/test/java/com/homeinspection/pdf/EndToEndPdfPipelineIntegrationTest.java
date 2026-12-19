package com.homeinspection.pdf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import com.homeinspection.support.IntegrationTestSupport;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EndToEndPdfPipelineIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullInspectionToPdfPipelineMarksOutdatedAfterEdits() throws Exception {
        Assumptions.assumeTrue(typstAvailable(), "typst CLI is required for PDF pipeline test");

        String adminToken = IntegrationTestSupport.login(
                mockMvc, objectMapper, "admin@homeinspection.local", "Admin123!");
        String inspectorToken = IntegrationTestSupport.onboardInspector(
                mockMvc, objectMapper, adminToken, "e2e.pdf." + UUID.randomUUID() + "@acme.com");

        MvcResult inspection = mockMvc.perform(post("/v1/inspections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"property_address\":\"99 Pipeline Rd\",\"client_name\":\"Client\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String inspectionId = objectMapper.readTree(inspection.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(10)));

        MvcResult sections = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections?expand[]=data.items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode firstItem = objectMapper.readTree(sections.getResponse().getContentAsString())
                .get("data").get(0).get("items").get(0);
        String itemId = firstItem.get("id").asText();

        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/items/" + itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INSPECTED\"}"))
                .andExpect(status().isOk());

        MvcResult hazard = mockMvc.perform(post("/v1/inspections/" + inspectionId + "/items/" + itemId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "severity": "SAFETY_HAZARD",
                                  "title": "Hazard",
                                  "description": "Observed",
                                  "recommendation": "Repair"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", startsWith("def_")))
                .andReturn();
        String hazardId = objectMapper.readTree(hazard.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/inspections/" + inspectionId + "/items/" + itemId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "severity": "MINOR",
                                  "title": "Minor",
                                  "description": "Cosmetic",
                                  "recommendation": "Monitor"
                                }
                                """))
                .andExpect(status().isCreated());

        MockMultipartFile photo = new MockMultipartFile(
                "file",
                "annotated.png",
                "image/png",
                IntegrationTestSupport.MINIMAL_PNG
        );
        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/photos")
                        .file(photo)
                        .param("defect_id", hazardId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", startsWith("pho_")));

        MvcResult submit = mockMvc.perform(post("/v1/inspections/" + inspectionId + "/pdf_jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mark_completed\": false}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id", startsWith("pdf_")))
                .andReturn();
        String jobId = objectMapper.readTree(submit.getResponse().getContentAsString()).get("id").asText();

        JsonNode succeeded = IntegrationTestSupport.awaitPdfJobSucceeded(
                mockMvc, objectMapper, inspectionId, jobId, inspectorToken, 90);

        byte[] pdfBytes = java.net.URI.create(succeeded.get("pdf_url").asText())
                .toURL()
                .openStream()
                .readAllBytes();
        assertThat(new String(pdfBytes, 0, Math.min(5, pdfBytes.length), StandardCharsets.US_ASCII))
                .isEqualTo("%PDF-");

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.has_pdf").value(true))
                .andExpect(jsonPath("$.is_outdated").value(false));

        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/defects/" + hazardId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hazard updated\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.is_outdated").value(true));
    }

    private static boolean typstAvailable() {
        try {
            Process process = new ProcessBuilder("typst", "--version").start();
            return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (Exception ex) {
            return false;
        }
    }
}