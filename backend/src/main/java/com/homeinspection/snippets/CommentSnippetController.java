package com.homeinspection.snippets;

import com.homeinspection.auth.AuthenticatedUser;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.ExpandParser;
import com.homeinspection.common.web.StripeListResponse;
import com.homeinspection.defects.DefectSeverity;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/v1/comment_snippets")
public class CommentSnippetController {

    private final CommentSnippetService commentSnippetService;

    public CommentSnippetController(CommentSnippetService commentSnippetService) {
        this.commentSnippetService = commentSnippetService;
    }

    @GetMapping
    public StripeListResponse<CommentSnippetDtos.CommentSnippetResponse> listSnippets(
            HttpServletRequest request,
            @RequestParam(name = "section_key", required = false) String sectionKey,
            @RequestParam(required = false) DefectSeverity severity,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer limit,
            @RequestParam(name = "starting_after", required = false) String startingAfter,
            @RequestParam(name = "ending_before", required = false) String endingBefore
    ) {
        Set<String> expand = ExpandParser.parse(request, CommentSnippetService.LIST_EXPANDS);
        CursorPageRequest pageRequest = CursorPageRequest.of(limit, startingAfter, endingBefore);
        return commentSnippetService.listSnippets(
                sectionKey,
                severity,
                search,
                expand.contains("data.created_by"),
                pageRequest
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public CommentSnippetDtos.CommentSnippetResponse createSnippet(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CommentSnippetDtos.CreateCommentSnippetRequest body
    ) {
        return commentSnippetService.createSnippet(principal.id(), body);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CommentSnippetDtos.CommentSnippetResponse patchSnippet(
            @PathVariable String id,
            @Valid @RequestBody CommentSnippetDtos.PatchCommentSnippetRequest body
    ) {
        return commentSnippetService.patchSnippet(id, body);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public DeletedResponse deleteSnippet(@PathVariable String id) {
        return commentSnippetService.deleteSnippet(id);
    }
}