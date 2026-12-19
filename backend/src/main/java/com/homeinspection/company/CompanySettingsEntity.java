package com.homeinspection.company;

import com.homeinspection.users.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "company_settings")
public class CompanySettingsEntity {

    @Id
    @Column(length = 40, nullable = false)
    private String id;

    @Column(name = "company_name", length = 160, nullable = false)
    private String companyName;

    @Column(name = "logo_storage_key", length = 512)
    private String logoStorageKey;

    @Column(length = 40)
    private String phone;

    @Column(length = 255)
    private String email;

    @Column(length = 255)
    private String website;

    @Column(name = "default_disclaimer", columnDefinition = "TEXT", nullable = false)
    private String defaultDisclaimer;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private UserEntity updatedBy;

    protected CompanySettingsEntity() {
    }

    public String getId() {
        return id;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getLogoStorageKey() {
        return logoStorageKey;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getWebsite() {
        return website;
    }

    public String getDefaultDisclaimer() {
        return defaultDisclaimer;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UserEntity getUpdatedBy() {
        return updatedBy;
    }

    public void updateDetails(
            String companyName,
            String phone,
            String email,
            String website,
            String defaultDisclaimer,
            UserEntity actor,
            Instant now
    ) {
        this.companyName = companyName;
        this.phone = phone;
        this.email = email;
        this.website = website;
        this.defaultDisclaimer = defaultDisclaimer;
        this.updatedBy = actor;
        this.updatedAt = now;
    }

    public String replaceLogoStorageKey(String newKey, UserEntity actor, Instant now) {
        String previous = this.logoStorageKey;
        this.logoStorageKey = newKey;
        this.updatedBy = actor;
        this.updatedAt = now;
        return previous;
    }
}
