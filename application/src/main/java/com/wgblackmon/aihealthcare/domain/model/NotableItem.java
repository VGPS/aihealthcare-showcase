package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;

/**
 * Immutable domain record for a single entry on the "Notable Today" admin panel.
 *
 * <p>Wraps an existing tracker record (a {@link FrontierClaim}, {@link LiabilityIncident},
 * {@code PayerLitigationEvent}, or {@code WorkforceDisplacementEvent}) that tripped one of
 * the {@link NotableReason} trigger conditions, carrying just enough to render a review link
 * — it does not duplicate the source record's full data.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public record NotableItem(
        String sourceId,
        NotableReason reason,
        String headline,
        String detailPath,
        boolean pendingReview,
        Instant occurredAt
) {
}
