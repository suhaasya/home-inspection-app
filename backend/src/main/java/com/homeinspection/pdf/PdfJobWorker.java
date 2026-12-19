package com.homeinspection.pdf;

import com.homeinspection.media.MediaStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;

@Service
public class PdfJobWorker {

    private static final Logger log = LoggerFactory.getLogger(PdfJobWorker.class);

    private final PdfJobRepository pdfJobRepository;
    private final PdfJobStore pdfJobStore;
    private final PdfDataAssembler pdfDataAssembler;
    private final TypstPdfCompiler typstPdfCompiler;
    private final MediaStorageService mediaStorageService;

    public PdfJobWorker(
            PdfJobRepository pdfJobRepository,
            PdfJobStore pdfJobStore,
            PdfDataAssembler pdfDataAssembler,
            TypstPdfCompiler typstPdfCompiler,
            MediaStorageService mediaStorageService
    ) {
        this.pdfJobRepository = pdfJobRepository;
        this.pdfJobStore = pdfJobStore;
        this.pdfDataAssembler = pdfDataAssembler;
        this.typstPdfCompiler = typstPdfCompiler;
        this.mediaStorageService = mediaStorageService;
    }

    @Async("pdfTaskExecutor")
    public void processAsync(String jobId) {
        PdfJobEntity job = pdfJobRepository.findByIdWithInspection(jobId).orElse(null);
        if (job == null) {
            return;
        }
        String inspectionId = job.getInspection().getId();
        pdfJobStore.markProcessing(jobId, Instant.now());

        Path jobDir = Path.of(System.getProperty("java.io.tmpdir"), "pdf-job-" + jobId);
        try {
            Files.createDirectories(jobDir);
            pdfDataAssembler.writeWorkspace(inspectionId, jobDir);
            typstPdfCompiler.prepareJobDirectory(jobDir);
            typstPdfCompiler.compile(jobDir);

            Path outputPdf = jobDir.resolve("output.pdf");
            long fileSize = Files.size(outputPdf);
            String storageKey = "inspections/" + inspectionId + "/reports/" + jobId + ".pdf";
            try (InputStream inputStream = Files.newInputStream(outputPdf)) {
                mediaStorageService.upload(storageKey, inputStream, "application/pdf", fileSize);
            }

            String previousKey = pdfJobStore.markSucceeded(jobId, storageKey, fileSize, Instant.now());
            mediaStorageService.deleteQuietly(previousKey);
        } catch (Exception ex) {
            log.warn("PDF job {} failed", jobId, ex);
            pdfJobStore.markFailed(jobId, safeErrorMessage(ex), Instant.now());
        } finally {
            deleteRecursively(jobDir);
        }
    }

    private static String safeErrorMessage(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return "PDF generation failed.";
        }
        return message.length() <= 500 ? message : message.substring(0, 500);
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ioEx) {
                    log.warn("Failed to delete {}", path, ioEx);
                }
            });
        } catch (IOException ex) {
            log.warn("Failed to clean temp dir {}", root, ex);
        }
    }
}