package com.homeinspection.checklist;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.CursorListResponse;
import com.homeinspection.inspections.InspectionAccessService;
import com.homeinspection.inspections.InspectionDtos;
import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.defects.DefectCountService;
import com.homeinspection.defects.DefectPhotoCleanup;
import com.homeinspection.defects.DefectService;
import com.homeinspection.photos.PhotoService;
import com.homeinspection.inspections.InspectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Service
public class ChecklistService {

    public static final Set<String> SECTION_LIST_EXPANDS = Set.of("data.items");
    public static final Set<String> SECTION_DETAIL_EXPANDS = Set.of("items", "items.defects", "items.photos");

    private final InspectionAccessService accessService;
    private final InspectionRepository inspectionRepository;
    private final InspectionSectionRepository sectionRepository;
    private final InspectionItemRepository itemRepository;
    private final ChecklistProgressService progressService;
    private final DefectCountService defectCountService;
    private final DefectService defectService;
    private final DefectPhotoCleanup defectPhotoCleanup;
    private final PhotoService photoService;
    private final PrefixedIdGenerator idGenerator;

    public ChecklistService(
            InspectionAccessService accessService,
            InspectionRepository inspectionRepository,
            InspectionSectionRepository sectionRepository,
            InspectionItemRepository itemRepository,
            ChecklistProgressService progressService,
            DefectCountService defectCountService,
            DefectService defectService,
            DefectPhotoCleanup defectPhotoCleanup,
            PhotoService photoService,
            PrefixedIdGenerator idGenerator
    ) {
        this.accessService = accessService;
        this.inspectionRepository = inspectionRepository;
        this.sectionRepository = sectionRepository;
        this.itemRepository = itemRepository;
        this.progressService = progressService;
        this.defectCountService = defectCountService;
        this.defectService = defectService;
        this.defectPhotoCleanup = defectPhotoCleanup;
        this.photoService = photoService;
        this.idGenerator = idGenerator;
    }

    @Transactional(readOnly = true)
    public CursorListResponse<ChecklistDtos.SectionListResponse> listSections(
            String inspectionId,
            AuthenticatedUser currentUser,
            boolean expandItems
    ) {
        accessService.requireAccess(inspectionId, currentUser);
        List<InspectionSectionEntity> sections = sectionRepository.findAllByInspectionIdOrderBySortOrder(inspectionId);
        List<ChecklistDtos.SectionListResponse> data = sections.stream()
                .map(section -> toListSection(section, expandItems))
                .toList();
        return CursorListResponse.of("/v1/inspections/" + inspectionId + "/sections", false, data);
    }

