package com.homeinspection.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public final class IntegrationTestSupport {

    public static final byte[] MINIMAL_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4, (byte) 0x89,
            0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
            0x78, (byte) 0x9C, 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
            0x0D, 0x0A, 0x2D, (byte) 0xB4,
            0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE, 0x42, 0x60, (byte) 0x82
    };

    private IntegrationTestSupport() {
    }

    public static String login(MockMvc mockMvc, ObjectMapper objectMapper, String email, String password)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("access_token").asText();
    }

    public static String onboardInspector(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            String adminToken,
            String email
    ) throws Exception {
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
        String tempToken = login(mockMvc, objectMapper, email, "TempPassword1!");
        mockMvc.perform(post("/v1/auth/change_password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tempToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"current_password\":\"TempPassword1!\",\"new_password\":\"InspectorPass123!\"}"))
                .andExpect(status().isOk());
        return login(mockMvc, objectMapper, email, "InspectorPass123!");
    }

    public static String userId(MockMvc mockMvc, ObjectMapper objectMapper, String bearerToken) throws Exception {
        MvcResult me = mockMvc.perform(get("/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(me.getResponse().getContentAsString()).get("id").asText();
    }

    public static JsonNode awaitPdfJobSucceeded(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            String inspectionId,
            String jobId,
            String bearerToken,
            long timeoutSeconds
    ) throws Exception {
        long deadlineNanos = System.nanoTime() + timeoutSeconds * 1_000_000_000L;
        while (System.nanoTime() < deadlineNanos) {
            MvcResult result = mockMvc.perform(get("/v1/inspections/" + inspectionId + "/pdf_jobs/" + jobId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
            String status = body.get("status").asText();
            if ("SUCCEEDED".equals(status)) {
                return body;
            }
            if ("FAILED".equals(status)) {
                throw new AssertionError("PDF job failed: " + body.get("error_message").asText());
            }
            Thread.sleep(500);
        }
        throw new AssertionError("PDF job did not succeed within " + timeoutSeconds + " seconds");
    }
}