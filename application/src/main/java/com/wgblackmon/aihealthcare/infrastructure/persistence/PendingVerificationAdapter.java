package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.PendingVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.PendingVerificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * JPA-backed adapter implementing {@link PendingVerificationPort}.
 *
 * <p>Translates between the immutable {@link PendingVerification} domain record
 * and the mutable {@link PendingVerificationEntity}. All business logic lives
 * in the domain service; this class is pure mapping and delegation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@Slf4j
@Component
public class PendingVerificationAdapter implements PendingVerificationPort {

    private final PendingVerificationRepository repository;

    public PendingVerificationAdapter(PendingVerificationRepository repository) {
        log.debug("PendingVerificationAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(PendingVerification pv) {
        log.debug("save() | email={}", pv.email());
        repository.deleteByEmail(pv.email());
        PendingVerificationEntity entity = new PendingVerificationEntity();
        entity.setToken(pv.token());
        entity.setEmail(pv.email());
        entity.setCreatedAt(pv.createdAt());
        repository.save(entity);
        log.debug("save() | return=void");
    }

    @Override
    public Optional<PendingVerification> findByToken(String token) {
        log.debug("findByToken() | token=[REDACTED]");
        Optional<PendingVerification> result = repository.findByToken(token)
                .map(e -> new PendingVerification(e.getEmail(), e.getToken(), e.getCreatedAt()));
        log.debug("findByToken() | return={}", result.isPresent() ? "found" : "empty");
        return result;
    }

    @Override
    @Transactional
    public void deleteByEmail(String email) {
        log.debug("deleteByEmail() | email={}", email);
        repository.deleteByEmail(email);
        log.debug("deleteByEmail() | return=void");
    }
}
