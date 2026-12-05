package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JPA-backed implementation of {@link PayerLitigationPort}.
 *
 * <p>Enum fields are stored as VARCHAR strings using {@code name()} on save and
 * {@code valueOf()} on load — no {@code @Enumerated} annotation, per project
 * convention. {@link #findRelatedArticles} delegates to {@link NewsArticleRepository}
 * to surface existing harvested articles by defendant keyword — zero LLM cost.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Slf4j
@Component
public class PayerLitigationEventAdapter implements PayerLitigationPort {

    private static final int CAPTION_MAX     = 500;
    private static final int COURT_MAX       = 200;
    private static final int CASE_NUM_MAX    = 100;
    private static final int PLAINTIFF_MAX   = 500;
    private static final int DEFENDANT_MAX   = 500;
    private static final int AI_SYSTEM_MAX   = 200;
    private static final int CLAIMS_MAX      = 1000;
    private static final int SOURCE_URL_MAX  = 2000;
    private static final int SOURCE_TITLE_MAX = 500;

    private final PayerLitigationEventRepository repository;
    private final NewsArticleRepository           articleRepository;

    public PayerLitigationEventAdapter(PayerLitigationEventRepository repository,
                                        NewsArticleRepository articleRepository) {
        log.debug("PayerLitigationEventAdapter() | repository={}, articleRepository={}",
                  repository.getClass().getSimpleName(),
                  articleRepository.getClass().getSimpleName());
        this.repository        = repository;
        this.articleRepository = articleRepository;
    }

    @Override
    public void save(PayerLitigationEvent event) {
        log.debug("save() | caseId={}", event.caseId());
        repository.save(toEntity(event));
        log.debug("save() | return=void");
    }

    @Override
    public List<PayerLitigationEvent> findAll() {
        log.debug("findAll()");
        List<PayerLitigationEvent> result = repository
                .findAllByOrderByFilingDateDescCreatedAtDesc()
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        log.debug("findAll() | return={}", result.size());
        return result;
    }

    @Override
    public PayerLitigationEvent findById(String caseId) {
        log.debug("findById() | caseId={}", caseId);
        PayerLitigationEvent result = repository.findById(caseId)
                .map(this::toDomain)
                .orElse(null);
        log.debug("findById() | return={}", result);
        return result;
    }

    @Override
    public void deleteById(String caseId) {
        log.debug("deleteById() | caseId={}", caseId);
        repository.deleteById(caseId);
        log.debug("deleteById() | return=void");
    }

    @Override
    public List<PayerLitigationEvent> findByStatus(PayerCaseStatus status) {
        log.debug("findByStatus() | status={}", status);
        List<PayerLitigationEvent> result = repository
                .findAllByCaseStatusOrderByCreatedAtDesc(status.name())
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        log.debug("findByStatus() | return={}", result.size());
        return result;
    }

    @Override
    public boolean existsBySourceUrl(String sourceUrl) {
        log.debug("existsBySourceUrl() | sourceUrl={}", sourceUrl);
        boolean result = repository.existsBySourceUrl(sourceUrl);
        log.debug("existsBySourceUrl() | return={}", result);
        return result;
    }

    @Override
    public List<NewsArticle> findRelatedArticles(String keyword, int limit) {
        log.debug("findRelatedArticles() | keyword={}, limit={}", keyword, limit);
        List<NewsArticle> result = articleRepository
                .findByTitleContainingIgnoreCase(keyword)
                .stream()
                .limit(limit)
                .map(this::toNewsArticleDomain)
                .collect(Collectors.toList());
        log.debug("findRelatedArticles() | return={}", result.size());
        return result;
    }

    // -------------------------------------------------------------------------
    // Mapping helpers
    // -------------------------------------------------------------------------

    private PayerLitigationEventEntity toEntity(PayerLitigationEvent p) {
        PayerLitigationEventEntity e = new PayerLitigationEventEntity();
        e.setCaseId(p.caseId());
        e.setCaseCaption(truncate(p.caseCaption(), CAPTION_MAX));
        e.setCourt(truncate(p.court(), COURT_MAX));
        e.setFilingDate(p.filingDate());
        e.setCaseNumber(truncate(p.caseNumber(), CASE_NUM_MAX));
        e.setPlaintiff(truncate(p.plaintiff(), PLAINTIFF_MAX));
        e.setDefendant(truncate(p.defendant(), DEFENDANT_MAX));
        e.setDefendantType(p.defendantType() != null ? p.defendantType().name() : null);
        e.setAiSystemName(truncate(p.aiSystemName(), AI_SYSTEM_MAX));
        e.setAllegedErrorRate(p.allegedErrorRate());
        e.setClaimsAtIssue(truncate(p.claimsAtIssue(), CLAIMS_MAX));
        e.setCaseStatus(p.caseStatus().name());
        e.setSourceUrl(truncate(p.sourceUrl(), SOURCE_URL_MAX));
        e.setSourceTitle(truncate(p.sourceTitle(), SOURCE_TITLE_MAX));
        e.setNotes(p.notes());
        e.setArticleId(p.articleId());
        e.setCreatedAt(p.createdAt());
        e.setUpdatedAt(p.updatedAt());
        return e;
    }

    private PayerLitigationEvent toDomain(PayerLitigationEventEntity e) {
        return new PayerLitigationEvent(
                e.getCaseId(),
                e.getCaseCaption(),
                e.getCourt(),
                e.getFilingDate(),
                e.getCaseNumber(),
                e.getPlaintiff(),
                e.getDefendant(),
                e.getDefendantType() != null ? DefendantType.valueOf(e.getDefendantType()) : null,
                e.getAiSystemName(),
                e.getAllegedErrorRate(),
                e.getClaimsAtIssue(),
                PayerCaseStatus.valueOf(e.getCaseStatus()),
                e.getSourceUrl(),
                e.getSourceTitle(),
                e.getNotes(),
                e.getArticleId(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private NewsArticle toNewsArticleDomain(NewsArticleEntity e) {
        URI url = null;
        try {
            if (e.getUrl() != null) {
                url = URI.create(e.getUrl());
            }
        } catch (IllegalArgumentException ex) {
            log.warn("toNewsArticleDomain() | invalid URI skipped for article={}", e.getArticleId());
        }
        return new NewsArticle(
                e.getArticleId(),
                e.getTitle(),
                url,
                e.getBodyText(),
                e.getTopic(),
                e.getAuthor(),
                e.getTopicId(),
                e.getSourceName(),
                e.getSourceTier(),
                e.getSourceWeight(),
                e.getPublishedAt()
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        if (value.length() > maxLength) {
            log.warn("truncate() | value truncated to {} chars", maxLength);
            return value.substring(0, maxLength);
        }
        return value;
    }
}
