package com.homeinspection.photos;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.ExpandParser;
import com.homeinspection.inspections.InspectionDtos;
import com.homeinspection.inspections.InspectionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

@RestController
@RequestMapping("/v1/inspections/{inspectionId}")
public class PhotoController {

    private final PhotoService photoService;
    private final InspectionService inspectionService;

    public PhotoController(PhotoService photoService, InspectionService inspectionService) {
        this.photoService = photoService;
        this.inspectionService = inspectionService;
    }

    @PostMapping("/cover_photo")
    public InspectionDtos.InspectionResponse uploadCoverPhoto(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @PathVariable String inspectionId,
            @RequestParam("file") MultipartFile file
    ) {
        Set<String> expand = ExpandParser.parse(request, InspectionService.DETAIL_ALLOWED_EXPANDS);
        photoService.uploadCoverPhoto(inspectionId, principal, file);
        return inspectionService.getInspection(
                inspectionId,
                principal,
                expand.contains("inspector"),
                expand.contains("sections")
        );
    }

    @DeleteMapping("/cover_photo")
    public DeletedResponse deleteCoverPhoto(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId
    ) {
        return photoService.deleteCoverPhoto(inspectionId, principal);
    }

    @PostMapping("/photos")
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoDtos.PhotoResponse uploadPhoto(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "defect_id", required = false) String defectId,
            @RequestParam(name = "item_id", required = false) String itemId,
            @RequestParam(required = false) String caption
    ) {
        return photoService.uploadPhoto(inspectionId, principal, file, defectId, itemId, caption);
    }

    @PatchMapping("/photos/{photoId}")
    public PhotoDtos.PhotoResponse patchPhoto(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String photoId,
            @Valid @RequestBody PhotoDtos.PatchPhotoRequest body
    ) {
        return photoService.patchPhoto(inspectionId, photoId, principal, body);
    }

    @DeleteMapping("/photos/{photoId}")
    public DeletedResponse deletePhoto(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String photoId
    ) {
        return photoService.deletePhoto(inspectionId, photoId, principal);
    }
}