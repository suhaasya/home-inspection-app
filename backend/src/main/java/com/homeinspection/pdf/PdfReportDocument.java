package com.homeinspection.pdf;

import java.util.List;

public record PdfReportDocument(
        CompanySection company,
        InspectionSection inspection,
        List<DefectSection> executiveSummary,
        List<ChecklistSection> sections
) {

    public record CompanySection(
            String name,
            String phone,
            String email,
            String website,
            String disclaimer,
            String logoFile
    ) {
    }

    public record InspectionSection(
            String address,
            String clientName,
            String inspectionDate,
            String weather,
            String propertyType,
            Integer yearBuilt,
            Integer sqFt,
            String inspectorName,
            String inspectorLicense,
            String coverFile
    ) {
    }

    public record PhotoRef(String file, String caption) {
    }

    public record DefectSection(
            String severity,
            String title,
            String location,
            String description,
            String recommendation,
            String sectionTitle,
            String itemTitle,
            List<PhotoRef> photos
    ) {
    }

    public record ItemSection(
            String title,
            String status,
            String notInspectedReason,
            List<DefectSection> defects,
            List<PhotoRef> photos
    ) {
    }

    public record ChecklistSection(String title, List<ItemSection> items) {
    }
}