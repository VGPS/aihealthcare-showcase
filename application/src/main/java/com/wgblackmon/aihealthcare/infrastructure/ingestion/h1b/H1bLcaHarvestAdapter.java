package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import com.wgblackmon.aihealthcare.domain.model.H1bLcaFilingSummary;
import com.wgblackmon.aihealthcare.domain.model.HealthcareAiCompany;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaHarvestPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.H1bLcaPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.HealthcareAiCompanyPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Infrastructure implementation of {@link H1bLcaHarvestPort}.
 *
 * <p>Orchestrates: resolve the current fiscal quarter's candidate URLs
 * ({@link DolLcaFileResolver}) → download + hash the first one that
 * resolves ({@link DolLcaDownloader}) → skip entirely if unchanged since
 * the last ingest ({@link H1bLcaPort#hasAlreadyIngested}) → stream-parse
 * and filter to healthcare-NAICS or directory-matched rows
 * ({@link DolLcaStreamingParser}) → persist the aggregated summaries and
 * record the new file hash. Mirrors {@code CompositeRegulatoryHarvester}'s
 * per-source graceful-failure shape, applied here across quarter fallback
 * candidates instead of across independent sources.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Component
public class H1bLcaHarvestAdapter implements H1bLcaHarvestPort {

    private final DolLcaFileResolver fileResolver;
    private final DolLcaDownloader downloader;
    private final DolLcaStreamingParser parser;
    private final H1bLcaPort h1bLcaPort;
    private final HealthcareAiCompanyPort companyPort;
    private final H1bLcaHarvestProperties properties;

    public H1bLcaHarvestAdapter(DolLcaFileResolver fileResolver, DolLcaDownloader downloader,
                                 DolLcaStreamingParser parser, H1bLcaPort h1bLcaPort,
                                 HealthcareAiCompanyPort companyPort, H1bLcaHarvestProperties properties) {
        log.debug("H1bLcaHarvestAdapter()");
        this.fileResolver = fileResolver;
        this.downloader = downloader;
        this.parser = parser;
        this.h1bLcaPort = h1bLcaPort;
        this.companyPort = companyPort;
        this.properties = properties;
    }

    @Override
    public List<H1bLcaFilingSummary> harvestCurrentQuarter() {
        log.debug("harvestCurrentQuarter()");

        List<DolLcaFileResolver.DolLcaCandidate> candidates = fileResolver.candidateUrlsNewestFirst();
        for (DolLcaFileResolver.DolLcaCandidate candidate : candidates) {
            try {
                List<H1bLcaFilingSummary> result = tryHarvest(candidate);
                if (result != null) {
                    log.debug("harvestCurrentQuarter() | return={} summaries from {}",
                              result.size(), candidate.sourceFileVersion());
                    return result;
                }
            } catch (Exception e) {
                log.warn("harvestCurrentQuarter() | candidate={} failed: {}",
                          candidate.sourceFileVersion(), e.getMessage());
            }
        }
        log.debug("harvestCurrentQuarter() | return=empty (no candidate resolved)");
        return List.of();
    }

    /**
     * Attempts one candidate file. Returns {@code null} (not an empty list)
     * when the file itself can't be downloaded, so the caller falls back to
     * the prior quarter; returns an empty list when the file downloads but
     * is unchanged since the last ingest (a legitimate "nothing new" result,
     * not a failure).
     */
    private List<H1bLcaFilingSummary> tryHarvest(DolLcaFileResolver.DolLcaCandidate candidate) throws Exception {
        DolLcaDownloader.DownloadResult download = downloader.download(candidate.url());
        if (download == null) {
            return null;
        }

        try {
            if (h1bLcaPort.hasAlreadyIngested(candidate.sourceFileVersion(), download.contentHash())) {
                log.debug("tryHarvest() | {} unchanged since last ingest, skipping parse",
                          candidate.sourceFileVersion());
                return List.of();
            }

            int fiscalYear = fiscalYearFrom(candidate.sourceFileVersion());
            int fiscalQuarter = fiscalQuarterFrom(candidate.sourceFileVersion());
            Predicate<String> employerNameMatcher = buildEmployerNameMatcher();

            List<H1bLcaRawAggregate> rawAggregates;
            try (InputStream xlsxStream = Files.newInputStream(download.path())) {
                rawAggregates = parser.parse(xlsxStream, fiscalYear, fiscalQuarter,
                        properties.getHealthcareNaicsPrefixes(), employerNameMatcher);
            }

            Instant now = Instant.now();
            List<H1bLcaFilingSummary> summaries = rawAggregates.stream()
                    .map(raw -> toSummary(raw, candidate.sourceFileVersion(), now))
                    .collect(Collectors.toList());

            h1bLcaPort.saveAll(summaries);
            h1bLcaPort.recordIngestedFileHash(candidate.sourceFileVersion(), download.contentHash());
            return summaries;
        } finally {
            Files.deleteIfExists(download.path());
        }
    }

    private Predicate<String> buildEmployerNameMatcher() {
        List<HealthcareAiCompany> companies = companyPort.findAll();
        Set<String> directoryNormalizedNames = companies.stream()
                .map(HealthcareAiCompany::nameNormalized)
                .filter(name -> name != null && !name.isBlank())
                .collect(Collectors.toSet());

        return employerNameRaw -> {
            String normalized = normalizeEmployerName(employerNameRaw);
            if (normalized.isBlank()) {
                return false;
            }
            for (String directoryName : directoryNormalizedNames) {
                if (normalized.equals(directoryName)
                        || normalized.startsWith(directoryName)
                        || directoryName.startsWith(normalized)) {
                    return true;
                }
            }
            return false;
        };
    }

    private String normalizeEmployerName(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private H1bLcaFilingSummary toSummary(H1bLcaRawAggregate raw, String sourceFileVersion, Instant ingestedAt) {
        return new H1bLcaFilingSummary(
                UUID.randomUUID().toString(),
                normalizeEmployerName(raw.employerNameRaw()),
                raw.employerNameRaw(),
                raw.fiscalYear(),
                raw.fiscalQuarter(),
                raw.socCode(),
                raw.socTitle() == null ? raw.socCode() : raw.socTitle(),
                raw.certifiedFilingCount(),
                raw.totalWorkerPositions(),
                raw.secondaryEntityFilingCount(),
                sourceFileVersion,
                ingestedAt
        );
    }

    private int fiscalYearFrom(String sourceFileVersion) {
        return Integer.parseInt(sourceFileVersion.substring(2, 6));
    }

    private int fiscalQuarterFrom(String sourceFileVersion) {
        return Integer.parseInt(sourceFileVersion.substring(sourceFileVersion.length() - 1));
    }
}
