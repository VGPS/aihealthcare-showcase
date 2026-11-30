package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record representing a pending email-verification request.
 *
 * <p>Created when a new user registers. The token is a UUID that is emailed to
 * the user; clicking the link in that email calls {@code GET /verify?token=...}
 * which enables the account and deletes this record. If the token is never
 * clicked the account stays disabled; a future admin sweep can clean orphaned
 * rows after a configurable TTL.
 *
 * <p>Accounts provisioned via SSO or seeded in {@code data.sql} bypass this
 * flow and have no corresponding {@code PendingVerification} row.
 *
 * @param email     The registrant's email address; foreign key to {@code app_users}.
 * @param token     UUID verification token embedded in the email link. Must not be blank.
 * @param createdAt The instant this verification request was created.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
public record PendingVerification(
        String  email,
        String  token,
        Instant createdAt
) {
    public PendingVerification {
        if (email == null || email.isBlank()) throw new IllegalArgumentException("email must not be blank");
        if (token == null || token.isBlank()) throw new IllegalArgumentException("token must not be blank");
        if (createdAt == null) throw new IllegalArgumentException("createdAt must not be null");
    }
}
