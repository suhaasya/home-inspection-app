package com.homeinspection.defects;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class DefectDtos {

    private DefectDtos() {
    }

    public record CreateDefectRequest(
            @NotNull DefectSeverity severity,
            @NotBlank @Size(max = 160) String title,
            @Size(max = 160) String location,
            @NotBlank String description,
            @NotBlank String recommendation
    ) {
    }

    public record PatchDefectRequest(
            DefectSeverity severity,
            @Size(max = 160) String title,
            @Size(max = 160) String location,
            String description,
            String recommendation
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DefectResponse(
            String id,
            String object,
            String inspection,
            String item,
            DefectSeverity severity,
            String title,
            String location,
            String description,
            String recommendation,
            List<Object> photos,
            Instant created,
            Instant updated
    ) {
    }
}