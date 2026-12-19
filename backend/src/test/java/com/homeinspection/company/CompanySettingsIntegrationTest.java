package com.homeinspection.company;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CompanySettingsIntegrationTest extends AbstractIntegrationTest {

    private static final byte[] MINIMAL_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x02, 0x00, 0x00, 0x00, (byte) 0x90, 0x77, 0x53,
            (byte) 0xDE, 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
            0x54, 0x08, (byte) 0xD7, 0x63, (byte) 0xF8, (byte) 0xCF,
            (byte) 0xC0, 0x00, 0x00, 0x03, 0x01, 0x01, 0x00, 0x18,
            (byte) 0xDD, (byte) 0x8D, (byte) 0xB4, 0x00, 0x00, 0x00,
            0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE, 0x42, 0x60,
            (byte) 0x82
    };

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

    private String adminToken;

    @BeforeEach
    void loginAdmin() throws Exception {
        adminToken = loginAs("admin@homeinspection.local", "Admin123!");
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

    private String createInspectorToken() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Inspector BE03",
                                  "email": "inspector.be03@acme.com",
                                  "role": "INSPECTOR",
                                  "temporary_password": "TempPassword1!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String tempToken = loginAs("inspector.be03@acme.com", "TempPassword1!");
        mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"current_password\":\"TempPassword1!\",\"new_password\":\"InspectorPass123!\"}"))
                .andExpect(status().isOk());
        return loginAs("inspector.be03@acme.com", "InspectorPass123!");
    }

    @Test
    void adminUpdatesSettingsUploadsAndDeletesLogoWithExpandAndIdempotency() throws Exception {
        mockMvc.perform(get("/v1/company_settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(startsWith("cmp_")))
                .andExpect(jsonPath("$.object").value("company_settings"))
                .andExpect(jsonPath("$.company_name").value("Home Inspection Services"))
                .andExpect(jsonPath("$.logo_url").value(nullValue()))
                .andExpect(jsonPath("$.default_disclaimer").isString());

        MvcResult adminMe = mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        String adminId = objectMapper.readTree(adminMe.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/v1/company_settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "company_name": "Acme Inspections",
                                  "phone": "+1-555-0190",
                                  "email": "info@acmeinspect.com",
                                  "website": "https://acmeinspect.com",
                                  "default_disclaimer": "Custom disclaimer text for tests."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company_name").value("Acme Inspections"))
                .andExpect(jsonPath("$.email").value("info@acmeinspect.com"))
                .andExpect(jsonPath("$.updated_by").value(adminId));

        MockMultipartFile logo = new MockMultipartFile(
                "file",
                "logo.png",
                "image/png",
                MINIMAL_PNG
        );
        String idemKey = "logo-upload-" + UUID.randomUUID();

        MvcResult uploadResult = mockMvc.perform(multipart("/v1/company_settings/logo").file(logo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logo_url").value(notNullValue()))
                .andReturn();

        JsonNode uploaded = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
        String firstLogoUrl = uploaded.get("logo_url").asText();
        assertThat(firstLogoUrl).contains("home-inspection-media-test");

        mockMvc.perform(multipart("/v1/company_settings/logo").file(logo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.logo_url").value(firstLogoUrl));

        mockMvc.perform(get("/v1/company_settings?expand[]=updated_by")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated_by.id").value(adminId))
                .andExpect(jsonPath("$.updated_by.object").value("user"));

        mockMvc.perform(delete("/v1/company_settings/logo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logo_url").value(nullValue()));
    }

    @Test
    void inspectorCanReadButCannotMutateCompanySettings() throws Exception {
        String inspectorToken = createInspectorToken();

        mockMvc.perform(get("/v1/company_settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("company_settings"));

        mockMvc.perform(put("/v1/company_settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "company_name": "Blocked",
                                  "default_disclaimer": "noop"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        MockMultipartFile logo = new MockMultipartFile("file", "logo.png", "image/png", MINIMAL_PNG);
        mockMvc.perform(multipart("/v1/company_settings/logo").file(logo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));

        mockMvc.perform(delete("/v1/company_settings/logo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.type").value("permission_error"));
    }

    @Test
    void invalidLogoUploadsReturnStripeInvalidRequestErrors() throws Exception {
        byte[] tooLarge = new byte[(int) (5L * 1024 * 1024) + 1];
        tooLarge[0] = (byte) 0xFF;
        tooLarge[1] = (byte) 0xD8;
        tooLarge[2] = (byte) 0xFF;
        MockMultipartFile oversized = new MockMultipartFile("file", "big.jpg", "image/jpeg", tooLarge);

        mockMvc.perform(multipart("/v1/company_settings/logo").file(oversized)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.type").value("invalid_request_error"))
                .andExpect(jsonPath("$.error.code").value("file_too_large"))
                .andExpect(jsonPath("$.error.param").value("file"));

        MockMultipartFile notImage = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "not an image".getBytes()
        );
        mockMvc.perform(multipart("/v1/company_settings/logo").file(notImage)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("invalid_file_type"))
                .andExpect(jsonPath("$.error.param").value("file"));
    }
}