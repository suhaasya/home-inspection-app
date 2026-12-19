package com.homeinspection.defects;

import com.homeinspection.inspections.InspectionDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DefectCountService {

    private final DefectRepository defectRepository;

    public DefectCountService(DefectRepository defectRepository) {
        this.defectRepository = defectRepository;
    }

    @Transactional(readOnly = true)
    public InspectionDtos.DefectCounts countsForInspection(String inspectionId) {
        return fromGroupedRows(defectRepository.countGroupedBySeverityForInspection(inspectionId));
    }

    @Transactional(readOnly = true)
    public InspectionDtos.DefectCounts countsForSection(String sectionId) {
        return fromGroupedRows(defectRepository.countGroupedBySeverityForSection(sectionId));
    }

    @Transactional(readOnly = true)
    public int countForItem(String itemId) {
        return (int) defectRepository.countByItem_Id(itemId);
    }

    private static InspectionDtos.DefectCounts fromGroupedRows(List<Object[]> rows) {
        int safety = 0;
        int major = 0;
        int minor = 0;
        int monitor = 0;
        for (Object[] row : rows) {
            DefectSeverity severity = (DefectSeverity) row[0];
            int count = ((Number) row[1]).intValue();
            switch (severity) {
                case SAFETY_HAZARD -> safety = count;
                case MAJOR -> major = count;
                case MINOR -> minor = count;
                case MONITOR -> monitor = count;
            }
        }
        return new InspectionDtos.DefectCounts(safety, major, minor, monitor);
    }
}