package com.homeinspection.inspections;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "inspections")
public class InspectionEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_id", nullable = false)
    private UserEntity inspector;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private InspectionStatus status;

    @Column(name = "property_address", length = 300, nullable = false)
    private String propertyAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", length = 30)
    private PropertyType propertyType;

    @Column(name = "year_built")
    private Integer yearBuilt;

    @Column(name = "sq_ft")
    private Integer sqFt;

    @Column(name = "cover_photo_storage_key", length = 512)
    private String coverPhotoStorageKey;

    @Column(name = "inspection_date", nullable = false)
    private LocalDate inspectionDate;

    @Column(length = 120)
    private String weather;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "utilities_json", nullable = false, columnDefinition = "jsonb")
    private InspectionUtilities utilities;

    @Column(name = "client_name", length = 120, nullable = false)
    private String clientName;

    @Column(name = "client_email", length = 255)
    private String clientEmail;

    @Column(name = "client_phone", length = 40)
    private String clientPhone;

    @Column(name = "agent_name", length = 120)
    private String agentName;

    @Column(name = "agent_email", length = 255)
    private String agentEmail;

    @Column(name = "agent_phone", length = 40)
    private String agentPhone;

    @Column(name = "pdf_storage_key", length = 512)
    private String pdfStorageKey;

    @Column(name = "pdf_generated_at")
    private Instant pdfGeneratedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InspectionEntity() {
    }

    public InspectionEntity(
            String id,
            UserEntity inspector,
            InspectionStatus status,
            String propertyAddress,
            PropertyType propertyType,
            Integer yearBuilt,
            Integer sqFt,
            LocalDate inspectionDate,
            String weather,
            InspectionUtilities utilities,
            String clientName,
            String clientEmail,
            String clientPhone,
            String agentName,
            String agentEmail,
            String agentPhone,
            Instant now
    ) {
        this.id = id;
        this.inspector = inspector;
        this.status = status;
        this.propertyAddress = propertyAddress;
        this.propertyType = propertyType;
        this.yearBuilt = yearBuilt;
        this.sqFt = sqFt;
        this.inspectionDate = inspectionDate;
        this.weather = weather;
        this.utilities = utilities;
        this.clientName = clientName;
        this.clientEmail = clientEmail;
        this.clientPhone = clientPhone;
        this.agentName = agentName;
        this.agentEmail = agentEmail;
        this.agentPhone = agentPhone;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public String getId() {
        return id;
    }

    public UserEntity getInspector() {
        return inspector;
    }

    public InspectionStatus getStatus() {
        return status;
    }

    public String getPropertyAddress() {
        return propertyAddress;
    }

    public PropertyType getPropertyType() {
        return propertyType;
    }

    public Integer getYearBuilt() {
        return yearBuilt;
    }

    public Integer getSqFt() {
        return sqFt;
    }

    public String getCoverPhotoStorageKey() {
        return coverPhotoStorageKey;
    }

    public LocalDate getInspectionDate() {
        return inspectionDate;
    }

    public String getWeather() {
        return weather;
    }

    public InspectionUtilities getUtilities() {
        return utilities;
    }

    public String getClientName() {
        return clientName;
    }

    public String getClientEmail() {
        return clientEmail;
    }

    public String getClientPhone() {
        return clientPhone;
    }

    public String getAgentName() {
        return agentName;
    }

    public String getAgentEmail() {
        return agentEmail;
    }

    public String getAgentPhone() {
        return agentPhone;
    }

    public String getPdfStorageKey() {
        return pdfStorageKey;
    }

    public Instant getPdfGeneratedAt() {
        return pdfGeneratedAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void softDelete(Instant now) {
        this.deletedAt = now;
        this.updatedAt = now;
    }

    public void markChecklistActivity(Instant now) {
        if (this.status == InspectionStatus.DRAFT) {
            this.status = InspectionStatus.IN_PROGRESS;
        }
        this.updatedAt = now;
    }

    public void applyPatch(
            InspectionStatus status,
            String propertyAddress,
            PropertyType propertyType,
            Integer yearBuilt,
            Integer sqFt,
            LocalDate inspectionDate,
            String weather,
            InspectionUtilities utilities,
            String clientName,
            String clientEmail,
            String clientPhone,
            String agentName,
            String agentEmail,
            String agentPhone,
            Instant now
    ) {
        if (status != null) {
            this.status = status;
        }
        if (propertyAddress != null) {
            this.propertyAddress = propertyAddress;
        }
        if (propertyType != null) {
            this.propertyType = propertyType;
        }
        if (yearBuilt != null) {
            this.yearBuilt = yearBuilt;
        }
        if (sqFt != null) {
            this.sqFt = sqFt;
        }
        if (inspectionDate != null) {
            this.inspectionDate = inspectionDate;
        }
        if (weather != null) {
            this.weather = weather;
        }
        if (utilities != null) {
            this.utilities = utilities;
        }
        if (clientName != null) {
            this.clientName = clientName;
        }
        if (clientEmail != null) {
            this.clientEmail = clientEmail;
        }
        if (clientPhone != null) {
            this.clientPhone = clientPhone;
        }
        if (agentName != null) {
            this.agentName = agentName;
        }
        if (agentEmail != null) {
            this.agentEmail = agentEmail;
        }
        if (agentPhone != null) {
            this.agentPhone = agentPhone;
        }
        this.updatedAt = now;
    }

    public void replaceCoverPhotoStorageKey(String storageKey, Instant now) {
        this.coverPhotoStorageKey = storageKey;
        this.updatedAt = now;
    }

    public void clearCoverPhotoStorageKey(Instant now) {
        this.coverPhotoStorageKey = null;
        this.updatedAt = now;
    }

    public void touchPhotosUpdated(Instant now) {
        this.updatedAt = now;
    }

    public void touchUpdatedAt(Instant now) {
        this.updatedAt = now;
    }

    public String applySuccessfulPdfGeneration(String storageKey, Instant generatedAt, boolean markCompleted) {
        String previousKey = this.pdfStorageKey;
        this.pdfStorageKey = storageKey;
        this.pdfGeneratedAt = generatedAt;
        if (markCompleted) {
            this.status = InspectionStatus.COMPLETED;
        }
        return previousKey;
    }
}