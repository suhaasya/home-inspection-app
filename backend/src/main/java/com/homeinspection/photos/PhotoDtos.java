package com.homeinspection.photos;

import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class PhotoDtos {

    private PhotoDtos() {
    }

    public record PatchPhotoRequest(
            @Size(max = 250) String caption,
            Integer sortOrder
    ) {
    }

    public record PhotoResponse(
            String id,
            String object,
            String inspection,
            String defect,
            String item,
            String imageUrl,
            String caption,
            int sortOrder,
            long fileSizeBytes,
            Instant created
    ) {
    }
}