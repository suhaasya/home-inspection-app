package com.homeinspection.defects;

public interface DefectPhotoCleanup {

    void deletePhotosForDefect(String defectId);

    void deletePhotosForItem(String itemId);
}