    @Transactional(readOnly = true)
    public List<ChecklistDtos.SectionListResponse> listSectionSummaries(String inspectionId) {
        return sectionRepository.findAllByInspectionIdOrderBySortOrder(inspectionId).stream()
                .map(section -> toListSection(section, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public ChecklistDtos.SectionDetailResponse getSection(
            String inspectionId,
            String sectionId,
            AuthenticatedUser currentUser,
            boolean expandItems,
            boolean expandDefects,
            boolean expandPhotos
    ) {
        accessService.requireAccess(inspectionId, currentUser);
        InspectionSectionEntity section = findSectionOrThrow(inspectionId, sectionId);
        return toDetailSection(section, expandItems, expandDefects, expandPhotos);
    }

    @Transactional
    public ChecklistDtos.SectionDetailResponse patchSection(
            String inspectionId,
            String sectionId,
            AuthenticatedUser currentUser,
            ChecklistDtos.PatchSectionRequest request
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        InspectionSectionEntity section = findSectionOrThrow(inspectionId, sectionId);
        Instant now = Instant.now();
        section.applyPatch(request.descriptors(), request.notes(), now);
        sectionRepository.save(section);
        inspection.markChecklistActivity(now);
        inspectionRepository.save(inspection);
        return toDetailSection(section, false, false, false);
    }

    @Transactional
    public ChecklistDtos.ItemPatchResponse patchItem(
            String inspectionId,
            String itemId,
            AuthenticatedUser currentUser,
            ChecklistDtos.PatchItemRequest request
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        InspectionItemEntity item = findItemOrThrow(inspectionId, itemId);

        if (request.status() == InspectionItemStatus.NOT_INSPECTED) {
            String reason = request.notInspectedReason();
            if (reason == null || reason.isBlank()) {
                throw ApiException.invalidRequest(
                        "parameter_missing",
                        "not_inspected_reason is required when status is NOT_INSPECTED.",
                        "not_inspected_reason"
                );
            }
        }

        Instant now = Instant.now();
        item.applyStatus(request.status(), trimToNull(request.notInspectedReason()), now);
        itemRepository.save(item);
        inspection.markChecklistActivity(now);
        inspectionRepository.save(inspection);

        InspectionDtos.ProgressSummary sectionProgress = progressService.progressForSection(item.getSection().getId());
        return buildItemPatchResponse(item, sectionProgress);
    }

    @Transactional
    public ChecklistDtos.ItemResponse createCustomItem(
            String inspectionId,
            String sectionId,
            AuthenticatedUser currentUser,
            ChecklistDtos.CreateCustomItemRequest request
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        InspectionSectionEntity section = findSectionOrThrow(inspectionId, sectionId);
        Instant now = Instant.now();
        int sortOrder = itemRepository.findMaxSortOrderBySectionId(sectionId) + 1;

        InspectionItemEntity item = new InspectionItemEntity(
                idGenerator.generate(IdPrefix.ITM),
                section,
                request.title().trim(),
                sortOrder,
                true,
                now
        );
        itemRepository.save(item);
        inspection.markChecklistActivity(now);
        inspectionRepository.save(inspection);
        return toItemResponse(item, inspectionId, false, false, false);
    }

    @Transactional
    public DeletedResponse deleteCustomItem(
            String inspectionId,
            String itemId,
            AuthenticatedUser currentUser
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);
        InspectionItemEntity item = findItemOrThrow(inspectionId, itemId);
        if (!item.isCustom()) {
            throw ApiException.invalidRequest(
                    "standard_item_protected",
                    "Standard checklist items cannot be deleted.",
                    null
            );
        }
        defectPhotoCleanup.deletePhotosForItem(itemId);
        Instant now = Instant.now();
        itemRepository.delete(item);
        inspection.markChecklistActivity(now);
        inspectionRepository.save(inspection);
        return DeletedResponse.of(item.getId(), "inspection_item");
    }

    private InspectionSectionEntity findSectionOrThrow(String inspectionId, String sectionId) {
        return sectionRepository.findByIdAndInspectionId(sectionId, inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such inspection section: " + sectionId));
    }

    private InspectionItemEntity findItemOrThrow(String inspectionId, String itemId) {
        return itemRepository.findByIdAndInspectionId(itemId, inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such inspection item: " + itemId));
    }

    private ChecklistDtos.SectionListResponse toListSection(InspectionSectionEntity section, boolean expandItems) {
        String inspectionId = section.getInspection().getId();
        List<ChecklistDtos.ItemResponse> items = expandItems
                ? itemRepository.findAllBySectionIdOrderBySortOrder(section.getId()).stream()
                .map(item -> toItemResponse(item, inspectionId, false, false, false))
                .toList()
                : null;

        return new ChecklistDtos.SectionListResponse(
                section.getId(),
                "inspection_section",
                section.getInspection().getId(),
                section.getSectionKey(),
                section.getTitle(),
                section.getSortOrder(),
                progressService.progressForSection(section.getId()),
                defectCountService.countsForSection(section.getId()),
                hasNotes(section.getNotes()),
                items,
                section.getUpdatedAt()
        );
    }

    private ChecklistDtos.SectionDetailResponse toDetailSection(
            InspectionSectionEntity section,
            boolean expandItems,
            boolean expandDefects,
            boolean expandPhotos
    ) {
        String inspectionId = section.getInspection().getId();
        List<ChecklistDtos.ItemResponse> items = expandItems
                ? itemRepository.findAllBySectionIdOrderBySortOrder(section.getId()).stream()
                .map(item -> toItemResponse(item, inspectionId, expandDefects, expandPhotos, true))
                .toList()
                : null;

        return new ChecklistDtos.SectionDetailResponse(
                section.getId(),
                "inspection_section",
                inspectionId,
                section.getSectionKey(),
                section.getTitle(),
                section.getSortOrder(),
                section.getDescriptorSchema(),
                section.getDescriptors(),
                section.getNotes(),
                progressService.progressForSection(section.getId()),
                defectCountService.countsForSection(section.getId()),
                hasNotes(section.getNotes()),
                items,
                section.getUpdatedAt()
        );
    }

    private ChecklistDtos.ItemResponse toItemResponse(
            InspectionItemEntity item,
            String inspectionId,
            boolean expandDefects,
            boolean expandPhotos,
            boolean includeNestedExpands
    ) {
        List<Object> defects = null;
        if (includeNestedExpands && expandDefects) {
            defects = new java.util.ArrayList<>(defectService.listDefectResponsesForItem(item.getId(), inspectionId));
        }
        List<Object> photos = null;
        if (includeNestedExpands && expandPhotos) {
            photos = new java.util.ArrayList<>(photoService.listPhotoResponsesForItem(item.getId()));
        }

        return new ChecklistDtos.ItemResponse(
                item.getId(),
                "inspection_item",
                item.getSection().getId(),
                item.getTitle(),
                item.getSortOrder(),
                item.getStatus(),
                item.getNotInspectedReason(),
                item.isCustom(),
                defectCountService.countForItem(item.getId()),
                defects,
                photos,
                item.getUpdatedAt()
        );
    }

    private ChecklistDtos.ItemPatchResponse buildItemPatchResponse(
            InspectionItemEntity item,
            InspectionDtos.ProgressSummary sectionProgress
    ) {
        return new ChecklistDtos.ItemPatchResponse(
                item.getId(),
                "inspection_item",
                item.getSection().getId(),
                item.getTitle(),
                item.getSortOrder(),
                item.getStatus(),
                item.getNotInspectedReason(),
                item.isCustom(),
                defectCountService.countForItem(item.getId()),
                item.getUpdatedAt(),
                sectionProgress
        );
    }

    private static boolean hasNotes(String notes) {
        return notes != null && !notes.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}