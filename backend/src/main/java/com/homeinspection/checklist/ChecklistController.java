package com.homeinspection.checklist;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.ExpandParser;
import com.homeinspection.common.web.StripeListResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/v1/inspections/{inspectionId}")
public class ChecklistController {

    private final ChecklistService checklistService;

    public ChecklistController(ChecklistService checklistService) {
        this.checklistService = checklistService;
    }

    @GetMapping("/sections")
    public StripeListResponse<ChecklistDtos.SectionListResponse> listSections(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            HttpServletRequest request
    ) {
        Set<String> expand = ExpandParser.parse(request, ChecklistService.SECTION_LIST_EXPANDS);
        return checklistService.listSections(inspectionId, principal, expand.contains("data.items"));
    }

    @GetMapping("/sections/{sectionId}")
    public ChecklistDtos.SectionDetailResponse getSection(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String sectionId,
            HttpServletRequest request
    ) {
        Set<String> expand = ExpandParser.parse(request, ChecklistService.SECTION_DETAIL_EXPANDS);
        return checklistService.getSection(
                inspectionId,
                sectionId,
                principal,
                expand.contains("items"),
                expand.contains("items.defects"),
                expand.contains("items.photos")
        );
    }

    @PatchMapping("/sections/{sectionId}")
    public ChecklistDtos.SectionDetailResponse patchSection(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String sectionId,
            @Valid @RequestBody ChecklistDtos.PatchSectionRequest body
    ) {
        return checklistService.patchSection(inspectionId, sectionId, principal, body);
    }

    @PostMapping("/sections/{sectionId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ChecklistDtos.ItemResponse createCustomItem(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String sectionId,
            @Valid @RequestBody ChecklistDtos.CreateCustomItemRequest body
    ) {
        return checklistService.createCustomItem(inspectionId, sectionId, principal, body);
    }

    @PatchMapping("/items/{itemId}")
    public ChecklistDtos.ItemPatchResponse patchItem(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String itemId,
            @Valid @RequestBody ChecklistDtos.PatchItemRequest body
    ) {
        return checklistService.patchItem(inspectionId, itemId, principal, body);
    }

    @DeleteMapping("/items/{itemId}")
    public DeletedResponse deleteItem(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String itemId
    ) {
        return checklistService.deleteCustomItem(inspectionId, itemId, principal);
    }
}