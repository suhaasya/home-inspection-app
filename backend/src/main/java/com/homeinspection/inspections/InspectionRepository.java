package com.homeinspection.inspections;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InspectionRepository extends JpaRepository<InspectionEntity, String>, JpaSpecificationExecutor<InspectionEntity> {

    @Query("""
            SELECT i FROM InspectionEntity i
            JOIN FETCH i.inspector
            WHERE i.id = :id AND i.deletedAt IS NULL
            """)
    Optional<InspectionEntity> findActiveByIdWithInspector(@Param("id") String id);

    long countByInspector_IdAndDeletedAtIsNull(String inspectorId);
}