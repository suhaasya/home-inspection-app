package com.homeinspection.checklist;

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
@Table(name = "inspection_items")
public class InspectionItemEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private InspectionSectionEntity section;

    @Column(length = 160, nullable = false)
    private String title;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private InspectionItemStatus status;

    @Column(name = "not_inspected_reason", length = 500)
    private String notInspectedReason;

    @Column(name = "is_custom", nullable = false)
    private boolean custom;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InspectionItemEntity() {
    }

    public InspectionItemEntity(
            String id,
            InspectionSectionEntity section,
            String title,
            int sortOrder,
            boolean custom,
            Instant now
    ) {
        this.id = id;
        this.section = section;
        this.title = title;
        this.sortOrder = sortOrder;
        this.custom = custom;
        this.updatedAt = now;
    }

    public String getId() {
        return id;
    }

    public InspectionSectionEntity getSection() {
        return section;
    }

    public String getTitle() {
        return title;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public InspectionItemStatus getStatus() {
        return status;
    }

    public String getNotInspectedReason() {
        return notInspectedReason;
    }

    public boolean isCustom() {
        return custom;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void applyStatus(InspectionItemStatus newStatus, String notInspectedReason, Instant now) {
        this.status = newStatus;
        if (newStatus == InspectionItemStatus.NOT_INSPECTED) {
            this.notInspectedReason = notInspectedReason;
        } else {
            this.notInspectedReason = null;
        }
        this.updatedAt = now;
    }
}