package com.homeinspection.photos;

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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PhotoIntegrationTest extends AbstractIntegrationTest {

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

    private String inspectorToken;
    private String inspectionId;
    private String itemId;

    @BeforeEach
    void setup() throws Exception {
        String adminToken = loginAs("admin@homeinspection.local", "Admin123!");
        String email = "photo.be07." + UUID.randomUUID() + "@acme.com";
        mockMvc.perform(post("/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Photo Inspector",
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
                        .content("{\"property_address\":\"1 Photo Ln\",\"client_name\":\"Client\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        inspectionId = objectMapper.readTree(inspection.getResponse().getContentAsString()).get("id").asText();

        MvcResult sections = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/sections?expand[]=data.items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode firstItem = objectMapper.readTree(sections.getResponse().getContentAsString())
                .get("data").get(0).get("items").get(0);
        itemId = firstItem.get("id").asText();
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
    void coverDefectAndItemPhotosWithCapsExpandAndIdempotency() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "shot.png",
                "image/png",
                MINIMAL_PNG
        );

        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/cover_photo")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cover_photo_url", startsWith("http")))
                .andExpect(jsonPath("$.id").value(inspectionId));

        String idemKey = "cover-" + UUID.randomUUID();
        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/cover_photo")
                        .file(new MockMultipartFile("file", "shot2.png", "image/png", MINIMAL_PNG))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/cover_photo")
                        .file(new MockMultipartFile("file", "shot2.png", "image/png", MINIMAL_PNG))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .header("Idempotency-Key", idemKey))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"));

        MvcResult defectResult = mockMvc.perform(post("/v1/inspections/" + inspectionId + "/items/" + itemId + "/defects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "severity": "MINOR",
                                  "title": "Crack",
                                  "description": "Seen",
                                  "recommendation": "Monitor"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String defectId = objectMapper.readTree(defectResult.getResponse().getContentAsString()).get("id").asText();

        MvcResult photoUpload = mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/photos")
                        .file(file)
                        .param("defect_id", defectId)
                        .param("caption", "East wall")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", startsWith("pho_")))
                .andExpect(jsonPath("$.object").value("photo"))
                .andExpect(jsonPath("$.image_url", startsWith("http")))
                .andExpect(jsonPath("$.defect").value(defectId))
                .andExpect(jsonPath("$.item").value(nullValue()))
                .andReturn();
        String photoId = objectMapper.readTree(photoUpload.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/v1/inspections/" + inspectionId + "/photos/" + photoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caption\":\"Updated\",\"sort_order\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caption").value("Updated"))
                .andExpect(jsonPath("$.sort_order").value(2));

        mockMvc.perform(get("/v1/inspections/" + inspectionId + "/defects?expand[]=data.photos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].photos", hasSize(1)))
                .andExpect(jsonPath("$.data[0].photos[0].id").value(photoId));

        for (int i = 1; i < 6; i++) {
            mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/photos")
                            .file(new MockMultipartFile("file", "d" + i + ".png", "image/png", MINIMAL_PNG))
                            .param("defect_id", defectId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/photos")
                        .file(new MockMultipartFile("file", "overflow.png", "image/png", MINIMAL_PNG))
                        .param("defect_id", defectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("photo_limit_exceeded"));

        for (int i = 0; i < 4; i++) {
            mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/photos")
                            .file(new MockMultipartFile("file", "i" + i + ".png", "image/png", MINIMAL_PNG))
                            .param("item_id", itemId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/photos")
                        .file(new MockMultipartFile("file", "item-overflow.png", "image/png", MINIMAL_PNG))
                        .param("item_id", itemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("photo_limit_exceeded"));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId + "/photos/" + photoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true))
                .andExpect(jsonPath("$.object").value("photo"));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId + "/cover_photo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.object").value("cover_photo"))
                .andExpect(jsonPath("$.id").value(inspectionId));

        mockMvc.perform(delete("/v1/inspections/" + inspectionId + "/defects/" + defectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidFileType() throws Exception {
        MockMultipartFile bad = new MockMultipartFile("file", "x.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/v1/inspections/" + inspectionId + "/cover_photo")
                        .file(bad)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("invalid_file_type"));
    }
}