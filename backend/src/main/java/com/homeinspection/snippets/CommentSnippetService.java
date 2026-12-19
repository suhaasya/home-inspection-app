package com.homeinspection.snippets;

import com.homeinspection.common.error.ApiException;
import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import com.homeinspection.common.web.CursorPageRequest;
import com.homeinspection.common.web.DeletedResponse;
import com.homeinspection.common.web.StripeListResponse;
import com.homeinspection.defects.DefectSeverity;
import com.homeinspection.users.UserEntity;
import com.homeinspection.users.UserRepository;
import com.homeinspection.users.UserResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class CommentSnippetService {

    public static final Set<String> LIST_EXPANDS = Set.of("data.created_by");

    private final CommentSnippetRepository snippetRepository;
    private final UserRepository userRepository;
    private final PrefixedIdGenerator idGenerator;

    public CommentSnippetService(
            CommentSnippetRepository snippetRepository,
            UserRepository userRepository,
            PrefixedIdGenerator idGenerator
    ) {
        this.snippetRepository = snippetRepository;
        this.userRepository = userRepository;
        this.idGenerator = idGenerator;
    }

    @Transactional(readOnly = true)
    public StripeListResponse<CommentSnippetDtos.CommentSnippetResponse> listSnippets(
            String sectionKey,
            DefectSeverity severity,
            String search,
            boolean expandCreatedBy,
            CursorPageRequest pageRequest
    ) {
        boolean reverseOrder = pageRequest.endingBefore() != null;
        Sort sort = reverseOrder ? Sort.by(Sort.Direction.ASC, "id") : Sort.by(Sort.Direction.DESC, "id");
        Specification<CommentSnippetEntity> spec = buildSpec(sectionKey, severity, search, pageRequest);

        List<CommentSnippetEntity> fetched = snippetRepository.findAll(
                spec,
                PageRequest.of(0, pageRequest.limit() + 1, sort)
        ).getContent();

        boolean hasMore = fetched.size() > pageRequest.limit();
        List<CommentSnippetEntity> pageItems = new ArrayList<>(hasMore ? fetched.subList(0, pageRequest.limit()) : fetched);
        if (reverseOrder) {
            Collections.reverse(pageItems);
        }

        List<CommentSnippetDtos.CommentSnippetResponse> data = pageItems.stream()
                .map(entity -> toResponse(entity, expandCreatedBy))
                .toList();
        return StripeListResponse.of("/v1/comment_snippets", hasMore, data);
    }

    @Transactional
    public CommentSnippetDtos.CommentSnippetResponse createSnippet(
            String adminUserId,
            CommentSnippetDtos.CreateCommentSnippetRequest request
    ) {
        Instant now = Instant.now();
        UserEntity creator = userRepository.getReferenceById(adminUserId);
        CommentSnippetEntity entity = new CommentSnippetEntity(
                idGenerator.generate(IdPrefix.SNP),
                request.sectionKey().trim(),
                request.title().trim(),
                request.defaultSeverity(),
                request.description().trim(),
                request.recommendation().trim(),
                creator,
                now
        );
        snippetRepository.save(entity);
        return toResponse(entity, false);
    }

    @Transactional
    public CommentSnippetDtos.CommentSnippetResponse patchSnippet(
            String snippetId,
            CommentSnippetDtos.PatchCommentSnippetRequest request
    ) {
        CommentSnippetEntity entity = findOrThrow(snippetId);
        if (request.title() != null && request.title().isBlank()) {
            throw ApiException.invalidRequest("parameter_invalid", "title must not be blank.", "title");
        }
        entity.applyPatch(
                request.sectionKey() != null ? request.sectionKey().trim() : null,
                request.title() != null ? request.title().trim() : null,
                request.defaultSeverity(),
                request.description() != null ? request.description().trim() : null,
                request.recommendation() != null ? request.recommendation().trim() : null,
                Instant.now()
        );
        snippetRepository.save(entity);
        return toResponse(entity, false);
    }

    @Transactional
    public DeletedResponse deleteSnippet(String snippetId) {
        CommentSnippetEntity entity = findOrThrow(snippetId);
        snippetRepository.delete(entity);
        return DeletedResponse.of(entity.getId(), "comment_snippet");
    }

    @Transactional(readOnly = true)
    public long countSeededSnippets() {
        return snippetRepository.count();
    }

    private CommentSnippetEntity findOrThrow(String snippetId) {
        return snippetRepository.findById(snippetId)
                .orElseThrow(() -> ApiException.notFound("No such comment snippet: " + snippetId));
    }

    private CommentSnippetDtos.CommentSnippetResponse toResponse(CommentSnippetEntity entity, boolean expandCreatedBy) {
        Object createdByValue = null;
        UserEntity createdBy = entity.getCreatedBy();
        if (createdBy != null) {
            createdByValue = expandCreatedBy ? UserResponse.from(createdBy) : createdBy.getId();
        }
        return new CommentSnippetDtos.CommentSnippetResponse(
                entity.getId(),
                "comment_snippet",
                entity.getSectionKey(),
                entity.getTitle(),
                entity.getDefaultSeverity(),
                entity.getDescription(),
                entity.getRecommendation(),
                createdByValue,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static Specification<CommentSnippetEntity> buildSpec(
            String sectionKey,
            DefectSeverity severity,
            String search,
            CursorPageRequest pageRequest
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (sectionKey != null && !sectionKey.isBlank()) {
                predicates.add(cb.equal(root.get("sectionKey"), sectionKey.trim()));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("defaultSeverity"), severity));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)
                ));
            }
            if (pageRequest.startingAfter() != null) {
                predicates.add(cb.lessThan(root.get("id"), pageRequest.startingAfter()));
            }
            if (pageRequest.endingBefore() != null) {
                predicates.add(cb.greaterThan(root.get("id"), pageRequest.endingBefore()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}