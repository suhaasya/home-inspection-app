package com.homeinspection.pdf;

import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.users.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "pdf_jobs")
public class PdfJobEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private InspectionEntity inspection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
    private UserEntity requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private PdfJobStatus status;

    @Column(name = "mark_completed", nullable = false)
    private boolean markCompleted;

    @Column(name = "storage_key", length = 512)
    private String storageKey;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected PdfJobEntity() {
    }

    public PdfJobEntity(
            String id,
            InspectionEntity inspection,
            UserEntity requestedBy,
            PdfJobStatus status,
            boolean markCompleted,
            Instant createdAt
    ) {
        this.id = id;
        this.inspection = inspection;
        this.requestedBy = requestedBy;
        this.status = status;
        this.markCompleted = markCompleted;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public InspectionEntity getInspection() {
        return inspection;
    }

    public UserEntity getRequestedBy() {
        return requestedBy;
    }

    public PdfJobStatus getStatus() {
        return status;
    }

    public boolean isMarkCompleted() {
        return markCompleted;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void markProcessing(Instant startedAt) {
        this.status = PdfJobStatus.PROCESSING;
        this.startedAt = startedAt;
    }

    public void markSucceeded(String storageKey, long fileSizeBytes, Instant completedAt) {
        this.status = PdfJobStatus.SUCCEEDED;
        this.storageKey = storageKey;
        this.fileSizeBytes = fileSizeBytes;
        this.completedAt = completedAt;
        this.errorMessage = null;
    }

    public void markFailed(String errorMessage, Instant completedAt) {
        this.status = PdfJobStatus.FAILED;
        this.errorMessage = errorMessage;
        this.completedAt = completedAt;
    }
}