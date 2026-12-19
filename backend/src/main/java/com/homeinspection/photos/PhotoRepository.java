package com.homeinspection.photos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PhotoRepository extends JpaRepository<PhotoEntity, String> {

    @Query("""
            SELECT p FROM PhotoEntity p
            WHERE p.id = :photoId AND p.inspection.id = :inspectionId
            """)
    Optional<PhotoEntity> findByIdAndInspectionId(
            @Param("photoId") String photoId,
            @Param("inspectionId") String inspectionId
    );

    long countByDefect_Id(String defectId);

    long countByItem_Id(String itemId);

    @Query("""
            SELECT COALESCE(MAX(p.sortOrder), -1) FROM PhotoEntity p
            WHERE p.defect.id = :defectId
            """)
    int findMaxSortOrderByDefectId(@Param("defectId") String defectId);

    @Query("""
            SELECT COALESCE(MAX(p.sortOrder), -1) FROM PhotoEntity p
            WHERE p.item.id = :itemId
            """)
    int findMaxSortOrderByItemId(@Param("itemId") String itemId);

    List<PhotoEntity> findAllByDefect_IdOrderBySortOrderAscIdAsc(String defectId);

    List<PhotoEntity> findAllByItem_IdOrderBySortOrderAscIdAsc(String itemId);
}