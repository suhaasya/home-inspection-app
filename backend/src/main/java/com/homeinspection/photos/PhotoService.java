package com.homeinspection.photos;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.checklist.InspectionItemEntity;
import com.homeinspection.checklist.InspectionItemRepository;
import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.defects.DefectEntity;
import com.homeinspection.defects.DefectRepository;
import com.homeinspection.inspections.InspectionAccessService;
import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.media.ImageFileValidator;
import com.homeinspection.media.MediaStorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;

@Service
public class PhotoService {

    private static final long MAX_PHOTO_BYTES = 10L * 1024 * 1024;
    private static final int MAX_DEFECT_PHOTOS = 6;
    private static final int MAX_ITEM_PHOTOS = 4;

    private final InspectionAccessService accessService;
    private final DefectRepository defectRepository;
    private final InspectionItemRepository itemRepository;
    private final PhotoRepository photoRepository;
    private final PhotoStore photoStore;
    private final PrefixedIdGenerator idGenerator;
    private final ImageFileValidator imageValidator;
    private final MediaStorageService mediaStorageService;

    public PhotoService(
            InspectionAccessService accessService,
            DefectRepository defectRepository,
            InspectionItemRepository itemRepository,
            PhotoRepository photoRepository,
            PhotoStore photoStore,
            PrefixedIdGenerator idGenerator,
            ImageFileValidator imageValidator,
            MediaStorageService mediaStorageService
    ) {
        this.accessService = accessService;
        this.defectRepository = defectRepository;
        this.itemRepository = itemRepository;
        this.photoRepository = photoRepository;
        this.photoStore = photoStore;
        this.idGenerator = idGenerator;
        this.imageValidator = imageValidator;
        this.mediaStorageService = mediaStorageService;
    }

    public void uploadCoverPhoto(
            String inspectionId,
            AuthenticatedUser currentUser,
            MultipartFile file
    ) {
        accessService.requireAccess(inspectionId, currentUser);
        ImageFileValidator.ValidatedImage validated = imageValidator.validate(file, MAX_PHOTO_BYTES);
        String photoId = idGenerator.generate(IdPrefix.PHO);
        String storageKey = "inspections/" + inspectionId + "/cover/" + photoId + "." + validated.extension();

        uploadToStorage(file, validated, storageKey);

        Instant now = Instant.now();
        PhotoStore.CoverSwapResult swap;
        try {
            swap = photoStore.replaceCoverKey(inspectionId, storageKey, now);
        } catch (RuntimeException ex) {
            mediaStorageService.deleteQuietly(storageKey);
            throw ex;
        }
        mediaStorageService.deleteQuietly(swap.previousCoverKey());
    }

    public DeletedResponse deleteCoverPhoto(String inspectionId, AuthenticatedUser currentUser) {
        accessService.requireAccess(inspectionId, currentUser);
        Instant now = Instant.now();
        PhotoStore.CoverSwapResult swap = photoStore.replaceCoverKey(inspectionId, null, now);
        mediaStorageService.deleteQuietly(swap.previousCoverKey());
        return DeletedResponse.of(inspectionId, "cover_photo");
    }

