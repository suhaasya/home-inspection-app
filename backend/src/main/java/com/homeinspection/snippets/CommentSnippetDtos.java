package com.homeinspection.snippets;

import com.homeinspection.defects.DefectSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class CommentSnippetDtos {

    private CommentSnippetDtos() {
    }

    public record CreateCommentSnippetRequest(
            @NotBlank @Size(max = 60) String sectionKey,
            @NotBlank @Size(max = 160) String title,
            @NotNull DefectSeverity defaultSeverity,
            @NotBlank String description,
            @NotBlank String recommendation
    ) {
    }

    public record PatchCommentSnippetRequest(
            @Size(max = 60) String sectionKey,
            @Size(max = 160) String title,
            DefectSeverity defaultSeverity,
            String description,
            String recommendation
    ) {
    }

    public record CommentSnippetResponse(
            String id,
            String object,
            String sectionKey,
            String title,
            DefectSeverity defaultSeverity,
            String description,
            String recommendation,
            Object createdBy,
            Instant created,
            Instant updated
    ) {
    }
}