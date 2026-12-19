package com.homeinspection.company;

import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CompanySettingsStore {

    public record LogoSwapResult(CompanySettingsEntity settings, String previousLogoKey) {
    }

    private final CompanySettingsRepository repository;
    private final UserRepository userRepository;

    public CompanySettingsStore(CompanySettingsRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CompanySettingsEntity loadSingleton() {
        return repository.findSingletonWithUpdatedBy()
                .orElseThrow(() -> new IllegalStateException("Singleton company_settings row is missing"));
    }

    @Transactional
    public CompanySettingsEntity updateDetails(
            String companyName,
            String phone,
            String email,
            String website,
            String defaultDisclaimer,
            String actorUserId
    ) {
        CompanySettingsEntity settings = loadSingleton();
        UserEntity actor = userRepository.getReferenceById(actorUserId);
        settings.updateDetails(companyName, phone, email, website, defaultDisclaimer, actor, Instant.now());
        repository.saveAndFlush(settings);
        return loadSingleton();
    }

    @Transactional
    public LogoSwapResult replaceLogoKey(String newLogoKey, String actorUserId) {
        CompanySettingsEntity settings = loadSingleton();
        UserEntity actor = userRepository.getReferenceById(actorUserId);
        String previousKey = settings.replaceLogoStorageKey(newLogoKey, actor, Instant.now());
        repository.saveAndFlush(settings);
        return new LogoSwapResult(loadSingleton(), previousKey);
    }
}
