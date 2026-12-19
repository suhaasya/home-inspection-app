package com.homeinspection.company;

import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.media.ImageFileValidator;
import com.homeinspection.media.MediaStorageService;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Set;

@Service
public class CompanySettingsService {

    private static final long MAX_LOGO_BYTES = 5L * 1024 * 1024;
    public static final Set<String> ALLOWED_EXPANDS = Set.of("updated_by");

    private final CompanySettingsStore store;
    private final ImageFileValidator imageValidator;
    private final MediaStorageService mediaStorageService;
    private final PrefixedIdGenerator idGenerator;

    public CompanySettingsService(
            CompanySettingsStore store,
            ImageFileValidator imageValidator,
            MediaStorageService mediaStorageService,
            PrefixedIdGenerator idGenerator
    ) {
        this.store = store;
        this.imageValidator = imageValidator;
        this.mediaStorageService = mediaStorageService;
        this.idGenerator = idGenerator;
    }

    public CompanySettingsDtos.CompanySettingsResponse getSettings(Set<String> expand) {
        CompanySettingsEntity settings = store.loadSingleton();
        return toResponse(settings, expand);
    }

    public CompanySettingsDtos.CompanySettingsResponse updateSettings(
            String actorUserId,
            CompanySettingsDtos.UpdateCompanySettingsRequest request,
            Set<String> expand
    ) {
        String email = trimToNull(request.email());
        if (email != null && !isValidEmail(email)) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "email must be a valid email address.",
                    "email"
            );
        }

        String website = trimToNull(request.website());
        if (website != null && !isValidHttpUrl(website)) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "website must be a valid http:// or https:// URL.",
                    "website"
            );
        }

        CompanySettingsEntity updated = store.updateDetails(
                request.companyName().trim(),
                trimToNull(request.phone()),
                email,
                website,
                request.defaultDisclaimer().trim(),
                actorUserId
        );
        return toResponse(updated, expand);
    }

    public CompanySettingsDtos.CompanySettingsResponse uploadLogo(
            String actorUserId,
            MultipartFile file,
            Set<String> expand
    ) {
        ImageFileValidator.ValidatedImage validated = imageValidator.validate(file, MAX_LOGO_BYTES);
        String newKey = "company/logo/" + idGenerator.generate(IdPrefix.PHO) + "." + validated.extension();

        try (InputStream is = file.getInputStream()) {
            mediaStorageService.upload(newKey, is, validated.contentType(), validated.sizeBytes());
        } catch (IOException ex) {
            throw ApiException.invalidRequest("parameter_invalid", "Unable to read uploaded file.", "file");
        }

        CompanySettingsStore.LogoSwapResult result;
        try {
            result = store.replaceLogoKey(newKey, actorUserId);
        } catch (RuntimeException ex) {
            mediaStorageService.deleteQuietly(newKey);
            throw ex;
        }

        mediaStorageService.deleteQuietly(result.previousLogoKey());
        return toResponse(result.settings(), expand);
    }

    public CompanySettingsDtos.CompanySettingsResponse deleteLogo(String actorUserId, Set<String> expand) {
        CompanySettingsStore.LogoSwapResult result = store.replaceLogoKey(null, actorUserId);
        mediaStorageService.deleteQuietly(result.previousLogoKey());
        return toResponse(result.settings(), expand);
    }

    private CompanySettingsDtos.CompanySettingsResponse toResponse(
            CompanySettingsEntity entity,
            Set<String> expand
    ) {
        String logoUrl = mediaStorageService.generatePresignedGetUrl(entity.getLogoStorageKey());
        Object updatedByValue = resolveUpdatedBy(entity.getUpdatedBy(), expand.contains("updated_by"));

        return new CompanySettingsDtos.CompanySettingsResponse(
                entity.getId(),
                "company_settings",
                entity.getCompanyName(),
                logoUrl,
                entity.getPhone(),
                entity.getEmail(),
                entity.getWebsite(),
                entity.getDefaultDisclaimer(),
                entity.getUpdatedAt(),
                updatedByValue
        );
    }

    private static Object resolveUpdatedBy(UserEntity updatedBy, boolean expandUser) {
        if (updatedBy == null) {
            return null;
        }
        return expandUser ? UserResponse.from(updatedBy) : updatedBy.getId();
    }

    private static boolean isValidEmail(String value) {
        return value.matches("^[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}$");
    }

    private static boolean isValidHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
