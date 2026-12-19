package com.homeinspection.pdf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PdfIntegrationTest extends AbstractIntegrationTest {

    static final GenericContainer<?> MINIO = new GenericContainer<>(
            DockerImageName.parse("cgr.dev/chainguard/minio:latest"))
            .withCommand("server", "/data", "--console-address", ":9001")
            .withEnv("MINIO_ROOT_USER", "minioadmin")
            .withEnv("MINIO_ROOT_PASSWORD", "minioadmin")
            .withExposedPorts(9000);

    static {
        MINIO.start();
    }

    @DynamicPropertySource
    static void configureStorage(DynamicPropertyRegistry registry) {
        String endpoint = "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000);
        registry.add("app.storage.internal-endpoint", () -> endpoint);
        registry.add("app.storage.public-endpoint", () -> endpoint);
        registry.add("app.storage.auto-create-bucket", () -> "true");
        registry.add("app.storage.bucket", () -> "home-inspection-media-test");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String inspectorToken;
    private String inspectionId;
    private String itemId;

    @BeforeEach
    void setup() throws Exception {
        Assumptions.assumeTrue(typstAvailable(), "typst CLI is required for PDF integration tests");

        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String email = "pdf.be08." + UUID.randomUUID() + "@acme.com";
        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "PDF Inspector",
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
                        .content("{\"property_address\":\"742 Evergreen Terrace\",\"client_name\":\"Client\"}"))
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

    @Test
    void pdfJobGeneratesReportDetectsStalenessAndDedupes() throws Exception {
        mockMvc.perform(post("/v1/inspections/" + inspectionId + "/items/" + itemId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "severity": "SAFETY_HAZARD",
                                  "title": "Panel hazard",
                                  "description": "Observed hazard.",
                                  "recommendation": "Licensed electrician."
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult submit = mockMvc.perform(post("/v1/inspections/" + inspectionId + "/pdf_jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mark_completed\": false}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id", startsWith("pdf_")))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        String jobId = objectMapper.readTree(submit.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/v1/inspections/" + inspectionId + "/pdf_jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mark_completed\": false}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(jobId));

        awaitSucceeded(jobId);

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf_jobs/" + jobId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.pdf_url", startsWith("http")))
                .andExpect(jsonPath("$.file_name", startsWith("Inspection-742-Evergreen-Terrace-")));

        MvcResult pdfStatus = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.has_pdf").value(true))
                .andExpect(jsonPath("$.is_outdated").value(false))
                .andReturn();
        String pdfUrl = objectMapper.readTree(pdfStatus.getResponse().getContentAsString()).get("pdf_url").asText();
        byte[] pdfBytes = java.net.URI.create(pdfUrl).toURL().openStream().readAllBytes();
        assertThat(new String(pdfBytes, 0, Math.min(5, pdfBytes.length), StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        MvcResult defects = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andReturn();
        String defectId = objectMapper.readTree(defects.getResponse().getContentAsString())
                .get("data").get(0).get("id").asText();

        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/defects/" + defectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Panel hazard updated\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.is_outdated").value(true));
    }

    private void awaitSucceeded(String jobId) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (System.nanoTime() < deadline) {
            MvcResult result = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf_jobs/" + jobId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
            String status = body.get("status").asText();
            if ("SUCCEEDED".equals(status)) {
                return;
            }
            if ("FAILED".equals(status)) {
                throw new AssertionError("PDF job failed: " + body.get("error_message").asText());
            }
            Thread.sleep(500);
        }
        throw new AssertionError("PDF job did not succeed within 90 seconds");
    }

    private static boolean typstAvailable() {
        try {
            Process process = new ProcessBuilder("typst", "--version").start();
            return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (Exception ex) {
            return false;
        }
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
}