package com.homeinspection.checklist;

import com.homeinspection.inspections.InspectionDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChecklistProgressService {

    private final InspectionItemRepository itemRepository;

    public ChecklistProgressService(InspectionItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    @Transactional(readOnly = true)
    public InspectionDtos.ProgressSummary progressForInspection(String inspectionId) {
        long total = itemRepository.countTotalByInspectionId(inspectionId);
        if (total == 0) {
            return InspectionDtos.ProgressSummary.empty();
        }
        long completed = itemRepository.countCompletedByInspectionId(inspectionId);
        return new InspectionDtos.ProgressSummary((int) completed, (int) total);
    }

    @Transactional(readOnly = true)
    public InspectionDtos.ProgressSummary progressForSection(String sectionId) {
        long total = itemRepository.countTotalBySectionId(sectionId);
        if (total == 0) {
            return InspectionDtos.ProgressSummary.empty();
        }
        long completed = itemRepository.countCompletedBySectionId(sectionId);
        return new InspectionDtos.ProgressSummary((int) completed, (int) total);
    }
}