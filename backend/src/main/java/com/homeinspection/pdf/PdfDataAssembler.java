package com.homeinspection.pdf;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homeinspection.checklist.InspectionItemEntity;
import com.homeinspection.checklist.InspectionItemRepository;
import com.homeinspection.checklist.InspectionSectionEntity;
import com.homeinspection.checklist.InspectionSectionRepository;
import com.homeinspection.company.CompanySettingsEntity;
import com.homeinspection.company.CompanySettingsRepository;
import com.homeinspection.defects.DefectEntity;
import com.homeinspection.defects.DefectRepository;
import com.homeinspection.defects.DefectSeverity;
import com.homeinspection.inspections.InspectionEntity;
import com.homeinspection.inspections.InspectionRepository;
import com.homeinspection.media.MediaStorageService;
import com.homeinspection.photos.PhotoEntity;
import com.homeinspection.photos.PhotoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PdfDataAssembler {

    private static final Set<DefectSeverity> EXECUTIVE_SEVERITIES = EnumSet.of(
            DefectSeverity.SAFETY_HAZARD,
            DefectSeverity.MAJOR
    );

    private final InspectionRepository inspectionRepository;
    private final CompanySettingsRepository companySettingsRepository;
    private final InspectionSectionRepository sectionRepository;
    private final InspectionItemRepository itemRepository;
    private final DefectRepository defectRepository;
    private final PhotoRepository photoRepository;
    private final MediaStorageService mediaStorageService;
    private final ObjectMapper objectMapper;

    public PdfDataAssembler(
            InspectionRepository inspectionRepository,
            CompanySettingsRepository companySettingsRepository,
            InspectionSectionRepository sectionRepository,
            InspectionItemRepository itemRepository,
            DefectRepository defectRepository,
            PhotoRepository photoRepository,
            MediaStorageService mediaStorageService,
            ObjectMapper objectMapper
    ) {
        this.inspectionRepository = inspectionRepository;
        this.companySettingsRepository = companySettingsRepository;
        this.sectionRepository = sectionRepository;
        this.itemRepository = itemRepository;
        this.defectRepository = defectRepository;
        this.photoRepository = photoRepository;
        this.mediaStorageService = mediaStorageService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public void writeWorkspace(String inspectionId, Path jobDir) throws IOException {
        Map<String, String> assetFilesToStorageKeys = new HashMap<>();
        PdfReportDocument document = buildDocument(inspectionId, assetFilesToStorageKeys);

        Path assetsDir = jobDir.resolve("assets");
        Files.createDirectories(assetsDir);

        if (document.company().logoFile() != null) {
            downloadAsset(assetsDir, document.company().logoFile(), assetFilesToStorageKeys);
        }
        if (document.inspection().coverFile() != null) {
            downloadAsset(assetsDir, document.inspection().coverFile(), assetFilesToStorageKeys);
        }
        for (String assetFile : assetFilesToStorageKeys.keySet()) {
            if (assetFile.startsWith("photo-")) {
                downloadAsset(assetsDir, assetFile, assetFilesToStorageKeys);
            }
        }

        objectMapper.writerWithDefaultPrettyPrinter().writeValue(jobDir.resolve("data.json").toFile(), document);
    }

    private void downloadAsset(Path assetsDir, String fileName, Map<String, String> assetFilesToStorageKeys)
            throws IOException {
        String storageKey = assetFilesToStorageKeys.get(fileName);
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        Files.write(assetsDir.resolve(fileName), mediaStorageService.downloadBytes(storageKey));
    }

    private PdfReportDocument buildDocument(String inspectionId, Map<String, String> assetFilesToStorageKeys) {
        InspectionEntity inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow();
        CompanySettingsEntity company = companySettingsRepository.findSingletonWithUpdatedBy()
                .orElseThrow();

        String logoFile = registerAsset(
                assetFilesToStorageKeys,
                "logo",
                company.getLogoStorageKey()
        );
        String coverFile = registerAsset(
                assetFilesToStorageKeys,
                "cover",
                inspection.getCoverPhotoStorageKey()
        );

        PdfReportDocument.CompanySection companySection = new PdfReportDocument.CompanySection(
                company.getCompanyName(),
                company.getPhone(),
                company.getEmail(),
                company.getWebsite(),
                company.getDefaultDisclaimer(),
                logoFile
        );

        String propertyType = inspection.getPropertyType() != null
                ? inspection.getPropertyType().name()
                : null;
        PdfReportDocument.InspectionSection inspectionSection = new PdfReportDocument.InspectionSection(
                inspection.getPropertyAddress(),
                inspection.getClientName(),
                inspection.getInspectionDate().toString(),
                inspection.getWeather(),
                propertyType,
                inspection.getYearBuilt(),
                inspection.getSqFt(),
                inspection.getInspector().getName(),
                inspection.getInspector().getLicenseNumber(),
                coverFile
        );

        List<DefectEntity> allDefects = defectRepository.findAllByInspectionIdOrdered(inspectionId);
        List<PdfReportDocument.DefectSection> executive = allDefects.stream()
                .filter(defect -> EXECUTIVE_SEVERITIES.contains(defect.getSeverity()))
                .map(defect -> toDefectSection(defect, true, assetFilesToStorageKeys))
                .toList();

        List<PdfReportDocument.ChecklistSection> sections = new ArrayList<>();
        for (InspectionSectionEntity section : sectionRepository.findAllByInspectionIdOrderBySortOrder(inspectionId)) {
            List<PdfReportDocument.ItemSection> items = itemRepository
                    .findAllBySectionIdOrderBySortOrder(section.getId()).stream()
                    .map(item -> toItemSection(item, assetFilesToStorageKeys))
                    .toList();
            sections.add(new PdfReportDocument.ChecklistSection(section.getTitle(), items));
        }

        return new PdfReportDocument(companySection, inspectionSection, executive, sections);
    }

    private PdfReportDocument.ItemSection toItemSection(
            InspectionItemEntity item,
            Map<String, String> assetFilesToStorageKeys
    ) {
        List<PdfReportDocument.DefectSection> defects = defectRepository.findAllByItemIdOrderBySortOrder(item.getId())
                .stream()
                .map(defect -> toDefectSection(defect, false, assetFilesToStorageKeys))
                .toList();
        List<PdfReportDocument.PhotoRef> photos = photoRepository
                .findAllByItem_IdOrderBySortOrderAscIdAsc(item.getId()).stream()
                .map(photo -> toPhotoRef(photo, assetFilesToStorageKeys))
                .toList();
        String status = item.getStatus() != null ? item.getStatus().name() : "UNSET";
        return new PdfReportDocument.ItemSection(
                item.getTitle(),
                status,
                item.getNotInspectedReason(),
                defects,
                photos
        );
    }

    private PdfReportDocument.DefectSection toDefectSection(
            DefectEntity defect,
            boolean includeContext,
            Map<String, String> assetFilesToStorageKeys
    ) {
        String sectionTitle = includeContext ? defect.getItem().getSection().getTitle() : null;
        String itemTitle = includeContext ? defect.getItem().getTitle() : null;
        List<PdfReportDocument.PhotoRef> photos = photoRepository
                .findAllByDefect_IdOrderBySortOrderAscIdAsc(defect.getId()).stream()
                .map(photo -> toPhotoRef(photo, assetFilesToStorageKeys))
                .toList();
        return new PdfReportDocument.DefectSection(
                defect.getSeverity().name(),
                defect.getTitle(),
                defect.getLocation(),
                defect.getDescription(),
                defect.getRecommendation(),
                sectionTitle,
                itemTitle,
                photos
        );
    }

    private PdfReportDocument.PhotoRef toPhotoRef(PhotoEntity photo, Map<String, String> assetFilesToStorageKeys) {
        String file = "photo-" + photo.getId() + extensionOf(photo.getStorageKey());
        assetFilesToStorageKeys.put(file, photo.getStorageKey());
        return new PdfReportDocument.PhotoRef(file, photo.getCaption());
    }

    private static String registerAsset(Map<String, String> assetFilesToStorageKeys, String baseName, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return null;
        }
        String file = baseName + extensionOf(storageKey);
        assetFilesToStorageKeys.put(file, storageKey);
        return file;
    }

    private static String extensionOf(String storageKey) {
        int index = storageKey.lastIndexOf('.');
        if (index < 0 || index >= storageKey.length() - 1) {
            return ".jpg";
        }
        return storageKey.substring(index);
    }
}