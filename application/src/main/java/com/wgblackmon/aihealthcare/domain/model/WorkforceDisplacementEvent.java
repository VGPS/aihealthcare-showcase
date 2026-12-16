package com.wgblackmon.aihealthcare.domain.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Immutable domain record representing a single reported workforce
 * displacement event — a layoff, offshoring move, or AI-automation job cut
 * in the healthcare/health-insurance sector.
 *
 * <p>An event is manually seeded by an admin or auto-proposed by an LLM
 * classifier from harvested articles. The {@code company} field is the
 * primary key for article linking — the article-link query uses it as a
 * keyword against harvested article titles, same pattern as
 * {@link LiabilityIncident#defendant()}.
 *
 * @param eventId              unique identifier (UUID, caller-assigned)
 * @param eventType            mechanism of displacement
 * @param status               current confirmation/lifecycle status
 * @param title                short display label (≤500 chars)
 * @param company              employer named; used for article keyword linking
 * @param headcountAffected    number of roles affected; nullable — not every source gives a number
 * @param functionAffected     department/function affected (e.g. "Revenue Cycle", "IT"); nullable
 * @param destinationCountry   destination country for OFFSHORE events; nullable, meaningless otherwise
 * @param vendorInvolved       AI/BPO vendor named, if any; nullable
 * @param eventDate            date of the event; nullable — many sources only give a report date
 * @param sourceUrl            primary source URL; nullable
 * @param notes                free-text context for archival purposes; nullable
 * @param createdAt            record creation timestamp
 * @param updatedAt            record last-modified timestamp
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public record WorkforceDisplacementEvent(
        String eventId,
        WorkforceEventType eventType,
        WorkforceEventStatus status,
        String title,
        String company,
        Integer headcountAffected,
        String functionAffected,
        String destinationCountry,
        String vendorInvolved,
        LocalDate eventDate,
        String sourceUrl,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {

    public WorkforceDisplacementEvent {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId must not be blank");
        }
        if (eventType == null) {
            throw new IllegalArgumentException("eventType must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        if (company == null || company.isBlank()) {
            throw new IllegalArgumentException("company must not be blank");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt must not be null");
        }
    }
}
