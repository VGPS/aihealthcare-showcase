package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.NewsletterSection;
import com.wgblackmon.aihealthcare.domain.model.SectionType;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link WorkforceDisplacementSectionBuilder}.
 *
 * <p>Verifies that the builder includes only non-{@code PENDING_REVIEW} events
 * within the lookback window, and returns null when no qualifying events exist.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@ExtendWith(MockitoExtension.class)
class WorkforceDisplacementSectionBuilderTest {

    @Mock
    private WorkforceDisplacementPort workforceDisplacementPort;

    private WorkforceDisplacementSectionBuilder builder;

    private static final WorkforceDisplacementEvent RECENT_EVENT = new WorkforceDisplacementEvent(
            "event-001", WorkforceEventType.AI_AUTOMATION, WorkforceEventStatus.ALLEGED,
            "Bronx hospital nurses report job displacement due to AI replacement",
            "Bronx Hospital", null, "Nursing", null, null,
            LocalDate.now().minusDays(2), "https://example.com/bronx-hospital",
            "Auto-proposed", Instant.now(), Instant.now()
    );

    private static final WorkforceDisplacementEvent OLD_EVENT = new WorkforceDisplacementEvent(
            "event-002", WorkforceEventType.OFFSHORE, WorkforceEventStatus.CONFIRMED,
            "Trinity Health offshores revenue-cycle operations",
            "Trinity Health", 200, "Revenue Cycle", "India", "Vendor X",
            LocalDate.now().minusDays(30), "https://example.com/trinity-health",
            null, Instant.now(), Instant.now()
    );

    private static final WorkforceDisplacementEvent PENDING_EVENT = new WorkforceDisplacementEvent(
            "event-003", WorkforceEventType.LAYOFF, WorkforceEventStatus.PENDING_REVIEW,
            "Unreviewed layoff claim", "Some Vendor", null, null, null, null,
            LocalDate.now(), "https://example.com/pending",
            null, Instant.now(), Instant.now()
    );

    @BeforeEach
    void setUp() {
        builder = new WorkforceDisplacementSectionBuilder(workforceDisplacementPort);
    }

    @Test
    @DisplayName("build() with recent published events returns WORKFORCE_DISPLACEMENT section")
    void build_withRecentEvents_returnsSection() {
        when(workforceDisplacementPort.findAll()).thenReturn(List.of(RECENT_EVENT));

        NewsletterSection result = builder.build("section-010", 7);

        assertThat(result).isNotNull();
        assertThat(result.sectionType()).isEqualTo(SectionType.WORKFORCE_DISPLACEMENT);
        assertThat(result.topic()).isEqualTo("Workforce Displacement Watch");
        assertThat(result.summary()).contains("AI Automation");
        assertThat(result.summary()).contains("Bronx Hospital");
        assertThat(result.summary()).contains("https://example.com/bronx-hospital");
    }

    @Test
    @DisplayName("build() excludes PENDING_REVIEW events")
    void build_excludesPendingReview() {
        when(workforceDisplacementPort.findAll()).thenReturn(List.of(PENDING_EVENT));

        NewsletterSection result = builder.build("section-010", 7);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("build() excludes events outside the lookback window")
    void build_excludesOldEvents() {
        when(workforceDisplacementPort.findAll()).thenReturn(List.of(OLD_EVENT));

        NewsletterSection result = builder.build("section-010", 7);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("build() with no events returns null")
    void build_withNoEvents_returnsNull() {
        when(workforceDisplacementPort.findAll()).thenReturn(Collections.emptyList());

        NewsletterSection result = builder.build("section-010", 7);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("build() mixes recent, old, and pending events — only recent published included")
    void build_mixedEvents_includesOnlyRecentPublished() {
        when(workforceDisplacementPort.findAll())
                .thenReturn(List.of(RECENT_EVENT, OLD_EVENT, PENDING_EVENT));

        NewsletterSection result = builder.build("section-010", 7);

        assertThat(result).isNotNull();
        assertThat(result.articleIds()).containsExactly("event-001");
    }

    @Test
    @DisplayName("build() uses provided section ID")
    void build_usesProvidedSectionId() {
        when(workforceDisplacementPort.findAll()).thenReturn(List.of(RECENT_EVENT));

        NewsletterSection result = builder.build("section-042", 7);

        assertThat(result).isNotNull();
        assertThat(result.sectionId()).isEqualTo("section-042");
    }

    @Test
    @DisplayName("build() headline reflects event count")
    void build_headlineReflectsEventCount() {
        when(workforceDisplacementPort.findAll()).thenReturn(List.of(RECENT_EVENT));

        NewsletterSection result = builder.build("section-010", 7);

        assertThat(result).isNotNull();
        assertThat(result.headline()).contains("1 AI-Driven Job Event");
    }
}
