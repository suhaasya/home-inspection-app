package com.homeinspection.pdf;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.ExpandParser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/v1/inspections/{inspectionId}")
public class PdfController {

    private static final Set<String> PDF_EXPANDS = Set.of("active_job");

    private final PdfJobService pdfJobService;

    public PdfController(PdfJobService pdfJobService) {
        this.pdfJobService = pdfJobService;
    }

    @PostMapping("/pdf_jobs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public PdfDtos.PdfJobResponse submitPdfJob(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @RequestBody(required = false) PdfDtos.CreatePdfJobRequest body
    ) {
        PdfDtos.CreatePdfJobRequest request = body != null ? body : new PdfDtos.CreatePdfJobRequest(null);
        return pdfJobService.submitJob(inspectionId, principal, request);
    }

    @GetMapping("/pdf_jobs/{jobId}")
    public PdfDtos.PdfJobResponse getPdfJob(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String jobId
    ) {
        return pdfJobService.getJob(inspectionId, jobId, principal);
    }

    @GetMapping("/pdf")
    public PdfDtos.InspectionPdfResponse getInspectionPdf(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @PathVariable String inspectionId
    ) {
        Set<String> expand = ExpandParser.parse(request, PDF_EXPANDS);
        return pdfJobService.getInspectionPdf(inspectionId, principal, expand.contains("active_job"));
    }
}