package com.homeinspection.company;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.ExpandParser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

@RestController
@RequestMapping("/v1/company_settings")
public class CompanySettingsController {

    private final CompanySettingsService companySettingsService;

    public CompanySettingsController(CompanySettingsService companySettingsService) {
        this.companySettingsService = companySettingsService;
    }

    @GetMapping
    public CompanySettingsDtos.CompanySettingsResponse getCompanySettings(HttpServletRequest request) {
        Set<String> expand = ExpandParser.parse(request, CompanySettingsService.ALLOWED_EXPANDS);
        return companySettingsService.getSettings(expand);
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public CompanySettingsDtos.CompanySettingsResponse updateCompanySettings(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @Valid @RequestBody CompanySettingsDtos.UpdateCompanySettingsRequest body
    ) {
        Set<String> expand = ExpandParser.parse(request, CompanySettingsService.ALLOWED_EXPANDS);
        return companySettingsService.updateSettings(principal.id(), body, expand);
    }

    @PostMapping("/logo")
    @PreAuthorize("hasRole('ADMIN')")
    public CompanySettingsDtos.CompanySettingsResponse uploadLogo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file
    ) {
        Set<String> expand = ExpandParser.parse(request, CompanySettingsService.ALLOWED_EXPANDS);
        return companySettingsService.uploadLogo(principal.id(), file, expand);
    }

    @DeleteMapping("/logo")
    @PreAuthorize("hasRole('ADMIN')")
    public CompanySettingsDtos.CompanySettingsResponse deleteLogo(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request
    ) {
        Set<String> expand = ExpandParser.parse(request, CompanySettingsService.ALLOWED_EXPANDS);
        return companySettingsService.deleteLogo(principal.id(), expand);
    }
}