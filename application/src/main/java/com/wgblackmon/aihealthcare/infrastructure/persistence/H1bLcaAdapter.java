package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * JPA-backed implementation of {@link H1bLcaPort}.
 *
 * <p>{@link #saveAll} upserts each summary by its composite grouping key
 * (employerNameNormalized, fiscalYear, fiscalQuarter, socCode) — if a row
 * for that group already exists, its summaryId is reused and its counts are
 * overwritten with the freshly re-aggregated values; otherwise a new row is
 * inserted using the caller-supplied summaryId. The file-hash
 * change-detection methods are backed by a separate single-purpose ledger
 * table so a quarterly 150–240MB DOL file is never re-downloaded/re-parsed
 * when unchanged.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class H1bLcaAdapter implements H1bLcaPort {

    private final H1bLcaFilingSummaryRepository summaryRepository;
    private final H1bLcaIngestedFileRepository  ingestedFileRepository;

    public H1bLcaAdapter(H1bLcaFilingSummaryRepository summaryRepository,
                          H1bLcaIngestedFileRepository ingestedFileRepository) {
        log.debug("H1bLcaAdapter() | summaryRepository={}, ingestedFileRepository={}",
                  summaryRepository.getClass().getSimpleName(),
                  ingestedFileRepository.getClass().getSimpleName());
        this.summaryRepository      = summaryRepository;
        this.ingestedFileRepository = ingestedFileRepository;
    }

    @Override
    public void saveAll(List<H1bLcaFilingSummary> summaries) {
        log.debug("saveAll() | count={}", summaries.size());
        for (H1bLcaFilingSummary summary : summaries) {
            H1bLcaFilingSummaryEntity entity = summaryRepository
                    .findByEmployerNameNormalizedAndFiscalYearAndFiscalQuarterAndSocCode(
                            summary.employerNameNormalized(), summary.fiscalYear(),
                            summary.fiscalQuarter(), summary.socCode())
                    .orElseGet(H1bLcaFilingSummaryEntity::new);
            boolean isNew = entity.getSummaryId() == null;
            if (isNew) {
                entity.setSummaryId(summary.summaryId());
            }
            entity.setEmployerNameNormalized(summary.employerNameNormalized());
            entity.setEmployerNameRaw(summary.employerNameRaw());
            entity.setFiscalYear(summary.fiscalYear());
            entity.setFiscalQuarter(summary.fiscalQuarter());
            entity.setSocCode(summary.socCode());
            entity.setSocTitle(summary.socTitle());
            entity.setCertifiedFilingCount(summary.certifiedFilingCount());
            entity.setTotalWorkerPositions(summary.totalWorkerPositions());
            entity.setSecondaryEntityFilingCount(summary.secondaryEntityFilingCount());
            entity.setSourceFileVersion(summary.sourceFileVersion());
            entity.setIngestedAt(summary.ingestedAt());
            summaryRepository.save(entity);
        }
        log.debug("saveAll() | return=void");
    }

    @Override
    public List<H1bLcaFilingSummary> findByEmployerNameNormalized(String employerNameNormalized) {
        log.debug("findByEmployerNameNormalized() | employerNameNormalized={}", employerNameNormalized);
        List<H1bLcaFilingSummary> result = summaryRepository
                .findByEmployerNameNormalizedOrderByFiscalYearDescFiscalQuarterDesc(employerNameNormalized)
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        log.debug("findByEmployerNameNormalized() | return={}", result.size());
        return result;
    }

    @Override
    public boolean hasAlreadyIngested(String sourceFileVersion, String contentHash) {
        log.debug("hasAlreadyIngested() | sourceFileVersion={}, contentHash={}", sourceFileVersion, contentHash);
        boolean result = ingestedFileRepository.findById(sourceFileVersion)
                .map(e -> e.getContentHash().equals(contentHash))
                .orElse(false);
        log.debug("hasAlreadyIngested() | return={}", result);
        return result;
    }

    @Override
    public void recordIngestedFileHash(String sourceFileVersion, String contentHash) {
        log.debug("recordIngestedFileHash() | sourceFileVersion={}, contentHash={}", sourceFileVersion, contentHash);
        H1bLcaIngestedFileEntity entity = ingestedFileRepository.findById(sourceFileVersion)
                .orElseGet(H1bLcaIngestedFileEntity::new);
        entity.setSourceFileVersion(sourceFileVersion);
        entity.setContentHash(contentHash);
        entity.setIngestedAt(Instant.now());
        ingestedFileRepository.save(entity);
        log.debug("recordIngestedFileHash() | return=void");
    }

    private H1bLcaFilingSummary toDomain(H1bLcaFilingSummaryEntity e) {
        return new H1bLcaFilingSummary(
                e.getSummaryId(),
                e.getEmployerNameNormalized(),
                e.getEmployerNameRaw(),
                e.getFiscalYear(),
                e.getFiscalQuarter(),
                e.getSocCode(),
                e.getSocTitle(),
                e.getCertifiedFilingCount(),
                e.getTotalWorkerPositions(),
                e.getSecondaryEntityFilingCount(),
                e.getSourceFileVersion(),
                e.getIngestedAt()
        );
    }
}
