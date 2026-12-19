package com.homeinspection.snippets;

import com.homeinspection.defects.DefectSeverity;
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
@Table(name = "comment_snippets")
public class CommentSnippetEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @Column(name = "section_key", length = 60, nullable = false)
    private String sectionKey;

    @Column(length = 160, nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_severity", length = 20, nullable = false)
    private DefectSeverity defaultSeverity;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private UserEntity createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CommentSnippetEntity() {
    }

    public CommentSnippetEntity(
            String id,
            String sectionKey,
            String title,
            DefectSeverity defaultSeverity,
            String description,
            String recommendation,
            UserEntity createdBy,
            Instant now
    ) {
        this.id = id;
        this.sectionKey = sectionKey;
        this.title = title;
        this.defaultSeverity = defaultSeverity;
        this.description = description;
        this.recommendation = recommendation;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public String getId() {
        return id;
    }

    public String getSectionKey() {
        return sectionKey;
    }

    public String getTitle() {
        return title;
    }

    public DefectSeverity getDefaultSeverity() {
        return defaultSeverity;
    }

    public String getDescription() {
        return description;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public UserEntity getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void applyPatch(
            String sectionKey,
            String title,
            DefectSeverity defaultSeverity,
            String description,
            String recommendation,
            Instant now
    ) {
        if (sectionKey != null) {
            this.sectionKey = sectionKey;
        }
        if (title != null) {
            this.title = title;
        }
        if (defaultSeverity != null) {
            this.defaultSeverity = defaultSeverity;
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