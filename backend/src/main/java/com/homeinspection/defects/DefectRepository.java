package com.homeinspection.defects;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DefectRepository extends JpaRepository<DefectEntity, String>, JpaSpecificationExecutor<DefectEntity> {

    @Query("""
            SELECT d FROM DefectEntity d
            JOIN FETCH d.item i
            JOIN FETCH i.section s
            WHERE d.id = :defectId AND s.inspection.id = :inspectionId
            """)
    Optional<DefectEntity> findByIdAndInspectionId(
            @Param("defectId") String defectId,
            @Param("inspectionId") String inspectionId
    );

    long countByItem_Id(String itemId);

    @Query("""
            SELECT d FROM DefectEntity d
            JOIN FETCH d.item i
            WHERE i.id = :itemId
            ORDER BY d.sortOrder ASC, d.id ASC
            """)
    List<DefectEntity> findAllByItemIdOrderBySortOrder(@Param("itemId") String itemId);

    @Query("""
            SELECT d.severity, COUNT(d) FROM DefectEntity d
            JOIN d.item i JOIN i.section s
            WHERE s.inspection.id = :inspectionId
            GROUP BY d.severity
            """)
    List<Object[]> countGroupedBySeverityForInspection(@Param("inspectionId") String inspectionId);

    @Query("""
            SELECT d.severity, COUNT(d) FROM DefectEntity d
            JOIN d.item i
            WHERE i.section.id = :sectionId
            GROUP BY d.severity
            """)
    List<Object[]> countGroupedBySeverityForSection(@Param("sectionId") String sectionId);

    @Query("""
            SELECT COALESCE(MAX(d.sortOrder), 0) FROM DefectEntity d
            WHERE d.item.id = :itemId
            """)
    int findMaxSortOrderByItemId(@Param("itemId") String itemId);

    @Query("""
            SELECT d FROM DefectEntity d
            JOIN FETCH d.item i
            JOIN FETCH i.section s
            WHERE s.inspection.id = :inspectionId
            ORDER BY s.sortOrder ASC, i.sortOrder ASC, d.sortOrder ASC, d.id ASC
            """)
    List<DefectEntity> findAllByInspectionIdOrdered(@Param("inspectionId") String inspectionId);
}