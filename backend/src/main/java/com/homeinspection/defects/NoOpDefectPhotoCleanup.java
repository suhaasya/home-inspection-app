package com.homeinspection.defects;

import org.springframework.stereotype.Component;

@Component
public class NoOpDefectPhotoCleanup implements DefectPhotoCleanup {

    @Override
    public void deletePhotosForDefect(String defectId) {
    }
}