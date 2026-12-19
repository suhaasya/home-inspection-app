package com.homeinspection.common.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKeyEntity, String> {

    Optional<IdempotencyKeyEntity> findByActorKeyAndIdempotencyKey(String actorKey, String idempotencyKey);

    long deleteByExpiresAtBefore(Instant cutoff);
}
