package com.wgblackmon.aihealthcare.domain.port.outbound;

import java.util.Optional;

/**
 * Outbound port for per-user feed tokens (RSS-1): a revocable secret in the feed URL so that
 * feed readers, which cannot sign in, can fetch the Subscriber-level registry feeds.
 *
 * Only the SHA-256 hash of a token is stored. A user has at most one token; creating a new one
 * replaces the old one, which stops working at once.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface FeedTokenPort {

    /** Stores the hash as the user's only token, replacing any earlier one. */
    void replace(String email, String tokenHash);

    /** Removes the user's token. Does nothing when there is none. */
    void revoke(String email);

    /** Returns the email that owns the token with this hash. */
    Optional<String> findEmailByTokenHash(String tokenHash);

    /** True when the user currently has a token. */
    boolean exists(String email);
}
