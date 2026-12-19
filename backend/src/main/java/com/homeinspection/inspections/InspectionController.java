package com.homeinspection.inspections;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.CursorPageRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/v1/inspections")
public class InspectionController {

    private final InspectionService inspectionService;

    public InspectionController(InspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @GetMapping
    public StripeListResponse<InspectionDtos.InspectionResponse> listInspections(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) InspectionStatus status,
            @RequestParam(required = false) String inspector,
            @RequestParam(required = false) Integer limit,
            @RequestParam(name = "starting_after", required = false) String startingAfter,
            @RequestParam(name = "ending_before", required = false) String endingBefore
    ) {
        Set<String> expand = ExpandParser.parse(request, InspectionService.LIST_ALLOWED_EXPANDS);
        CursorPageRequest pageRequest = CursorPageRequest.of(limit, startingAfter, endingBefore);
        return inspectionService.listInspections(
                principal,
                search,
                status,
                inspector,
                expand.contains("data.inspector"),
                pageRequest
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionDtos.InspectionResponse createInspection(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @Valid @RequestBody InspectionDtos.CreateInspectionRequest body
    ) {
        Set<String> expand = ExpandParser.parse(request, InspectionService.DETAIL_ALLOWED_EXPANDS);
        return inspectionService.createInspection(principal, body, expand.contains("inspector"));
    }

    @GetMapping("/{id}")
    public InspectionDtos.InspectionResponse getInspection(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @PathVariable String id
    ) {
        Set<String> expand = ExpandParser.parse(request, InspectionService.DETAIL_ALLOWED_EXPANDS);
        return inspectionService.getInspection(
                id,
                principal,
                expand.contains("inspector"),
                expand.contains("sections")
        );
    }

    @PatchMapping("/{id}")
    public InspectionDtos.InspectionResponse patchInspection(
            @AuthenticationPrincipal AuthenticatedUser principal,
            HttpServletRequest request,
            @PathVariable String id,
            @Valid @RequestBody InspectionDtos.PatchInspectionRequest body
    ) {
        Set<String> expand = ExpandParser.parse(request, InspectionService.DETAIL_ALLOWED_EXPANDS);
        return inspectionService.patchInspection(
                id,
                principal,
                body,
                expand.contains("inspector"),
                expand.contains("sections")
        );
    }

    @DeleteMapping("/{id}")
    public DeletedResponse deleteInspection(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id
    ) {
        return inspectionService.softDeleteInspection(id, principal);
    }
}