package com.homeinspection.company;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class CompanySettingsDtos {

    private CompanySettingsDtos() {
    }

    public record UpdateCompanySettingsRequest(
            @NotBlank @Size(max = 160) String companyName,
            @Size(max = 40) String phone,
            @Size(max = 255) String email,
            @Size(max = 255) String website,
            @NotBlank @Size(max = 15000) String defaultDisclaimer
    ) {
    }

    public record CompanySettingsResponse(
            String id,
            String object,
            String companyName,
            String logoUrl,
            String phone,
            String email,
            String website,
            String defaultDisclaimer,
            Instant updated,
            Object updatedBy
    ) {
    }
}
