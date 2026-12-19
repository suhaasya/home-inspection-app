package com.homeinspection.pdf;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

@Component
public class TypstVersionLogger implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TypstVersionLogger.class);

    private final TypstProperties typstProperties;

    public TypstVersionLogger(TypstProperties typstProperties) {
        this.typstProperties = typstProperties;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Process process = new ProcessBuilder(typstProperties.binary(), "--version")
                .redirectErrorStream(true)
                .start();
        boolean finished = process.waitFor(5, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            log.warn("Typst version check timed out for binary={}", typstProperties.binary());
            return;
        }
        if (process.exitValue() != 0) {
            log.warn("Typst version check failed for binary={} exit={}", typstProperties.binary(), process.exitValue());
            return;
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            log.info("Typst detected: {}", line != null ? line.trim() : "unknown");
        }
    }
}