package com.homeinspection.checklist;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record DescriptorSchemaField(
        String key,
        String label,
        boolean multiSelect,
        List<String> options
) {
}