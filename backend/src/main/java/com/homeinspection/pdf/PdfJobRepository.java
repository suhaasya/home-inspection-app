package com.homeinspection.pdf;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface PdfJobRepository extends JpaRepository<PdfJobEntity, String> {

    @Query("""
            SELECT j FROM PdfJobEntity j
            WHERE j.id = :jobId AND j.inspection.id = :inspectionId
            """)
    Optional<PdfJobEntity> findByIdAndInspectionId(
            @Param("jobId") String jobId,
            @Param("inspectionId") String inspectionId
    );

    @Query("""
            SELECT j FROM PdfJobEntity j
            WHERE j.inspection.id = :inspectionId AND j.status IN :statuses
            ORDER BY j.createdAt DESC
            """)
    Optional<PdfJobEntity> findFirstActiveForInspection(
            @Param("inspectionId") String inspectionId,
            @Param("statuses") Collection<PdfJobStatus> statuses
    );

    @Query("""
            SELECT j FROM PdfJobEntity j
            JOIN FETCH j.inspection
            WHERE j.id = :jobId
            """)
    Optional<PdfJobEntity> findByIdWithInspection(@Param("jobId") String jobId);
}