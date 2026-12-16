package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;

import java.util.Optional;

/**
 * Outbound port for LLM-based classification of news articles into
 * {@link WorkforceDisplacementEvent} proposals.
 *
 * <p>The implementing adapter calls an LLM to decide whether the article describes
 * a qualifying workforce displacement event (layoff, offshoring move, or AI
 * automation job cut) in the healthcare/health-insurance sector. If it does, an
 * event with {@code status = PENDING_REVIEW} is returned for admin approval. If
 * not, or if confidence is too low, {@code Optional.empty()} is returned.
 * Mirrors {@code LiabilityClassificationPort}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
public interface WorkforceClassificationPort {

    /**
     * Classify the given article. Returns an event proposal with
     * {@code status = PENDING_REVIEW} if the article describes a qualifying
     * event with HIGH or MEDIUM confidence, otherwise empty.
     */
    Optional<WorkforceDisplacementEvent> classify(NewsArticle article);
}
