package com.homeinspection.checklist;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InspectionItemRepository extends JpaRepository<InspectionItemEntity, String> {

    @Query("""
            SELECT i FROM InspectionItemEntity i
            WHERE i.section.id = :sectionId
            ORDER BY i.sortOrder ASC
            """)
    List<InspectionItemEntity> findAllBySectionIdOrderBySortOrder(@Param("sectionId") String sectionId);

    @Query("""
            SELECT i FROM InspectionItemEntity i
            JOIN FETCH i.section s
            WHERE i.id = :itemId AND s.inspection.id = :inspectionId
            """)
    Optional<InspectionItemEntity> findByIdAndInspectionId(
            @Param("itemId") String itemId,
            @Param("inspectionId") String inspectionId
    );

    @Query("""
            SELECT COUNT(i) FROM InspectionItemEntity i
            JOIN i.section s
            WHERE s.inspection.id = :inspectionId
            """)
    long countTotalByInspectionId(@Param("inspectionId") String inspectionId);

    @Query("""
            SELECT COUNT(i) FROM InspectionItemEntity i
            JOIN i.section s
            WHERE s.inspection.id = :inspectionId AND i.status IS NOT NULL
            """)
    long countCompletedByInspectionId(@Param("inspectionId") String inspectionId);

    @Query("""
            SELECT COUNT(i) FROM InspectionItemEntity i
            WHERE i.section.id = :sectionId
            """)
    long countTotalBySectionId(@Param("sectionId") String sectionId);

    @Query("""
            SELECT COUNT(i) FROM InspectionItemEntity i
            WHERE i.section.id = :sectionId AND i.status IS NOT NULL
            """)
    long countCompletedBySectionId(@Param("sectionId") String sectionId);

    @Query("""
            SELECT COALESCE(MAX(i.sortOrder), 0) FROM InspectionItemEntity i
            WHERE i.section.id = :sectionId
            """)
    int findMaxSortOrderBySectionId(@Param("sectionId") String sectionId);
}