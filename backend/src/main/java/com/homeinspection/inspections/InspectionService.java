package com.homeinspection.inspections;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.CursorListResponse;
import com.homeinspection.checklist.ChecklistProgressService;
import com.homeinspection.defects.DefectCountService;
import com.homeinspection.checklist.ChecklistService;
import com.homeinspection.checklist.ChecklistSnapshotService;
import com.homeinspection.media.MediaStorageService;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import com.homeinspection.users.UserResponse;
import com.homeinspection.users.UserRole;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class InspectionService {

    public static final Set<String> LIST_ALLOWED_EXPANDS = Set.of("data.inspector");
    public static final Set<String> DETAIL_ALLOWED_EXPANDS = Set.of("inspector", "sections");

    private final InspectionRepository inspectionRepository;
    private final InspectionAccessService accessService;
    private final UserRepository userRepository;
    private final PrefixedIdGenerator idGenerator;
    private final MediaStorageService mediaStorageService;
    private final ChecklistSnapshotService checklistSnapshotService;
    private final ChecklistProgressService checklistProgressService;
    private final ChecklistService checklistService;
    private final DefectCountService defectCountService;

    public InspectionService(
            InspectionRepository inspectionRepository,
            InspectionAccessService accessService,
            UserRepository userRepository,
            PrefixedIdGenerator idGenerator,
            MediaStorageService mediaStorageService,
            ChecklistSnapshotService checklistSnapshotService,
            ChecklistProgressService checklistProgressService,
            ChecklistService checklistService,
            DefectCountService defectCountService
    ) {
        this.inspectionRepository = inspectionRepository;
        this.accessService = accessService;
        this.userRepository = userRepository;
        this.idGenerator = idGenerator;
        this.mediaStorageService = mediaStorageService;
        this.checklistSnapshotService = checklistSnapshotService;
        this.checklistProgressService = checklistProgressService;
        this.checklistService = checklistService;
        this.defectCountService = defectCountService;
    }

    @Transactional(readOnly = true)
    public CursorListResponse<InspectionDtos.InspectionResponse> listInspections(
            AuthenticatedUser currentUser,
            String search,
            InspectionStatus status,
            String inspectorFilter,
            boolean expandInspector,
            CursorPageRequest pageRequest
    ) {
        if (inspectorFilter != null && currentUser.role() != UserRole.ADMIN) {
            throw ApiException.forbidden(
                    "forbidden",
                    "You do not have permission to perform this action."
            );
        }

        boolean reverseOrder = pageRequest.endingBefore() != null;
        Sort sort = reverseOrder ? Sort.by(Sort.Direction.ASC, "id") : Sort.by(Sort.Direction.DESC, "id");
        Specification<InspectionEntity> spec = buildListSpec(
                currentUser,
                search,
                status,
                inspectorFilter,
                pageRequest
        );

        List<InspectionEntity> fetched = inspectionRepository.findAll(
                spec,
                PageRequest.of(0, pageRequest.limit() + 1, sort)
        ).getContent();

        boolean hasMore = fetched.size() > pageRequest.limit();
        List<InspectionEntity> pageItems = new ArrayList<>(hasMore ? fetched.subList(0, pageRequest.limit()) : fetched);
        if (reverseOrder) {
            Collections.reverse(pageItems);
        }

        List<InspectionDtos.InspectionResponse> data = pageItems.stream()
                .map(entity -> toResponse(entity, expandInspector, false, false, entity.getId()))
                .toList();
        return CursorListResponse.of("/v1/inspections", hasMore, data);
    }

    @Transactional
    public InspectionDtos.InspectionResponse createInspection(
            AuthenticatedUser currentUser,
            InspectionDtos.CreateInspectionRequest request,
            boolean expandInspector
    ) {
        UserEntity inspector = userRepository.getReferenceById(currentUser.id());
        Instant now = Instant.now();
        LocalDate inspectionDate = request.inspectionDate() != null ? request.inspectionDate() : LocalDate.now();
        InspectionUtilities utilities = request.utilities() != null ? request.utilities() : InspectionUtilities.defaultOn();

        validateYearBuilt(request.yearBuilt());
        validateSqFt(request.sqFt());
        validateOptionalEmail(request.clientEmail(), "client_email");
        validateOptionalEmail(request.agentEmail(), "agent_email");

        InspectionEntity entity = new InspectionEntity(
                idGenerator.generate(IdPrefix.INS),
                inspector,
                InspectionStatus.DRAFT,
                request.propertyAddress().trim(),
                request.propertyType(),
                request.yearBuilt(),
                request.sqFt(),
                inspectionDate,
                trimToNull(request.weather()),
                utilities,
                request.clientName().trim(),
                trimToNull(request.clientEmail()),
                trimToNull(request.clientPhone()),
                trimToNull(request.agentName()),
                trimToNull(request.agentEmail()),
                trimToNull(request.agentPhone()),
                now
        );
        inspectionRepository.saveAndFlush(entity);
        checklistSnapshotService.snapshotForInspection(entity, now);
        InspectionEntity reloaded = inspectionRepository.findActiveByIdWithInspector(entity.getId()).orElseThrow();
        return toResponse(reloaded, expandInspector, false, true, entity.getId());
    }

    @Transactional(readOnly = true)
    public InspectionDtos.InspectionResponse getInspection(
            String inspectionId,
            AuthenticatedUser currentUser,
            boolean expandInspector,
            boolean expandSections
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        return toResponse(inspection, expandInspector, expandSections, true, inspectionId);
    }

    @Transactional
    public InspectionDtos.InspectionResponse patchInspection(
            String inspectionId,
            AuthenticatedUser currentUser,
            InspectionDtos.PatchInspectionRequest request,
            boolean expandInspector,
            boolean expandSections
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);

        if (request.propertyAddress() != null && request.propertyAddress().isBlank()) {
            throw ApiException.invalidRequest("parameter_invalid", "property_address must not be blank.", "property_address");
        }
        if (request.clientName() != null && request.clientName().isBlank()) {
            throw ApiException.invalidRequest("parameter_invalid", "client_name must not be blank.", "client_name");
        }
        validateYearBuilt(request.yearBuilt());
        validateSqFt(request.sqFt());
        validateOptionalEmail(request.clientEmail(), "client_email");
        validateOptionalEmail(request.agentEmail(), "agent_email");

        Instant now = Instant.now();
        inspection.applyPatch(
                request.status(),
                request.propertyAddress() != null ? request.propertyAddress().trim() : null,
                request.propertyType(),
                request.yearBuilt(),
                request.sqFt(),
                request.inspectionDate(),
                request.weather() != null ? trimToNull(request.weather()) : null,
                request.utilities(),
                request.clientName() != null ? request.clientName().trim() : null,
                request.clientEmail() != null ? trimToNull(request.clientEmail()) : null,
                request.clientPhone() != null ? trimToNull(request.clientPhone()) : null,
                request.agentName() != null ? trimToNull(request.agentName()) : null,
                request.agentEmail() != null ? trimToNull(request.agentEmail()) : null,
                request.agentPhone() != null ? trimToNull(request.agentPhone()) : null,
                now
        );
        inspectionRepository.saveAndFlush(inspection);
        InspectionEntity reloaded = inspectionRepository.findActiveByIdWithInspector(inspectionId).orElseThrow();
        return toResponse(reloaded, expandInspector, expandSections, true, inspectionId);
    }

    @Transactional
    public DeletedResponse softDeleteInspection(String inspectionId, AuthenticatedUser currentUser) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);

        if (currentUser.role() == UserRole.INSPECTOR && inspection.getStatus() != InspectionStatus.DRAFT) {
            throw ApiException.forbidden(
                    "non_draft_delete_forbidden",
                    "Inspectors can only delete draft inspections."
            );
        }

        inspection.softDelete(Instant.now());
        inspectionRepository.save(inspection);
        return DeletedResponse.of(inspection.getId(), "inspection");
    }

    private InspectionDtos.InspectionResponse toResponse(
            InspectionEntity entity,
            boolean expandInspector,
            boolean expandSections,
            boolean detailView,
            String inspectionId
    ) {
        Object inspectorValue = resolveInspector(entity.getInspector(), expandInspector);
        Object sectionsValue = expandSections ? checklistService.listSectionSummaries(inspectionId) : null;
        InspectionDtos.ProgressSummary progress = checklistProgressService.progressForInspection(inspectionId);

        return new InspectionDtos.InspectionResponse(
                entity.getId(),
                "inspection",
                entity.getStatus(),
                entity.getPropertyAddress(),
                entity.getPropertyType(),
                entity.getYearBuilt(),
                entity.getSqFt(),
                entity.getInspectionDate(),
                entity.getWeather(),
                detailView ? entity.getUtilities() : null,
                entity.getClientName(),
                detailView ? entity.getClientEmail() : null,
                detailView ? entity.getClientPhone() : null,
                detailView ? entity.getAgentName() : null,
                detailView ? entity.getAgentEmail() : null,
                detailView ? entity.getAgentPhone() : null,
                inspectorValue,
                mediaStorageService.generatePresignedGetUrl(entity.getCoverPhotoStorageKey()),
                detailView ? mediaStorageService.generatePresignedGetUrl(entity.getPdfStorageKey()) : null,
                detailView ? entity.getPdfGeneratedAt() : null,
                progress,
                defectCountService.countsForInspection(inspectionId),
                sectionsValue,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static Object resolveInspector(UserEntity inspector, boolean expand) {
        return expand ? UserResponse.from(inspector) : inspector.getId();
    }

    private static Specification<InspectionEntity> buildListSpec(
            AuthenticatedUser currentUser,
            String search,
            InspectionStatus status,
            String inspectorFilter,
            CursorPageRequest pageRequest
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (currentUser.role() == UserRole.INSPECTOR) {
                predicates.add(cb.equal(root.get("inspector").get("id"), currentUser.id()));
            } else if (inspectorFilter != null) {
                predicates.add(cb.equal(root.get("inspector").get("id"), inspectorFilter));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("propertyAddress")), pattern),
                        cb.like(cb.lower(root.get("clientName")), pattern)
                ));
            }
            if (pageRequest.startingAfter() != null) {
                predicates.add(cb.lessThan(root.get("id"), pageRequest.startingAfter()));
            }
            if (pageRequest.endingBefore() != null) {
                predicates.add(cb.greaterThan(root.get("id"), pageRequest.endingBefore()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void validateYearBuilt(Integer yearBuilt) {
        if (yearBuilt == null) {
            return;
        }
        int maxYear = Year.now().getValue() + 1;
        if (yearBuilt < 1700 || yearBuilt > maxYear) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "year_built must be between 1700 and " + maxYear + ".",
                    "year_built"
            );
        }
    }

    private static void validateSqFt(Integer sqFt) {
        if (sqFt == null) {
            return;
        }
        if (sqFt <= 0) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "sq_ft must be greater than 0.",
                    "sq_ft"
            );
        }
    }

    private static void validateOptionalEmail(String email, String param) {
        if (email == null || email.isBlank()) {
            return;
        }
        String trimmed = email.trim();
        if (!trimmed.matches("^[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}$")) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    param + " must be a valid email address.",
                    param
            );
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}