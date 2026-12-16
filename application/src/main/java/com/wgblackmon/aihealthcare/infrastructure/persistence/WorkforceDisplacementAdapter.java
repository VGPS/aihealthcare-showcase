package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JPA-backed implementation of {@link WorkforceDisplacementPort}.
 *
 * <p>Enum fields are stored as VARCHAR strings using {@code name()} on save and
 * {@code valueOf()} on load — no {@code @Enumerated} annotation, per project convention.
 * {@link #findRelatedArticles} delegates to {@link NewsArticleRepository} to surface
 * existing harvested articles by company keyword — zero LLM cost. Mirrors
 * {@code LiabilityIncidentAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class WorkforceDisplacementAdapter implements WorkforceDisplacementPort {

    private static final int TITLE_MAX              = 500;
    private static final int COMPANY_MAX             = 500;
    private static final int FUNCTION_AFFECTED_MAX   = 200;
    private static final int DESTINATION_MAX         = 100;
    private static final int VENDOR_MAX              = 500;
    private static final int SOURCE_URL_MAX          = 2000;

    private final WorkforceDisplacementRepository repository;
    private final NewsArticleRepository           articleRepository;

    public WorkforceDisplacementAdapter(WorkforceDisplacementRepository repository,
                                         NewsArticleRepository articleRepository) {
        log.debug("WorkforceDisplacementAdapter() | repository={}, articleRepository={}",
                  repository.getClass().getSimpleName(),
                  articleRepository.getClass().getSimpleName());
        this.repository        = repository;
        this.articleRepository = articleRepository;
    }

    @Override
    public void save(WorkforceDisplacementEvent event) {
        log.debug("save() | eventId={}", event.eventId());
        repository.save(toEntity(event));
        log.debug("save() | return=void");
    }

    @Override
    public List<WorkforceDisplacementEvent> findAll() {
        log.debug("findAll()");
        List<WorkforceDisplacementEvent> result = repository
                .findAllByOrderByEventDateDescCreatedAtDesc()
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        log.debug("findAll() | return={}", result.size());
        return result;
    }

    @Override
    public WorkforceDisplacementEvent findById(String eventId) {
        log.debug("findById() | eventId={}", eventId);
        WorkforceDisplacementEvent result = repository.findById(eventId)
                .map(this::toDomain)
                .orElse(null);
        log.debug("findById() | return={}", result);
        return result;
    }

    @Override
    public void deleteById(String eventId) {
        log.debug("deleteById() | eventId={}", eventId);
        repository.deleteById(eventId);
        log.debug("deleteById() | return=void");
    }

    @Override
    public List<WorkforceDisplacementEvent> findByStatus(WorkforceEventStatus status) {
        log.debug("findByStatus() | status={}", status);
        List<WorkforceDisplacementEvent> result = repository
                .findAllByStatusOrderByCreatedAtDesc(status.name())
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

    private WorkforceDisplacementEntity toEntity(WorkforceDisplacementEvent e) {
        WorkforceDisplacementEntity entity = new WorkforceDisplacementEntity();
        entity.setEventId(e.eventId());
        entity.setEventType(e.eventType().name());
        entity.setStatus(e.status().name());
        entity.setTitle(truncate(e.title(), TITLE_MAX));
        entity.setCompany(truncate(e.company(), COMPANY_MAX));
        entity.setHeadcountAffected(e.headcountAffected());
        entity.setFunctionAffected(truncate(e.functionAffected(), FUNCTION_AFFECTED_MAX));
        entity.setDestinationCountry(truncate(e.destinationCountry(), DESTINATION_MAX));
        entity.setVendorInvolved(truncate(e.vendorInvolved(), VENDOR_MAX));
        entity.setEventDate(e.eventDate());
        entity.setSourceUrl(truncate(e.sourceUrl(), SOURCE_URL_MAX));
        entity.setNotes(e.notes());
        entity.setCreatedAt(e.createdAt());
        entity.setUpdatedAt(e.updatedAt());
        return entity;
    }

    private WorkforceDisplacementEvent toDomain(WorkforceDisplacementEntity e) {
        return new WorkforceDisplacementEvent(
                e.getEventId(),
                WorkforceEventType.valueOf(e.getEventType()),
                WorkforceEventStatus.valueOf(e.getStatus()),
                e.getTitle(),
                e.getCompany(),
                e.getHeadcountAffected(),
                e.getFunctionAffected(),
                e.getDestinationCountry(),
                e.getVendorInvolved(),
                e.getEventDate(),
                e.getSourceUrl(),
                e.getNotes(),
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
