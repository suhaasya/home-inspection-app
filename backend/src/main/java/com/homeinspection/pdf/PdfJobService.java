package com.homeinspection.pdf;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.inspections.InspectionAccessService;
import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.inspections.InspectionRepository;
import com.homeinspection.media.MediaStorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Set;

@Service
public class PdfJobService {

    private static final Set<PdfJobStatus> ACTIVE_STATUSES = EnumSet.of(
            PdfJobStatus.PENDING,
            PdfJobStatus.PROCESSING
    );

    private final InspectionAccessService accessService;
    private final InspectionRepository inspectionRepository;
    private final PdfJobRepository pdfJobRepository;
    private final PdfJobStore pdfJobStore;
    private final PdfJobWorker pdfJobWorker;
    private final MediaStorageService mediaStorageService;

    public PdfJobService(
            InspectionAccessService accessService,
            InspectionRepository inspectionRepository,
            PdfJobRepository pdfJobRepository,
            PdfJobStore pdfJobStore,
            PdfJobWorker pdfJobWorker,
            MediaStorageService mediaStorageService
    ) {
        this.accessService = accessService;
        this.inspectionRepository = inspectionRepository;
        this.pdfJobRepository = pdfJobRepository;
        this.pdfJobStore = pdfJobStore;
        this.pdfJobWorker = pdfJobWorker;
        this.mediaStorageService = mediaStorageService;
    }

    public PdfDtos.PdfJobResponse submitJob(
            String inspectionId,
            AuthenticatedUser currentUser,
            PdfDtos.CreatePdfJobRequest request
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        boolean markCompleted = request.markCompleted() == null || request.markCompleted();
        PdfJobStore.EnqueueResult enqueueResult = pdfJobStore.enqueueJob(inspection, currentUser, markCompleted);
        if (enqueueResult.created()) {
            pdfJobWorker.processAsync(enqueueResult.job().getId());
        }
        return toResponse(enqueueResult.job(), inspection);
    }

    @Transactional(readOnly = true)
    public PdfDtos.PdfJobResponse getJob(String inspectionId, String jobId, AuthenticatedUser currentUser) {
        accessService.requireAccess(inspectionId, currentUser);
        PdfJobEntity job = pdfJobRepository.findByIdAndInspectionId(jobId, inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such pdf job: " + jobId));
        InspectionEntity inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such inspection: " + inspectionId));
        return toResponse(job, inspection);
    }

    @Transactional(readOnly = true)
    public PdfDtos.InspectionPdfResponse getInspectionPdf(
            String inspectionId,
            AuthenticatedUser currentUser,
            boolean expandActiveJob
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        boolean hasPdf = inspection.getPdfStorageKey() != null && !inspection.getPdfStorageKey().isBlank();
        boolean isOutdated = hasPdf
                && inspection.getPdfGeneratedAt() != null
                && inspection.getUpdatedAt().isAfter(inspection.getPdfGeneratedAt());

        Object activeJob = null;
        PdfJobEntity active = pdfJobRepository.findFirstActiveForInspection(inspectionId, ACTIVE_STATUSES)
                .orElse(null);
        if (expandActiveJob && active != null) {
            activeJob = toResponse(active, inspection);
        }

        String pdfUrl = hasPdf ? mediaStorageService.generatePresignedGetUrl(inspection.getPdfStorageKey()) : null;
        String fileName = hasPdf
                ? PdfFileNames.forInspection(inspection.getPropertyAddress(), inspection.getInspectionDate())
                : null;

        return new PdfDtos.InspectionPdfResponse(
                "inspection_pdf",
                inspectionId,
                hasPdf,
                isOutdated,
                activeJob,
                pdfUrl,
                fileName,
                inspection.getPdfGeneratedAt()
        );
    }

    private PdfDtos.PdfJobResponse toResponse(PdfJobEntity job, InspectionEntity inspection) {
        boolean succeeded = job.getStatus() == PdfJobStatus.SUCCEEDED;
        String pdfUrl = succeeded && job.getStorageKey() != null
                ? mediaStorageService.generatePresignedGetUrl(job.getStorageKey())
                : null;
        String fileName = succeeded
                ? PdfFileNames.forInspection(inspection.getPropertyAddress(), inspection.getInspectionDate())
                : null;
        return new PdfDtos.PdfJobResponse(
                job.getId(),
                "pdf_job",
                inspection.getId(),
                job.getStatus(),
                job.isMarkCompleted(),
                pdfUrl,
                fileName,
                job.getFileSizeBytes(),
                job.getErrorMessage(),
                job.getCreatedAt(),
                job.getStartedAt(),
                job.getCompletedAt()
        );
    }
}