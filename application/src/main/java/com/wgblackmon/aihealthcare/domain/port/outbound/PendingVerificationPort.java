package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.PendingVerification;

import java.util.Optional;

/**
 * Outbound port for persisting and retrieving email-verification tokens.
 *
 * <p>A {@link PendingVerification} row exists only until the user clicks the
 * verification link. Implementations live in {@code infrastructure.persistence}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
public interface PendingVerificationPort {

    /** Persists a new verification request. Replaces any existing row for the same email. */
    void save(PendingVerification pv);

    /** Finds a pending verification by its token value. */
    Optional<PendingVerification> findByToken(String token);

    /** Removes all pending verifications for the given email (called after successful verify). */
    void deleteByEmail(String email);
}
