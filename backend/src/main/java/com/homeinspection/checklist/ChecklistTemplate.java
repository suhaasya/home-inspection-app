package com.homeinspection.checklist;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ChecklistTemplate(int version, List<TemplateSection> sections) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record TemplateSection(
            String sectionKey,
            String title,
            int sortOrder,
            List<DescriptorSchemaField> descriptorSchema,
            List<TemplateItem> items
    ) {
    }

    public record TemplateItem(String title, int sortOrder) {
    }
}