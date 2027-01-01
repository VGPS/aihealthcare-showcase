package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.port.outbound.ContentHashPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

/**
 * JPA-backed adapter implementing {@link ContentHashPort}.
 *
 * <p>Stores and retrieves SHA-256 content hashes for monitored web pages
 * using the {@code page_content_hashes} table.  The {@code saveHash} method
 * performs an upsert — if a row for the URL already exists, its hash and
 * timestamp are updated in place. The last extracted page text (a working copy for VC-1
 * diffing) is kept in the same row and is left untouched by {@code saveHash}.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-04-19
 * @updated 2027-01-01
 */
@Slf4j
@Component
public class ContentHashAdapter implements ContentHashPort {

    private final PageContentHashRepository repository;

    public ContentHashAdapter(PageContentHashRepository repository) {
        log.debug("ContentHashAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public String getHash(String pageUrl) {
        log.debug("getHash() | pageUrl={}", pageUrl);
        Optional<PageContentHashEntity> entity = repository.findByPageUrl(pageUrl);
        String result = entity.map(PageContentHashEntity::getContentHash).orElse(null);
        log.debug("getHash() | return={}", result);
        return result;
    }

    @Override
    public void saveHash(String pageUrl, String contentHash) {
        log.debug("saveHash() | pageUrl={}, contentHash={}", pageUrl, contentHash);
        Optional<PageContentHashEntity> existing = repository.findByPageUrl(pageUrl);
        PageContentHashEntity entity;
        if (existing.isPresent()) {
            entity = existing.get();
            entity.setContentHash(contentHash);
            entity.setLastCheckedAt(Instant.now());
        } else {
            entity = new PageContentHashEntity(pageUrl, contentHash, Instant.now());
        }
        repository.save(entity);
        log.debug("saveHash() | return=void");
    }

    @Override
    public String getText(String pageUrl) {
        log.debug("getText() | pageUrl={}", pageUrl);
        String result = repository.findByPageUrl(pageUrl)
                .map(PageContentHashEntity::getLastText)
                .orElse(null);
        log.debug("getText() | return={} chars", result == null ? null : result.length());
        return result;
    }

    @Override
    public void saveText(String pageUrl, String text) {
        log.debug("saveText() | pageUrl={}, text.length={}", pageUrl, text == null ? null : text.length());
        Optional<PageContentHashEntity> existing = repository.findByPageUrl(pageUrl);
        if (existing.isEmpty()) {
            log.warn("saveText() | no hash row for pageUrl={}; text not stored", pageUrl);
        } else {
            PageContentHashEntity entity = existing.get();
            entity.setLastText(text);
            repository.save(entity);
        }
        log.debug("saveText() | return=void");
    }
}
