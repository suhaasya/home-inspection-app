package com.homeinspection.checklist;

import com.homeinspection.inspections.InspectionEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "inspection_sections")
public class InspectionSectionEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private InspectionEntity inspection;

    @Column(name = "section_key", length = 60, nullable = false)
    private String sectionKey;

    @Column(length = 120, nullable = false)
    private String title;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "descriptor_schema_json", nullable = false, columnDefinition = "jsonb")
    private List<DescriptorSchemaField> descriptorSchema;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "descriptors_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, List<String>> descriptors;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InspectionSectionEntity() {
    }

    public InspectionSectionEntity(
            String id,
            InspectionEntity inspection,
            String sectionKey,
            String title,
            int sortOrder,
            List<DescriptorSchemaField> descriptorSchema,
            Instant now
    ) {
        this.id = id;
        this.inspection = inspection;
        this.sectionKey = sectionKey;
        this.title = title;
        this.sortOrder = sortOrder;
        this.descriptorSchema = descriptorSchema;
        this.descriptors = new HashMap<>();
        this.updatedAt = now;
    }

    public String getId() {
        return id;
    }

    public InspectionEntity getInspection() {
        return inspection;
    }

    public String getSectionKey() {
        return sectionKey;
    }

    public String getTitle() {
        return title;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public List<DescriptorSchemaField> getDescriptorSchema() {
        return descriptorSchema;
    }

    public Map<String, List<String>> getDescriptors() {
        return descriptors;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void applyPatch(Map<String, List<String>> descriptors, String notes, Instant now) {
        if (descriptors != null) {
            this.descriptors = new HashMap<>(descriptors);
        }
        if (notes != null) {
            this.notes = notes;
        }
        this.updatedAt = now;
    }
}