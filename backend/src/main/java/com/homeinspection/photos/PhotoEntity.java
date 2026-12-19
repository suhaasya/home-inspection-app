package com.homeinspection.photos;

import com.homeinspection.checklist.InspectionItemEntity;
import com.homeinspection.defects.DefectEntity;
import com.homeinspection.inspections.InspectionEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "photos")
public class PhotoEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private InspectionEntity inspection;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defect_id")
    private DefectEntity defect;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id")
    private InspectionItemEntity item;

    @Column(name = "storage_key", length = 512, nullable = false)
    private String storageKey;

    @Column(length = 250)
    private String caption;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PhotoEntity() {
    }

    public PhotoEntity(
            String id,
            InspectionEntity inspection,
            DefectEntity defect,
            InspectionItemEntity item,
            String storageKey,
            String caption,
            int sortOrder,
            long fileSizeBytes,
            Instant createdAt
    ) {
        this.id = id;
        this.inspection = inspection;
        this.defect = defect;
        this.item = item;
        this.storageKey = storageKey;
        this.caption = caption;
        this.sortOrder = sortOrder;
        this.fileSizeBytes = fileSizeBytes;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public InspectionEntity getInspection() {
        return inspection;
    }

    public DefectEntity getDefect() {
        return defect;
    }

    public InspectionItemEntity getItem() {
        return item;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getCaption() {
        return caption;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void applyPatch(String caption, Integer sortOrder) {
        if (caption != null) {
            this.caption = caption;
        }
        if (sortOrder != null) {
            this.sortOrder = sortOrder;
        }
    }
}