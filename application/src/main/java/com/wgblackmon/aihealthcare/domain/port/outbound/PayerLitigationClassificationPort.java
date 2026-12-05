package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;

import java.util.Optional;

/**
 * Outbound port for LLM-based classification of news articles into
 * {@link PayerLitigationEvent} proposals.
 *
 * <p>The implementing adapter calls an LLM to decide whether the article describes
 * a qualifying payer/prior-authorization AI litigation case. If it does, a case with
 * {@code caseStatus = PENDING_REVIEW} is returned for admin approval. If not, or if
 * confidence is too low, {@code Optional.empty()} is returned.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
public interface PayerLitigationClassificationPort {

    /**
     * Classify the given article. Returns a case proposal with
     * {@code caseStatus = PENDING_REVIEW} if the article describes a qualifying
     * case with HIGH or MEDIUM confidence, otherwise empty.
     */
    Optional<PayerLitigationEvent> classify(NewsArticle article);
}
