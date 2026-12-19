package com.homeinspection.pdf;

import java.time.Instant;

public final class PdfDtos {

    private PdfDtos() {
    }

    public record CreatePdfJobRequest(Boolean markCompleted) {
    }

    public record PdfJobResponse(
            String id,
            String object,
            String inspection,
            PdfJobStatus status,
            boolean markCompleted,
            String pdfUrl,
            String fileName,
            Long fileSizeBytes,
            String errorMessage,
            Instant created,
            Instant startedAt,
            Instant completedAt
    ) {
    }

    public record InspectionPdfResponse(
            String object,
            String inspection,
            boolean hasPdf,
            boolean isOutdated,
            Object activeJob,
            String pdfUrl,
            String fileName,
            Instant generatedAt
    ) {
    }
}