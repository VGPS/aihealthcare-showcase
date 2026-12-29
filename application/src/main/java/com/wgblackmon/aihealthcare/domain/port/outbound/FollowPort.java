package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Outbound port for persisting email follows of companies (FOLLOW-1).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public interface FollowPort {

    /** Inserts or updates a follow, keyed by {@code followId}. */
    void save(FollowSubscription follow);

    Optional<FollowSubscription> findByConfirmToken(String token);

    Optional<FollowSubscription> findByUnsubscribeToken(String token);

    Optional<FollowSubscription> findByEmailAndCompanySlug(String email, String companySlug);

    /** All follows with status ACTIVE. */
    List<FollowSubscription> findAllActive();

    /**
     * Number of follows whose latest confirmation request was at or after {@code since}. The service
     * allows at most one confirmation email per follow per 24 hours, so this equals emails sent.
     */
    long countRequestedSince(Instant since);

    /** Same count as {@link #countRequestedSince} but for one address across all companies. */
    long countRequestedSinceForEmail(String email, Instant since);

    /**
     * Atomically claims the right to send one alert: sets {@code lastAlertAt} to {@code claimedAt}
     * only if the follow is still ACTIVE and its {@code lastAlertAt} still equals
     * {@code expectedLastAlertAt} (null meaning never alerted). Returns false when another run
     * got there first or the follower unsubscribed, so no email may be sent.
     */
    boolean claimAlert(String followId, Instant expectedLastAlertAt, Instant claimedAt);

    /**
     * Undoes a claim after a failed send, only if {@code lastAlertAt} still equals
     * {@code claimedAt}. Never touches the follow's status, so it cannot undo an unsubscribe.
     */
    void releaseAlert(String followId, Instant claimedAt, Instant previousLastAlertAt);

    /** Deletes PENDING follows requested before {@code before} (never confirmed); returns the count. */
    int deleteStalePending(Instant before);
}
