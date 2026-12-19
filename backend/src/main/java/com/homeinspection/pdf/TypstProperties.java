package com.homeinspection.pdf;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.typst")
public record TypstProperties(String binary, int timeoutSeconds) {
}