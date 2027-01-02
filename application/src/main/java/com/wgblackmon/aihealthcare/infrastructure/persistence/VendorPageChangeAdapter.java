package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.PageChangeSource;
import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;
import com.wgblackmon.aihealthcare.domain.port.outbound.VendorPageChangePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * JPA-backed implementation of {@link VendorPageChangePort} (VC-1).
 *
 * <p>Append-only: it exposes save and read, and no update or delete. Added and removed lines are
 * stored newline-joined in TEXT columns and split again on load. Over-long short text fields are
 * truncated to the column length with a WARN log rather than failing the save.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Slf4j
@Component
public class VendorPageChangeAdapter implements VendorPageChangePort {

    private static final int URL_MAX    = 2048;
    private static final int VENDOR_MAX = 200;
    private static final int TITLE_MAX  = 500;

    private final VendorPageChangeRepository repository;

    public VendorPageChangeAdapter(VendorPageChangeRepository repository) {
        log.debug("VendorPageChangeAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(VendorPageChange change) {
        log.debug("save() | changeId={}, pageUrl={}", change.changeId(), change.pageUrl());
        repository.save(toEntity(change));
        log.debug("save() | return=void");
    }

    @Override
    public List<VendorPageChange> findRecent(int limit) {
        log.debug("findRecent() | limit={}", limit);
        List<VendorPageChange> result = new ArrayList<>();
        if (limit > 0) {
            for (VendorPageChangeEntity e : repository.findAllByOrderByDetectedAtDesc(PageRequest.of(0, limit))) {
                result.add(toDomain(e));
            }
        }
        log.debug("findRecent() | return={}", result.size());
        return result;
    }

    @Override
    public boolean existsByArchiveUrl(String archiveUrl) {
        log.debug("existsByArchiveUrl() | archiveUrl={}", archiveUrl);
        boolean result = archiveUrl != null && repository.existsByArchiveUrl(archiveUrl);
        log.debug("existsByArchiveUrl() | return={}", result);
        return result;
    }

    @Override
    public java.util.Optional<java.time.Instant> findLatestDetectedAt(String pageUrl) {
        log.debug("findLatestDetectedAt() | pageUrl={}", pageUrl);
        java.util.Optional<java.time.Instant> result = pageUrl == null
                ? java.util.Optional.empty()
                : repository.findFirstByPageUrlOrderByDetectedAtDesc(pageUrl)
                            .map(VendorPageChangeEntity::getDetectedAt);
        log.debug("findLatestDetectedAt() | return={}", result);
        return result;
    }

    private VendorPageChangeEntity toEntity(VendorPageChange c) {
        VendorPageChangeEntity e = new VendorPageChangeEntity();
        e.setChangeId(c.changeId());
        e.setPageUrl(truncate(c.pageUrl(), URL_MAX));
        e.setVendorName(truncate(c.vendorName(), VENDOR_MAX));
        e.setPageTitle(truncate(c.pageTitle(), TITLE_MAX));
        e.setDetectedAt(c.detectedAt());
        e.setAddedLines(String.join("\n", c.addedLines()));
        e.setRemovedLines(String.join("\n", c.removedLines()));
        e.setAddedCount(c.addedCount());
        e.setRemovedCount(c.removedCount());
        e.setPreviousHash(c.previousHash());
        e.setNewHash(c.newHash());
        e.setSource(c.source().name());
        e.setArchiveUrl(truncate(c.archiveUrl(), URL_MAX));
        e.setPreviousSeenAt(c.previousSeenAt());
        return e;
    }

    private VendorPageChange toDomain(VendorPageChangeEntity e) {
        return new VendorPageChange(
                e.getChangeId(),
                e.getPageUrl(),
                e.getVendorName(),
                e.getPageTitle(),
                e.getDetectedAt(),
                splitLines(e.getAddedLines()),
                splitLines(e.getRemovedLines()),
                e.getAddedCount(),
                e.getRemovedCount(),
                e.getPreviousHash(),
                e.getNewHash(),
                e.getSource() == null ? PageChangeSource.LIVE : PageChangeSource.valueOf(e.getSource()),
                e.getArchiveUrl(),
                e.getPreviousSeenAt());
    }

    private List<String> splitLines(String joined) {
        List<String> lines = new ArrayList<>();
        if (joined != null && !joined.isEmpty()) {
            lines.addAll(List.of(joined.split("\n")));
        }
        return lines;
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
