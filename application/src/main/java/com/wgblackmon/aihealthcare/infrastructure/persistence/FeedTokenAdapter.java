package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.port.outbound.FeedTokenPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * JPA-backed implementation of {@link FeedTokenPort} (RSS-1). One row per user; replacing a
 * token overwrites the hash so the old token stops working immediately. The hash is never logged.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class FeedTokenAdapter implements FeedTokenPort {

    private final FeedTokenRepository repository;

    public FeedTokenAdapter(FeedTokenRepository repository) {
        log.debug("FeedTokenAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    @Transactional
    public void replace(String email, String tokenHash) {
        log.debug("replace() | email={}, tokenHash=[REDACTED]", email);
        FeedTokenEntity e = repository.findById(email).orElseGet(FeedTokenEntity::new);
        e.setEmail(email);
        e.setTokenHash(tokenHash);
        e.setCreatedAt(Instant.now());
        repository.save(e);
        log.debug("replace() | return=void");
    }

    @Override
    @Transactional
    public void revoke(String email) {
        log.debug("revoke() | email={}", email);
        repository.findById(email).ifPresent(repository::delete);
        log.debug("revoke() | return=void");
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> findEmailByTokenHash(String tokenHash) {
        log.debug("findEmailByTokenHash() | tokenHash=[REDACTED]");
        Optional<String> result = repository.findByTokenHash(tokenHash).map(FeedTokenEntity::getEmail);
        log.debug("findEmailByTokenHash() | return present={}", result.isPresent());
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(String email) {
        log.debug("exists() | email={}", email);
        boolean result = repository.existsById(email);
        log.debug("exists() | return={}", result);
        return result;
    }
}
