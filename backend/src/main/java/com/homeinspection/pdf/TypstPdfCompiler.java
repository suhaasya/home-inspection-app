package com.homeinspection.pdf;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Component
public class TypstPdfCompiler {

    private final TypstProperties typstProperties;

    public TypstPdfCompiler(TypstProperties typstProperties) {
        this.typstProperties = typstProperties;
    }

    public void prepareJobDirectory(Path jobDir) throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource template = resolver.getResource("classpath:templates/typst/inspection-report.typ");
        try (InputStream inputStream = template.getInputStream()) {
            Files.copy(inputStream, jobDir.resolve("inspection-report.typ"));
        }

        Path fontsDir = jobDir.resolve("fonts");
        Files.createDirectories(fontsDir);
        Resource[] fonts;
        try {
            fonts = resolver.getResources("classpath:templates/typst/fonts/*");
        } catch (IOException ex) {
            fonts = new Resource[0];
        }
        for (Resource font : fonts) {
            if (!font.isReadable() || font.getFilename() == null || font.getFilename().startsWith(".")) {
                continue;
            }
            try (InputStream inputStream = font.getInputStream()) {
                Files.copy(inputStream, fontsDir.resolve(font.getFilename()));
            }
        }
    }

    public void compile(Path jobDir) throws IOException, InterruptedException, PdfCompilationException {
        Path fontsDir = jobDir.resolve("fonts");
        ProcessBuilder processBuilder = new ProcessBuilder(
                typstProperties.binary(),
                "compile",
                "--root",
                jobDir.toString(),
                "--font-path",
                fontsDir.toString(),
                "inspection-report.typ",
                "output.pdf"
        );
        processBuilder.directory(jobDir.toFile());
        processBuilder.redirectErrorStream(true);
        Process process = processBuilder.start();
        boolean finished = process.waitFor(typstProperties.timeoutSeconds(), TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw new PdfCompilationException(
                    "PDF compilation timed out after " + typstProperties.timeoutSeconds() + "s."
            );
        }
        byte[] output = process.getInputStream().readAllBytes();
        String logText = new String(output, StandardCharsets.UTF_8);
        if (process.exitValue() != 0) {
            throw new PdfCompilationException(truncate(logText, 480));
        }
        if (!Files.isRegularFile(jobDir.resolve("output.pdf"))) {
            throw new PdfCompilationException("Typst did not produce output.pdf.");
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value != null ? value : "PDF compilation failed.";
        }
        return value.substring(0, maxLength);
    }

    public static class PdfCompilationException extends Exception {
        public PdfCompilationException(String message) {
            super(message);
        }
    }
}