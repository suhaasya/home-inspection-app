package com.homeinspection.checklist;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.homeinspection.inspections.InspectionDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ChecklistDtos {

    private ChecklistDtos() {
    }

    public record PatchSectionRequest(
            Map<String, List<String>> descriptors,
            String notes
    ) {
    }

    public record PatchItemRequest(
            InspectionItemStatus status,
            @Size(max = 500) String notInspectedReason
    ) {
    }

    public record CreateCustomItemRequest(
            @NotBlank @Size(max = 160) String title
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SectionListResponse(
            String id,
            String object,
            String inspection,
            String sectionKey,
            String title,
            int sortOrder,
            InspectionDtos.ProgressSummary progress,
            InspectionDtos.DefectCounts defectCounts,
            boolean hasNotes,
            List<ItemResponse> items,
            Instant updated
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SectionDetailResponse(
            String id,
            String object,
            String inspection,
            String sectionKey,
            String title,
            int sortOrder,
            List<DescriptorSchemaField> descriptorSchema,
            Map<String, List<String>> descriptors,
            String notes,
            InspectionDtos.ProgressSummary progress,
            InspectionDtos.DefectCounts defectCounts,
            boolean hasNotes,
            List<ItemResponse> items,
            Instant updated
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ItemResponse(
            String id,
            String object,
            String section,
            String title,
            int sortOrder,
            InspectionItemStatus status,
            String notInspectedReason,
            boolean isCustom,
            int defectCount,
            List<Object> defects,
            List<Object> photos,
            Instant updated
    ) {
    }

    public record ItemPatchResponse(
            String id,
            String object,
            String section,
            String title,
            int sortOrder,
            InspectionItemStatus status,
            String notInspectedReason,
            boolean isCustom,
            int defectCount,
            Instant updated,
            InspectionDtos.ProgressSummary sectionProgress
    ) {
    }
}