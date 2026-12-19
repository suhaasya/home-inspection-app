package com.homeinspection.checklist;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

@Component
public class ChecklistTemplateLoader {

    private static final String TEMPLATE_PATH = "templates/checklist-v1.json";

    private final ChecklistTemplate template;

    public ChecklistTemplateLoader(ObjectMapper objectMapper) {
        try (InputStream is = new ClassPathResource(TEMPLATE_PATH).getInputStream()) {
            this.template = objectMapper.readValue(is, ChecklistTemplate.class);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load checklist template: " + TEMPLATE_PATH, ex);
        }
    }

    public ChecklistTemplate template() {
        return template;
    }
}