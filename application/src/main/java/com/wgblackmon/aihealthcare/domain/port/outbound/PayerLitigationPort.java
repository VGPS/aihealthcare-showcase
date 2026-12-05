package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;

import java.util.List;

/**
 * Outbound port for persisting and querying {@link PayerLitigationEvent} records.
 *
 * <p>All methods use domain types only — no Spring, JPA, or infrastructure
 * types appear on this interface, mirroring {@link LiabilityIncidentPort}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
public interface PayerLitigationPort {

    /** Persist a new or updated case record. */
    void save(PayerLitigationEvent event);

    /** Return all cases ordered by filing date descending, nulls last. */
    List<PayerLitigationEvent> findAll();

    /** Return the case with the given id, or {@code null} if not found. */
    PayerLitigationEvent findById(String caseId);

    /** Delete the case with the given id. No-op if not found. */
    void deleteById(String caseId);

    /** Return all cases with the given status, newest first. */
    List<PayerLitigationEvent> findByStatus(PayerCaseStatus status);

    /** True if any case record already has the given sourceUrl. Used by the classifier to skip already-processed articles. */
    boolean existsBySourceUrl(String sourceUrl);

    /**
     * Return up to {@code limit} harvested articles whose title contains the
     * given keyword (case-insensitive). Used to surface related coverage per
     * case without any LLM call.
     */
    List<NewsArticle> findRelatedArticles(String keyword, int limit);
}
