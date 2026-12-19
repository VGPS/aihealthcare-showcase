package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.HarmType;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.IncidentType;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeAiDeviceClearancePort;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeHarvestPort;
import com.wgblackmon.aihealthcare.domain.service.CompanyAliasResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Infrastructure implementation of {@link MaudeHarvestPort} (MD-1).
 *
 * <p>Orchestrates: load the FDA AI/ML device allowlist
 * ({@link MaudeAiDeviceClearancePort}) → stream the lookback window's
 * Death/Injury reports from {@link OpenFdaMaudeClient} → keep only reports whose
 * {@code pma_pmn_number} is an exact allowlist member (and whose event type is
 * Death or Injury — {@code Malfunction} is excluded here too, not just in the
 * query) → skip any report whose report-number-keyed openFDA {@code sourceUrl}
 * already exists on a {@link LiabilityIncident} → map the rest to
 * {@code PENDING_REVIEW} incidents.
 *
 * <p>Deterministic field mapping, zero LLM cost: {@code incidentType=FDA_FLAG},
 * {@code harmType=DEVICE_MALFUNCTION}, {@code defendantType=VENDOR},
 * {@code defendant} = manufacturer name through
 * {@link CompanyAliasResolver#resolveAlias(String)}. A proposal records that a
 * mandatory adverse-event report exists for an FDA-listed AI/ML device — it does
 * not establish that the AI function caused the harm; the admin review at
 * {@code /admin/liability} decides what is published.
 *
 * <p>If the allowlist is empty (e.g. first deploy, before the monthly refresh
 * has run) the harvest returns immediately without querying openFDA.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
@Slf4j
@Component
public class MaudeHarvestAdapter implements MaudeHarvestPort {

    static final String SOURCE_URL_BY_REPORT_NUMBER =
            "https://api.fda.gov/device/event.json?search=report_number:%22";
    static final String SOURCE_URL_BY_MDR_KEY =
            "https://api.fda.gov/device/event.json?search=mdr_report_key:%22";
    static final String UNKNOWN_MANUFACTURER = "Unknown manufacturer";
    static final String COURT = "FDA MAUDE";

    private final OpenFdaMaudeClient maudeClient;
    private final MaudeAiDeviceClearancePort allowlistPort;
    private final LiabilityIncidentPort incidentPort;

    public MaudeHarvestAdapter(OpenFdaMaudeClient maudeClient,
                               MaudeAiDeviceClearancePort allowlistPort,
                               LiabilityIncidentPort incidentPort) {
        log.debug("MaudeHarvestAdapter() | maudeClient={}, allowlistPort={}, incidentPort={}",
                  maudeClient, allowlistPort, incidentPort);
        this.maudeClient = maudeClient;
        this.allowlistPort = allowlistPort;
        this.incidentPort = incidentPort;
        log.debug("MaudeHarvestAdapter() | return=void");
    }

    @Override
    public List<LiabilityIncident> harvestRecentDeathInjuryReports() {
        log.debug("harvestRecentDeathInjuryReports()");

        Set<String> allowlist = allowlistPort.allClearanceNumbers();
        if (allowlist.isEmpty()) {
            log.warn("harvestRecentDeathInjuryReports() | AI/ML device allowlist is empty — "
                     + "run the allowlist refresh first; skipping openFDA query");
            log.debug("harvestRecentDeathInjuryReports() | return=0 (empty allowlist)");
            return List.of();
        }

        List<MaudeReport> matches = new ArrayList<>();
        int scanned = maudeClient.forEachDeathInjuryReport(report -> {
            if (isHarmEvent(report.eventType()) && isAllowlisted(report.pmaPmnNumber(), allowlist)) {
                matches.add(report);
            }
        });

        Instant now = Instant.now();
        Set<String> seenThisRun = new HashSet<>();
        List<LiabilityIncident> result = new ArrayList<>();
        int alreadyProposed = 0;
        for (MaudeReport report : matches) {
            String sourceUrl = buildSourceUrl(report);
            if (sourceUrl == null) {
                log.warn("harvestRecentDeathInjuryReports() | report with no report_number or mdr_report_key skipped");
                continue;
            }
            if (!seenThisRun.add(sourceUrl) || incidentPort.existsBySourceUrl(sourceUrl)) {
                alreadyProposed++;
                continue;
            }
            result.add(toIncident(report, sourceUrl, now));
        }

        log.info("harvestRecentDeathInjuryReports() | scanned={}, allowlistMatches={}, alreadyProposed={}, new={}",
                 scanned, matches.size(), alreadyProposed, result.size());
        log.debug("harvestRecentDeathInjuryReports() | return={}", result.size());
        return result;
    }

    private boolean isHarmEvent(String eventType) {
        return "Death".equalsIgnoreCase(eventType) || "Injury".equalsIgnoreCase(eventType);
    }

    private boolean isAllowlisted(String pmaPmnNumber, Set<String> allowlist) {
        return pmaPmnNumber != null && allowlist.contains(pmaPmnNumber.trim().toUpperCase(Locale.ROOT));
    }

    /**
     * The openFDA query for this one report — always reachable, no key, and unique
     * per MAUDE report, so it doubles as the dedup key (MD-1 decisions 3 and 5).
     * Never carries the configured API key.
     */
    String buildSourceUrl(MaudeReport report) {
        log.debug("buildSourceUrl() | reportNumber={}, mdrReportKey={}", report.reportNumber(), report.mdrReportKey());
        String result = null;
        if (report.reportNumber() != null) {
            result = SOURCE_URL_BY_REPORT_NUMBER
                    + URLEncoder.encode(report.reportNumber(), StandardCharsets.UTF_8) + "%22";
        } else if (report.mdrReportKey() != null) {
            result = SOURCE_URL_BY_MDR_KEY
                    + URLEncoder.encode(report.mdrReportKey(), StandardCharsets.UTF_8) + "%22";
        }
        log.debug("buildSourceUrl() | return={}", result);
        return result;
    }

    private LiabilityIncident toIncident(MaudeReport report, String sourceUrl, Instant now) {
        boolean death = "Death".equalsIgnoreCase(report.eventType());
        String device = firstNonNull(report.brandName(), report.genericName(), report.pmaPmnNumber());
        String title = device + " — patient " + (death ? "death" : "injury") + " reported to FDA MAUDE";
        String defendant = report.manufacturerName() == null
                ? UNKNOWN_MANUFACTURER
                : CompanyAliasResolver.resolveAlias(report.manufacturerName());
        LocalDate eventDate = report.dateOfEvent() != null ? report.dateOfEvent() : report.dateReceived();

        return new LiabilityIncident(
                UUID.randomUUID().toString(),
                IncidentType.FDA_FLAG,
                HarmType.DEVICE_MALFUNCTION,
                IncidentStatus.PENDING_REVIEW,
                title,
                null,
                defendant,
                null,
                COURT,
                report.reportNumber(),
                report.dateOfEvent(),
                eventDate,
                null,
                sourceUrl,
                buildNotes(report, death),
                now,
                now,
                DefendantType.VENDOR,
                null
        );
    }

    private String buildNotes(MaudeReport report, boolean death) {
        StringBuilder sb = new StringBuilder()
                .append("Auto-proposed from an FDA MAUDE mandatory adverse-event report (MD-1, no LLM). ")
                .append("Event type: ").append(death ? "Death" : "Injury").append(". ")
                .append("FDA authorization ").append(report.pmaPmnNumber())
                .append(" is on FDA's AI-Enabled Medical Devices list. ");
        if (report.genericName() != null) {
            sb.append("Device: ").append(report.genericName()).append(". ");
        }
        sb.append("MAUDE report number: ").append(report.reportNumber())
          .append("; MDR report key: ").append(report.mdrReportKey())
          .append("; date received: ").append(report.dateReceived()).append(". ")
          .append("A MAUDE report records that a patient ").append(death ? "death" : "injury")
          .append(" involving the device was reported to FDA; it does not by itself establish that the device")
          .append(" or its AI function caused the harm.");
        if (report.narrative() != null) {
            sb.append("\n\nMAUDE narrative excerpt:\n").append(report.narrative());
        }
        return sb.toString();
    }

    private String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return "Unknown device";
    }
}
