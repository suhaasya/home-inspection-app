package com.homeinspection.checklist;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InspectionSectionRepository extends JpaRepository<InspectionSectionEntity, String> {

    @Query("""
            SELECT s FROM InspectionSectionEntity s
            WHERE s.inspection.id = :inspectionId
            ORDER BY s.sortOrder ASC
            """)
    List<InspectionSectionEntity> findAllByInspectionIdOrderBySortOrder(@Param("inspectionId") String inspectionId);

    @Query("""
            SELECT s FROM InspectionSectionEntity s
            WHERE s.id = :sectionId AND s.inspection.id = :inspectionId
            """)
    Optional<InspectionSectionEntity> findByIdAndInspectionId(
            @Param("sectionId") String sectionId,
            @Param("inspectionId") String inspectionId
    );

    int countByInspectionId(String inspectionId);
}