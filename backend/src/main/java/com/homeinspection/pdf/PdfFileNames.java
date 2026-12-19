package com.homeinspection.pdf;

import java.time.LocalDate;

public final class PdfFileNames {

    private PdfFileNames() {
    }

    public static String forInspection(String propertyAddress, LocalDate inspectionDate) {
        String slug = propertyAddress.trim()
                .replaceAll("[^A-Za-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.isEmpty()) {
            slug = "Property";
        }
        String datePart = inspectionDate != null ? inspectionDate.toString() : LocalDate.now().toString();
        return "Inspection-" + slug + "-" + datePart + ".pdf";
    }
}