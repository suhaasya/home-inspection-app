package com.homeinspection.inspections;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.users.UserRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InspectionAccessService {

    private final InspectionRepository inspectionRepository;

    public InspectionAccessService(InspectionRepository inspectionRepository) {
        this.inspectionRepository = inspectionRepository;
    }

    @Transactional(readOnly = true)
    public InspectionEntity requireAccess(String inspectionId, AuthenticatedUser currentUser) {
        InspectionEntity inspection = inspectionRepository.findActiveByIdWithInspector(inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such inspection: " + inspectionId));

        if (currentUser.role() == UserRole.INSPECTOR
                && !inspection.getInspector().getId().equals(currentUser.id())) {
            throw ApiException.forbidden(
                    "forbidden",
                    "You do not have permission to perform this action."
            );
        }
        return inspection;
    }
}