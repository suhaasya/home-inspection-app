package com.homeinspection.defects;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.ExpandParser;
import com.homeinspection.common.web.CursorListResponse;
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
@RequestMapping("/v1/inspections/{inspectionId}")
public class DefectController {

    private final DefectService defectService;

    public DefectController(DefectService defectService) {
        this.defectService = defectService;
    }

    @GetMapping("/defects")
    public CursorListResponse<DefectDtos.DefectResponse> listDefects(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            HttpServletRequest request,
            @RequestParam(required = false) String section,
            @RequestParam(required = false) String item,
            @RequestParam(required = false) DefectSeverity severity,
            @RequestParam(required = false) Integer limit,
            @RequestParam(name = "starting_after", required = false) String startingAfter,
            @RequestParam(name = "ending_before", required = false) String endingBefore
    ) {
        Set<String> expand = ExpandParser.parse(request, DefectService.LIST_EXPANDS);
        CursorPageRequest pageRequest = CursorPageRequest.of(limit, startingAfter, endingBefore);
        return defectService.listDefects(
                inspectionId,
                principal,
                section,
                item,
                severity,
                expand.contains("data.photos"),
                pageRequest
        );
    }

    @PostMapping("/items/{itemId}/defects")
    @ResponseStatus(HttpStatus.CREATED)
    public DefectDtos.DefectResponse createDefect(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String itemId,
            @Valid @RequestBody DefectDtos.CreateDefectRequest body
    ) {
        return defectService.createDefect(inspectionId, itemId, principal, body);
    }

    @PatchMapping("/defects/{defectId}")
    public DefectDtos.DefectResponse patchDefect(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String defectId,
            @Valid @RequestBody DefectDtos.PatchDefectRequest body
    ) {
        return defectService.patchDefect(inspectionId, defectId, principal, body);
    }

    @DeleteMapping("/defects/{defectId}")
    public DeletedResponse deleteDefect(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String inspectionId,
            @PathVariable String defectId
    ) {
        return defectService.deleteDefect(inspectionId, defectId, principal);
    }
}