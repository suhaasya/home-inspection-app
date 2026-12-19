package com.homeinspection.common.idempotency;

import com.homeinspection.common.id.IdPrefix;
import com.homeinspection.common.id.PrefixedIdGenerator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class IdempotencyService {

    public sealed interface AcquireResult permits Acquired, Replay, Mismatch, InFlight {
    }

    public record Acquired(String recordId) implements AcquireResult {
    }

    public record Replay(int statusCode, String responseBody, String contentType) implements AcquireResult {
    }

    public record Mismatch() implements AcquireResult {
    }

    public record InFlight() implements AcquireResult {
    }

    private final IdempotencyKeyRepository repository;
    private final PrefixedIdGenerator idGenerator;
    private final IdempotencyProperties properties;

    public IdempotencyService(
            IdempotencyKeyRepository repository,
            PrefixedIdGenerator idGenerator,
            IdempotencyProperties properties
    ) {
        this.repository = repository;
        this.idGenerator = idGenerator;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AcquireResult acquire(
            String actorKey,
            String idempotencyKey,
            String httpMethod,
            String requestPath,
            String requestHash
    ) {
        Instant now = Instant.now();
        var existingOpt = repository.findByActorKeyAndIdempotencyKey(actorKey, idempotencyKey);
        if (existingOpt.isPresent()) {
            IdempotencyKeyEntity existing = existingOpt.get();
            if (existing.getExpiresAt().isAfter(now)) {
                if (existing.getStatusCode() == null) {
                    return new InFlight();
                }
                if (!existing.getRequestHash().equals(requestHash) || !existing.getRequestPath().equals(requestPath)) {
                    return new Mismatch();
                }
                return new Replay(existing.getStatusCode(), existing.getResponseBody(), existing.getResponseContentType());
            }
            repository.delete(existing);
            repository.flush();
        }

        try {
            Instant expiresAt = now.plus(properties.ttlHours(), ChronoUnit.HOURS);
            IdempotencyKeyEntity entity = new IdempotencyKeyEntity(
                    idGenerator.generate(IdPrefix.IDK),
                    actorKey,
                    idempotencyKey,
                    httpMethod,
                    requestPath,
                    requestHash,
                    now,
                    expiresAt
            );
            repository.saveAndFlush(entity);
            return new Acquired(entity.getId());
        } catch (DataIntegrityViolationException ex) {
            return new InFlight();
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(String recordId, int statusCode, String responseBody, String contentType) {
        repository.findById(recordId).ifPresent(entity -> {
            entity.complete(statusCode, responseBody, contentType);
            repository.save(entity);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String recordId) {
        repository.deleteById(recordId);
    }
}
