package com.homeinspection.inspections;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class InspectionDtos {

    private InspectionDtos() {
    }

    public record CreateInspectionRequest(
            @NotBlank @Size(max = 300) String propertyAddress,
            PropertyType propertyType,
            Integer yearBuilt,
            Integer sqFt,
            LocalDate inspectionDate,
            @Size(max = 120) String weather,
            @Valid InspectionUtilities utilities,
            @NotBlank @Size(max = 120) String clientName,
            @Size(max = 255) String clientEmail,
            @Size(max = 40) String clientPhone,
            @Size(max = 120) String agentName,
            @Size(max = 255) String agentEmail,
            @Size(max = 40) String agentPhone
    ) {
    }

    public record PatchInspectionRequest(
            InspectionStatus status,
            @Size(max = 300) String propertyAddress,
            PropertyType propertyType,
            Integer yearBuilt,
            Integer sqFt,
            LocalDate inspectionDate,
            @Size(max = 120) String weather,
            @Valid InspectionUtilities utilities,
            @Size(max = 120) String clientName,
            @Size(max = 255) String clientEmail,
            @Size(max = 40) String clientPhone,
            @Size(max = 120) String agentName,
            @Size(max = 255) String agentEmail,
            @Size(max = 40) String agentPhone
    ) {
    }

    public record ProgressSummary(int completedItems, int totalItems) {
        public static ProgressSummary empty() {
            return new ProgressSummary(0, 0);
        }
    }

    public record DefectCounts(int safetyHazard, int major, int minor, int monitor) {
        public static DefectCounts empty() {
            return new DefectCounts(0, 0, 0, 0);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InspectionResponse(
            String id,
            String object,
            InspectionStatus status,
            String propertyAddress,
            PropertyType propertyType,
            Integer yearBuilt,
            Integer sqFt,
            LocalDate inspectionDate,
            String weather,
            InspectionUtilities utilities,
            String clientName,
            String clientEmail,
            String clientPhone,
            String agentName,
            String agentEmail,
            String agentPhone,
            Object inspector,
            String coverPhotoUrl,
            String pdfUrl,
            Instant pdfGenerated,
            ProgressSummary progress,
            DefectCounts defectCounts,
            Object sections,
            Instant created,
            Instant updated
    ) {
    }
}