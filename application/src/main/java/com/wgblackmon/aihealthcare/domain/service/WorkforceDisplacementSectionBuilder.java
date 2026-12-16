package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.NewsletterSection;
import com.wgblackmon.aihealthcare.domain.model.SectionType;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure domain service that builds a "Workforce Displacement Watch" newsletter
 * section from recently published {@link WorkforceDisplacementEvent} records.
 *
 * <p>Like {@link LegalBriefSectionBuilder}, this is template-based (no LLM call)
 * for deterministic, zero-cost output. Only non-{@code PENDING_REVIEW} events
 * within the lookback window are included, matching the public registry's
 * review gate at {@code /workforce-displacement}.
 *
 * <p>Returns {@code null} when no qualifying events exist in the lookback
 * window, signaling the caller to omit the section entirely.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public class WorkforceDisplacementSectionBuilder {

    private static final DomainLogger log = new DomainLogger(WorkforceDisplacementSectionBuilder.class);

    private static final int MAX_EVENTS = 8;

    private final WorkforceDisplacementPort workforceDisplacementPort;

    public WorkforceDisplacementSectionBuilder(WorkforceDisplacementPort workforceDisplacementPort) {
        log.debug("WorkforceDisplacementSectionBuilder() | workforceDisplacementPort={}", workforceDisplacementPort);
        this.workforceDisplacementPort = workforceDisplacementPort;
    }

    /**
     * Builds a WORKFORCE_DISPLACEMENT newsletter section from recent published
     * events.
     *
     * @param sectionId    unique section identifier (e.g. "section-007")
     * @param lookbackDays number of days to look back for events
     * @return a {@link NewsletterSection} summarizing the events,
     *         or {@code null} if no qualifying events exist in the window
     */
    public NewsletterSection build(String sectionId, int lookbackDays) {
        log.debug("build() | sectionId={}, lookbackDays={}", sectionId, lookbackDays);

        LocalDate cutoffDate = LocalDate.now().minusDays(lookbackDays);
        List<WorkforceDisplacementEvent> all = workforceDisplacementPort.findAll();

        List<WorkforceDisplacementEvent> recent = new ArrayList<>();
        for (WorkforceDisplacementEvent event : all) {
            if (event.status() == WorkforceEventStatus.PENDING_REVIEW) {
                continue;
            }
            LocalDate referenceDate = event.eventDate() != null
                    ? event.eventDate()
                    : event.createdAt().atZone(ZoneOffset.UTC).toLocalDate();
            if (referenceDate.isBefore(cutoffDate)) {
                continue;
            }
            recent.add(event);
            if (recent.size() >= MAX_EVENTS) {
                break;
            }
        }

        if (recent.isEmpty()) {
            log.debug("build() | return=null (no workforce displacement events in window)");
            return null;
        }

        String headline = "Workforce Watch: %d AI-Driven Job Event%s".formatted(
                recent.size(), recent.size() == 1 ? "" : "s");

        // Format: ##<category header> then newline-separated "label: text (company)||url" items.
        // NewsletterRenderer detects ## markers to render bold headings + bullet lists.
        StringBuilder summary = new StringBuilder();
        summary.append("##Layoffs, Offshoring & AI Automation (").append(recent.size()).append(")");
        for (WorkforceDisplacementEvent event : recent) {
            summary.append("\n").append(buildEventItem(event));
        }

        List<String> eventIds = new ArrayList<>();
        for (WorkforceDisplacementEvent event : recent) {
            eventIds.add(event.eventId());
        }

        NewsletterSection result = new NewsletterSection(
                sectionId,
                SectionType.WORKFORCE_DISPLACEMENT,
                "Workforce Displacement Watch",
                headline,
                summary.toString(),
                eventIds
        );

        log.debug("build() | return={}", result);
        return result;
    }

    /**
     * Formats an event as "TypeLabel: Title (Company)||sourceUrl".
     */
    private String buildEventItem(WorkforceDisplacementEvent event) {
        StringBuilder label = new StringBuilder(formatEventType(event.eventType()));
        label.append(": ").append(event.title());
        if (event.company() != null && !event.company().isBlank()) {
            label.append(" (").append(event.company()).append(")");
        }
        String url = event.sourceUrl() != null ? event.sourceUrl() : "";
        return url.isBlank() ? label.toString() : label + "||" + url;
    }

    private String formatEventType(WorkforceEventType type) {
        return type == null ? "Workforce" : type.displayName();
    }
}
