package com.homeinspection.snippets;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CommentSnippetRepository extends JpaRepository<CommentSnippetEntity, String>, JpaSpecificationExecutor<CommentSnippetEntity> {
}