    public PhotoDtos.PhotoResponse uploadPhoto(
            String inspectionId,
            AuthenticatedUser currentUser,
            MultipartFile file,
            String defectId,
            String itemId,
            String caption
    ) {
        InspectionEntity inspection = accessService.requireAccess(inspectionId, currentUser);

        boolean hasDefect = defectId != null && !defectId.isBlank();
        boolean hasItem = itemId != null && !itemId.isBlank();
        if (hasDefect == hasItem) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "Exactly one of defect_id or item_id is required.",
                    hasDefect ? "item_id" : "defect_id"
            );
        }

        DefectEntity defect = null;
        InspectionItemEntity item = null;
        int sortOrder;
        if (hasDefect) {
            defect = defectRepository.findByIdAndInspectionId(defectId.trim(), inspectionId)
                    .orElseThrow(() -> ApiException.notFound("No such defect: " + defectId));
            long count = photoRepository.countByDefect_Id(defect.getId());
            if (count >= MAX_DEFECT_PHOTOS) {
                throw photoLimitExceeded();
            }
            sortOrder = photoRepository.findMaxSortOrderByDefectId(defect.getId()) + 1;
        } else {
            item = itemRepository.findByIdAndInspectionId(itemId.trim(), inspectionId)
                    .orElseThrow(() -> ApiException.notFound("No such inspection item: " + itemId));
            long count = photoRepository.countByItem_Id(item.getId());
            if (count >= MAX_ITEM_PHOTOS) {
                throw photoLimitExceeded();
            }
            sortOrder = photoRepository.findMaxSortOrderByItemId(item.getId()) + 1;
        }

        ImageFileValidator.ValidatedImage validated = imageValidator.validate(file, MAX_PHOTO_BYTES);
        String photoId = idGenerator.generate(IdPrefix.PHO);
        String storageKey = "inspections/" + inspectionId + "/photos/" + photoId + "." + validated.extension();
        uploadToStorage(file, validated, storageKey);

        Instant now = Instant.now();
        String trimmedCaption = trimCaption(caption);
        PhotoEntity entity = new PhotoEntity(
                photoId,
                inspection,
                defect,
                item,
                storageKey,
                trimmedCaption,
                sortOrder,
                validated.sizeBytes(),
                now
        );
        try {
            photoStore.savePhoto(entity, inspectionId, now);
        } catch (RuntimeException ex) {
            mediaStorageService.deleteQuietly(storageKey);
            throw ex;
        }
        return toResponse(entity);
    }

    public PhotoDtos.PhotoResponse patchPhoto(
            String inspectionId,
            String photoId,
            AuthenticatedUser currentUser,
            PhotoDtos.PatchPhotoRequest request
    ) {
        accessService.requireAccess(inspectionId, currentUser);
        PhotoEntity photo = findPhotoOrThrow(inspectionId, photoId);
        Instant now = Instant.now();
        photo.applyPatch(trimCaption(request.caption()), request.sortOrder());
        PhotoEntity saved = photoStore.savePatched(photo, inspectionId, now);
        return toResponse(saved);
    }

    public DeletedResponse deletePhoto(
            String inspectionId,
            String photoId,
            AuthenticatedUser currentUser
    ) {
        accessService.requireAccess(inspectionId, currentUser);
        PhotoEntity photo = findPhotoOrThrow(inspectionId, photoId);
        String id = photo.getId();
        String key = photo.getStorageKey();
        photoStore.deletePhoto(photo, inspectionId, Instant.now());
        mediaStorageService.deleteQuietly(key);
        return DeletedResponse.of(id, "photo");
    }

    public List<PhotoDtos.PhotoResponse> listPhotoResponsesForDefect(String defectId) {
        return photoRepository.findAllByDefect_IdOrderBySortOrderAscIdAsc(defectId).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<PhotoDtos.PhotoResponse> listPhotoResponsesForItem(String itemId) {
        return photoRepository.findAllByItem_IdOrderBySortOrderAscIdAsc(itemId).stream()
                .map(this::toResponse)
                .toList();
    }

    private PhotoEntity findPhotoOrThrow(String inspectionId, String photoId) {
        return photoRepository.findByIdAndInspectionId(photoId, inspectionId)
                .orElseThrow(() -> ApiException.notFound("No such photo: " + photoId));
    }

    private void uploadToStorage(
            MultipartFile file,
            ImageFileValidator.ValidatedImage validated,
            String storageKey
    ) {
        try (InputStream is = file.getInputStream()) {
            mediaStorageService.upload(storageKey, is, validated.contentType(), validated.sizeBytes());
        } catch (IOException ex) {
            throw ApiException.invalidRequest("parameter_invalid", "Unable to read uploaded file.", "file");
        }
    }

    private PhotoDtos.PhotoResponse toResponse(PhotoEntity photo) {
        String inspectionId = photo.getInspection().getId();
        String defectId = photo.getDefect() != null ? photo.getDefect().getId() : null;
        String itemId = photo.getItem() != null ? photo.getItem().getId() : null;
        return new PhotoDtos.PhotoResponse(
                photo.getId(),
                "photo",
                inspectionId,
                defectId,
                itemId,
                mediaStorageService.generatePresignedGetUrl(photo.getStorageKey()),
                photo.getCaption(),
                photo.getSortOrder(),
                photo.getFileSizeBytes(),
                photo.getCreatedAt()
        );
    }

    private static ApiException photoLimitExceeded() {
        return ApiException.invalidRequest(
                "photo_limit_exceeded",
                "This target already has the maximum number of photos allowed.",
                null
        );
    }

    private static String trimCaption(String caption) {
        if (caption == null) {
            return null;
        }
        String trimmed = caption.trim();
        if (trimmed.length() > 250) {
            throw ApiException.invalidRequest(
                    "parameter_invalid",
                    "caption must be at most 250 characters.",
                    "caption"
            );
        }
        return trimmed.isEmpty() ? null : trimmed;
    }
}