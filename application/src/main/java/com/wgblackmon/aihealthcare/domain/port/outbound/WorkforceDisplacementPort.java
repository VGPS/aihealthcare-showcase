package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;

import java.util.List;

/**
 * Outbound port for persisting and querying {@link WorkforceDisplacementEvent} records.
 *
 * <p>All methods use domain types only — no Spring, JPA, or infrastructure
 * types appear on this interface. The {@link #findRelatedArticles} method
 * returns domain {@link NewsArticle} records matched by the event's
 * {@code company} name against existing harvested article titles, so
 * article linking requires no additional API calls. Mirrors
 * {@code LiabilityIncidentPort}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface WorkforceDisplacementPort {

    /** Persist a new or updated event record. */
    void save(WorkforceDisplacementEvent event);

    /** Return all events ordered by event date descending, nulls last. */
    List<WorkforceDisplacementEvent> findAll();

    /** Return the event with the given id, or {@code null} if not found. */
    WorkforceDisplacementEvent findById(String eventId);

    /** Delete the event with the given id. No-op if not found. */
    void deleteById(String eventId);

    /**
     * Return up to {@code limit} harvested articles whose title contains the
     * given keyword (case-insensitive). Used to surface related coverage per
     * event without any LLM call.
     */
    List<NewsArticle> findRelatedArticles(String keyword, int limit);

    /** Return all events with the given status, newest first. */
    List<WorkforceDisplacementEvent> findByStatus(WorkforceEventStatus status);

    /** True if any event record already has the given sourceUrl. Used by the classifier to skip already-processed articles. */
    boolean existsBySourceUrl(String sourceUrl);
}
