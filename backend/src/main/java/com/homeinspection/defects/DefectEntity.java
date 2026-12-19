package com.homeinspection.defects;

import com.homeinspection.checklist.InspectionItemEntity;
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
@Table(name = "defects")
public class DefectEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private InspectionItemEntity item;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private DefectSeverity severity;

    @Column(length = 160, nullable = false)
    private String title;

    @Column(length = 160)
    private String location;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DefectEntity() {
    }

    public DefectEntity(
            String id,
            InspectionItemEntity item,
            DefectSeverity severity,
            String title,
            String location,
            String description,
            String recommendation,
            int sortOrder,
            Instant now
    ) {
        this.id = id;
        this.item = item;
        this.severity = severity;
        this.title = title;
        this.location = location;
        this.description = description;
        this.recommendation = recommendation;
        this.sortOrder = sortOrder;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public String getId() {
        return id;
    }

    public InspectionItemEntity getItem() {
        return item;
    }

    public DefectSeverity getSeverity() {
        return severity;
    }

    public String getTitle() {
        return title;
    }

    public String getLocation() {
        return location;
    }

    public String getDescription() {
        return description;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void applyPatch(
            DefectSeverity severity,
            String title,
            String location,
            String description,
            String recommendation,
            Instant now
    ) {
        if (severity != null) {
            this.severity = severity;
        }
        if (title != null) {
            this.title = title;
        }
        if (location != null) {
            this.location = location;
        }
        if (description != null) {
            this.description = description;
        }
        if (recommendation != null) {
            this.recommendation = recommendation;
        }
        this.updatedAt = now;
    }
}