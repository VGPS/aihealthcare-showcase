package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ArticleSearchCriteria;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.inbound.SearchArticlesUseCase;
import com.wgblackmon.aihealthcare.domain.service.TierGatingService;
import com.wgblackmon.aihealthcare.web.dto.ArticleResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * REST controller exposing the multi-field article search endpoint.
 *
 * <p>Provides {@code GET /api/v1/articles/search} with optional query parameters
 * for each searchable field. All parameters are optional — only non-null values
 * become AND-combined predicates. Text fields use case-insensitive substring
 * matching; {@code sourceTier} uses exact match; date parameters define inclusive
 * range bounds.
 *
 * <p>This controller depends only on the {@link SearchArticlesUseCase} inbound
 * port — it never references infrastructure or persistence classes directly.
 *
 * @author  Bill Blackmon
 * @version 1.2
 * @since   2026-06-01
 * @updated 2026-12-21 — clamp publishedFrom to the caller's tier-based archive
 *          depth; this endpoint previously applied no tier filtering at all
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
public class ArticleSearchController {

    private final SearchArticlesUseCase searchUseCase;
    private final TierResolver tierResolver;
    private final TierGatingService tierGatingService;

    public ArticleSearchController(SearchArticlesUseCase searchUseCase,
                                   TierResolver tierResolver,
                                   TierGatingService tierGatingService) {
        log.debug("ArticleSearchController() | searchUseCase={}", searchUseCase.getClass().getSimpleName());
        this.searchUseCase      = searchUseCase;
        this.tierResolver        = tierResolver;
        this.tierGatingService   = tierGatingService;
    }

    /**
     * Searches persisted articles using optional filter criteria.
     *
     * <p>{@code publishedFrom} is clamped server-side to the caller's tier-based
     * archive depth (see {@link TierGatingService#archiveDaysFor(SubscriptionTier)})
     * — a FREE-tier caller cannot widen or omit this parameter to reach beyond
     * their allowed archive window (fixed 2026-12-21: this endpoint previously
     * applied no tier filtering at all, unlike its sibling {@code /api/v1/articles}).
     *
     * @param title         substring match against title (case-insensitive)
     * @param topic         substring match against topic (case-insensitive)
     * @param author        substring match against author (case-insensitive)
     * @param sourceName    substring match against source name (case-insensitive)
     * @param bodyText      substring match against body text (case-insensitive)
     * @param publishedFrom inclusive lower bound on publishedAt (ISO-8601); clamped to tier archive depth
     * @param publishedTo   inclusive upper bound on publishedAt (ISO-8601)
     * @param principal     the authenticated caller, used to resolve archive-depth tier
     * @return 200 OK with a list of matching {@link ArticleResponse} DTOs
     */
    @GetMapping("/articles/search")
    public ResponseEntity<List<ArticleResponse>> searchArticles(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String author,
            @RequestParam(required = false) String sourceName,
            @RequestParam(required = false) String bodyText,
            @RequestParam(required = false) Instant publishedFrom,
            @RequestParam(required = false) Instant publishedTo,
            Principal principal) {
        log.debug("searchArticles() | title={}, topic={}, author={}, sourceName={}, "
                + "bodyText={}, publishedFrom={}, publishedTo={}, principal={}",
                title, topic, author, sourceName, bodyText,
                publishedFrom, publishedTo, principal != null ? principal.getName() : "null");

        SubscriptionTier tier = tierResolver.resolveTier(principal);
        int archiveDays = tierGatingService.archiveDaysFor(tier);
        if (archiveDays > 0) {
            Instant earliestAllowed = Instant.now().minus(java.time.Duration.ofDays(archiveDays));
            if (publishedFrom == null || publishedFrom.isBefore(earliestAllowed)) {
                log.debug("searchArticles() | clamping publishedFrom to tier archive window: tier={}, archiveDays={}, earliestAllowed={}",
                          tier, archiveDays, earliestAllowed);
                publishedFrom = earliestAllowed;
            }
        }

        ArticleSearchCriteria criteria = new ArticleSearchCriteria(
                title, topic, author, sourceName, bodyText,
                publishedFrom, publishedTo);

        List<NewsArticle> articles = searchUseCase.search(criteria);

        List<ArticleResponse> responses = new ArrayList<>();
        for (NewsArticle article : articles) {
            responses.add(new ArticleResponse(
                    article.articleId(),
                    article.title(),
                    article.url() != null ? article.url().toString() : "",
                    article.topic(),
                    article.author(),
                    article.sourceName(),
                    article.sourceTier(),
                    article.sourceWeight(),
                    article.publishedAt()
            ));
        }

        log.debug("searchArticles() | return={} articles", responses.size());
        return ResponseEntity.ok(responses);
    }
}
