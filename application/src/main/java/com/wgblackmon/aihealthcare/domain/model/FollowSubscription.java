package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record for one visitor's email follow of one company (FOLLOW-1).
 *
 * <p>Deliberately separate from {@link WatchlistItem}: a follower has no login and no paid tier,
 * so these rows never touch the Watchlist page or its tier rules. The pair
 * {@code (email, companySlug)} is unique.
 *
 * <p>Both tokens are random single-purpose secrets. {@code confirmToken} is used once for the
 * double opt-in link; {@code unsubscribeToken} goes in every alert email.
 *
 * @param followId         unique identifier (UUID)
 * @param email            follower's address, stored lower-case
 * @param companySlug      directory slug of the followed company
 * @param companyName      display name of the followed company, used to match articles by title
 * @param status           current lifecycle state
 * @param confirmToken     token in the confirmation link
 * @param unsubscribeToken token in the unsubscribe link of every alert
 * @param createdAt        when the follow was last requested (reset on a re-request)
 * @param confirmedAt      when the address was confirmed; null until then
 * @param lastAlertAt      when the last alert was sent; null if none yet
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public record FollowSubscription(
        String followId,
        String email,
        String companySlug,
        String companyName,
        FollowStatus status,
        String confirmToken,
        String unsubscribeToken,
        Instant createdAt,
        Instant confirmedAt,
        Instant lastAlertAt
) {

    /** Compact constructor — validates required fields. */
    public FollowSubscription {
        if (followId == null || followId.isBlank()) {
            throw new IllegalArgumentException("followId must not be blank");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email must not be blank");
        }
        if (companySlug == null || companySlug.isBlank()) {
            throw new IllegalArgumentException("companySlug must not be blank");
        }
        if (companyName == null || companyName.isBlank()) {
            throw new IllegalArgumentException("companyName must not be blank");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (confirmToken == null || confirmToken.isBlank()) {
            throw new IllegalArgumentException("confirmToken must not be blank");
        }
        if (unsubscribeToken == null || unsubscribeToken.isBlank()) {
            throw new IllegalArgumentException("unsubscribeToken must not be blank");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
    }
}
