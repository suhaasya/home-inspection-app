package com.homeinspection.defects;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.checklist.InspectionItemEntity;
import com.homeinspection.checklist.InspectionItemRepository;
import com.homeinspection.checklist.InspectionItemStatus;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.CursorListResponse;
import com.homeinspection.inspections.InspectionAccessService;
import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.inspections.InspectionRepository;
import com.homeinspection.photos.PhotoService;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class DefectService {

    public static final Set<String> LIST_EXPANDS = Set.of("data.photos");

    private final InspectionAccessService accessService;
    private final InspectionRepository inspectionRepository;
    private final InspectionItemRepository itemRepository;
    private final DefectRepository defectRepository;
    private final PrefixedIdGenerator idGenerator;
    private final DefectPhotoCleanup defectPhotoCleanup;
    private final PhotoService photoService;

    public DefectService(
            InspectionAccessService accessService,
            InspectionRepository inspectionRepository,
            InspectionItemRepository itemRepository,
            DefectRepository defectRepository,
            PrefixedIdGenerator idGenerator,
            DefectPhotoCleanup defectPhotoCleanup,
            PhotoService photoService
    ) {
        this.accessService = accessService;
        this.inspectionRepository = inspectionRepository;
        this.itemRepository = itemRepository;
        this.defectRepository = defectRepository;
        this.idGenerator = idGenerator;
        this.defectPhotoCleanup = defectPhotoCleanup;
        this.photoService = photoService;
    }

    @Transactional(readOnly = true)
    public CursorListResponse<DefectDtos.DefectResponse> listDefects(
            String inspectionId,
            AuthenticatedUser currentUser,
            String sectionId,
            String itemId,
            DefectSeverity severity,
            boolean expandPhotos,
            CursorPageRequest pageRequest
    ) {
        accessService.requireAccess(inspectionId, currentUser);

        boolean reverseOrder = pageRequest.endingBefore() != null;
        Sort sort = reverseOrder ? Sort.by(Sort.Direction.ASC, "id") : Sort.by(Sort.Direction.DESC, "id");
        Specification<DefectEntity> spec = buildListSpec(inspectionId, sectionId, itemId, severity, pageRequest);

        List<DefectEntity> fetched = defectRepository.findAll(
                spec,
                PageRequest.of(0, pageRequest.limit() + 1, sort)
        ).getContent();

        boolean hasMore = fetched.size() > pageRequest.limit();
        List<DefectEntity> pageItems = new ArrayList<>(hasMore ? fetched.subList(0, pageRequest.limit()) : fetched);
        if (reverseOrder) {
            Collections.reverse(pageItems);
        }

        List<DefectDtos.DefectResponse> data = pageItems.stream()
                .map(defect -> toResponse(defect, inspectionId, expandPhotos))
                .toList();
        return CursorListResponse.of("/v1/inspections/" + inspectionId + "/defects", hasMore, data);
    }

    @Transactional(readOnly = true)
    public List<DefectDtos.DefectResponse> listDefectResponsesForItem(String itemId, String inspectionId) {
        return defectRepository.findAllByItemIdOrderBySortOrder(itemId).stream()
                .map(defect -> toResponse(defect, inspectionId, false))
                .toList();
    }

    @Transactional
    public DefectDtos.DefectResponse createDefect(
            String inspectionId,
            String itemId,
            AuthenticatedUser currentUser,
            DefectDtos.CreateDefectRequest request
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        InspectionItemEntity item = itemRepository.findByIdAndInspectionId(itemId, inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such inspection item: " + itemId));

        Instant now = Instant.now();
        int sortOrder = defectRepository.findMaxSortOrderByItemId(itemId) + 1;
        DefectEntity defect = new DefectEntity(
                idGenerator.generate(IdPrefix.DEF),
                item,
                request.severity(),
                request.title().trim(),
                trimToNull(request.location()),
                request.description().trim(),
                request.recommendation().trim(),
                sortOrder,
                now
        );
        defectRepository.save(defect);

        item.applyStatus(InspectionItemStatus.DEFICIENT, null, now);
        itemRepository.save(item);
        inspection.markChecklistActivity(now);
        inspectionRepository.save(inspection);

        return toResponse(defect, inspectionId, false);
    }

    @Transactional
    public DefectDtos.DefectResponse patchDefect(
            String inspectionId,
            String defectId,
            AuthenticatedUser currentUser,
            DefectDtos.PatchDefectRequest request
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        DefectEntity defect = findDefectOrThrow(inspectionId, defectId);

        if (request.title() != null && request.title().isBlank()) {
            throw ApiException.invalidRequest("parameter_invalid", "title must not be blank.", "title");
        }

        Instant now = Instant.now();
        defect.applyPatch(
                request.severity(),
                request.title() != null ? request.title().trim() : null,
                request.location() != null ? trimToNull(request.location()) : null,
                request.description() != null ? request.description().trim() : null,
                request.recommendation() != null ? request.recommendation().trim() : null,
                now
        );
        defectRepository.save(defect);
        inspection.touchUpdatedAt(now);
        inspectionRepository.save(inspection);
        return toResponse(defect, inspectionId, false);
    }

    @Transactional
    public DeletedResponse deleteDefect(
            String inspectionId,
            String defectId,
            AuthenticatedUser currentUser
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        DefectEntity defect = findDefectOrThrow(inspectionId, defectId);
        String id = defect.getId();
        defectPhotoCleanup.deletePhotosForDefect(id);
        defectRepository.delete(defect);
        Instant now = Instant.now();
        inspection.touchUpdatedAt(now);
        inspectionRepository.save(inspection);
        return DeletedResponse.of(id, "defect");
    }

    private DefectEntity findDefectOrThrow(String inspectionId, String defectId) {
        return defectRepository.findByIdAndInspectionId(defectId, inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such defect: " + defectId));
    }

    private DefectDtos.DefectResponse toResponse(DefectEntity defect, String inspectionId, boolean expandPhotos) {
        List<Object> photos = null;
        if (expandPhotos) {
            photos = new ArrayList<>(photoService.listPhotoResponsesForDefect(defect.getId()));
        }
        return new DefectDtos.DefectResponse(
                defect.getId(),
                "defect",
                inspectionId,
                defect.getItem().getId(),
                defect.getSeverity(),
                defect.getTitle(),
                defect.getLocation(),
                defect.getDescription(),
                defect.getRecommendation(),
                photos,
                defect.getCreatedAt(),
                defect.getUpdatedAt()
        );
    }

    private static Specification<DefectEntity> buildListSpec(
            String inspectionId,
            String sectionId,
            String itemId,
            DefectSeverity severity,
            CursorPageRequest pageRequest
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<Object, Object> item = root.join("item");
            Join<Object, Object> section = item.join("section");
            predicates.add(cb.equal(section.get("inspection").get("id"), inspectionId));

            if (sectionId != null) {
                predicates.add(cb.equal(section.get("id"), sectionId));
            }
            if (itemId != null) {
                predicates.add(cb.equal(item.get("id"), itemId));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("severity"), severity));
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

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}