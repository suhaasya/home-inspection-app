package com.homeinspection.photos;

import com.homeinspection.defects.DefectPhotoCleanup;
import com.homeinspection.media.MediaStorageService;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PhotoCleanupService implements DefectPhotoCleanup {

    private final PhotoRepository photoRepository;
    private final MediaStorageService mediaStorageService;

    public PhotoCleanupService(PhotoRepository photoRepository, MediaStorageService mediaStorageService) {
        this.photoRepository = photoRepository;
        this.mediaStorageService = mediaStorageService;
    }

    @Override
    public void deletePhotosForDefect(String defectId) {
        deletePhotos(photoRepository.findAllByDefect_IdOrderBySortOrderAscIdAsc(defectId));
    }

    @Override
    public void deletePhotosForItem(String itemId) {
        deletePhotos(photoRepository.findAllByItem_IdOrderBySortOrderAscIdAsc(itemId));
    }

    private void deletePhotos(List<PhotoEntity> photos) {
        for (PhotoEntity photo : photos) {
            mediaStorageService.deleteQuietly(photo.getStorageKey());
        }
        photoRepository.deleteAll(photos);
    }
}