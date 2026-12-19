package com.homeinspection.photos;

import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.inspections.InspectionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Component
public class PhotoStore {

    private final PhotoRepository photoRepository;
    private final InspectionRepository inspectionRepository;

    public PhotoStore(PhotoRepository photoRepository, InspectionRepository inspectionRepository) {
        this.photoRepository = photoRepository;
        this.inspectionRepository = inspectionRepository;
    }

    @Transactional
    public PhotoEntity savePhoto(PhotoEntity photo, String inspectionId, Instant now) {
        touchInspection(inspectionId, now);
        return photoRepository.save(photo);
    }

    @Transactional
    public void deletePhoto(PhotoEntity photo, String inspectionId, Instant now) {
        photoRepository.delete(photo);
        touchInspection(inspectionId, now);
    }

    @Transactional
    public void deleteAll(List<PhotoEntity> photos, String inspectionId, Instant now) {
        photoRepository.deleteAll(photos);
        if (!photos.isEmpty()) {
            touchInspection(inspectionId, now);
        }
    }

    @Transactional
    public PhotoEntity savePatched(PhotoEntity photo, String inspectionId, Instant now) {
        touchInspection(inspectionId, now);
        return photoRepository.save(photo);
    }

    @Transactional
    public CoverSwapResult replaceCoverKey(String inspectionId, String newKey, Instant now) {
        InspectionEntity inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow();
        String previous = inspection.getCoverPhotoStorageKey();
        if (newKey == null) {
            inspection.clearCoverPhotoStorageKey(now);
        } else {
            inspection.replaceCoverPhotoStorageKey(newKey, now);
        }
        inspectionRepository.save(inspection);
        return new CoverSwapResult(previous);
    }

    public record CoverSwapResult(String previousCoverKey) {
    }

    private void touchInspection(String inspectionId, Instant now) {
        InspectionEntity inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow();
        inspection.touchPhotosUpdated(now);
        inspectionRepository.save(inspection);
    }
}