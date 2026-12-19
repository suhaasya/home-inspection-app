package com.homeinspection.pdf;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.inspections.InspectionRepository;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

@Component
public class PdfJobStore {

    private static final Set<PdfJobStatus> ACTIVE_STATUSES = EnumSet.of(
            PdfJobStatus.PENDING,
            PdfJobStatus.PROCESSING
    );

    private final PdfJobRepository pdfJobRepository;
    private final InspectionRepository inspectionRepository;
    private final UserRepository userRepository;
    private final PrefixedIdGenerator idGenerator;

    public PdfJobStore(
            PdfJobRepository pdfJobRepository,
            InspectionRepository inspectionRepository,
            UserRepository userRepository,
            PrefixedIdGenerator idGenerator
    ) {
        this.pdfJobRepository = pdfJobRepository;
        this.inspectionRepository = inspectionRepository;
        this.userRepository = userRepository;
        this.idGenerator = idGenerator;
    }

    public record EnqueueResult(PdfJobEntity job, boolean created) {
    }

    @Transactional
    public EnqueueResult enqueueJob(
            InspectionEntity inspection,
            AuthenticatedUser currentUser,
            boolean markCompleted
    ) {
        PdfJobEntity existing = pdfJobRepository.findFirstActiveForInspection(inspection.getId(), ACTIVE_STATUSES)
                .orElse(null);
        if (existing != null) {
            return new EnqueueResult(existing, false);
        }

        UserEntity requester = userRepository.findById(currentUser.id())
                .orElseThrow(() -> ApiException.notFound("No such user: " + currentUser.id()));
        PdfJobEntity job = new PdfJobEntity(
                idGenerator.generate(IdPrefix.PDF),
                inspection,
                requester,
                PdfJobStatus.PENDING,
                markCompleted,
                Instant.now()
        );
        return new EnqueueResult(pdfJobRepository.save(job), true);
    }

    @Transactional
    public void markProcessing(String jobId, Instant startedAt) {
        PdfJobEntity job = pdfJobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("No such pdf job: " + jobId));
        job.markProcessing(startedAt);
        pdfJobRepository.save(job);
    }

    @Transactional
    public String markSucceeded(
            String jobId,
            String storageKey,
            long fileSizeBytes,
            Instant completedAt
    ) {
        PdfJobEntity job = pdfJobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("No such pdf job: " + jobId));
        job.markSucceeded(storageKey, fileSizeBytes, completedAt);
        pdfJobRepository.save(job);

        InspectionEntity inspection = inspectionRepository.findById(job.getInspection().getId())
                .orElseThrow(() -> ApiException.notFound("No such inspection: " + job.getInspection().getId()));
        String previousKey = inspection.applySuccessfulPdfGeneration(
                storageKey,
                completedAt,
                job.isMarkCompleted()
        );
        inspectionRepository.save(inspection);
        return previousKey;
    }

    @Transactional
    public void markFailed(String jobId, String errorMessage, Instant completedAt) {
        PdfJobEntity job = pdfJobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("No such pdf job: " + jobId));
        job.markFailed(errorMessage, completedAt);
        pdfJobRepository.save(job);
    }

}