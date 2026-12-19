package com.homeinspection.company;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface CompanySettingsRepository extends JpaRepository<CompanySettingsEntity, String> {

    @Query("SELECT c FROM CompanySettingsEntity c LEFT JOIN FETCH c.updatedBy")
    Optional<CompanySettingsEntity> findSingletonWithUpdatedBy();
}
