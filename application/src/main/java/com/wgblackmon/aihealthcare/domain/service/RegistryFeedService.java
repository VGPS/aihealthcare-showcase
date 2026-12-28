package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.FeedChannel;
import com.wgblackmon.aihealthcare.domain.model.FeedEntry;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

/**
 * Builds the entries and channel headers for the three public registry feeds (RSS-1):
 * liability, payer litigation and workforce displacement.
 *
 * <p>Only records the public registry page also shows are included: anything still
 * {@code PENDING_REVIEW} is excluded. Summaries are built from structured fields only; free-text
 * notes and article text never enter a feed. Each entry links to its registry page on this site
 * (tagged with {@code utm_source=rss}) and to the original source when one is recorded. Newest
 * change first, at most {@value #MAX_ENTRIES} entries per feed. Stand-alone: each feed reads only
 * its own registry's port and the registries are never merged.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public final class RegistryFeedService {

    /** Maximum entries per feed. */
    public static final int MAX_ENTRIES = 50;

    private final LiabilityIncidentPort liabilityPort;
    private final PayerLitigationPort payerPort;
    private final WorkforceDisplacementPort workforcePort;
    private final String baseUrl;

    public RegistryFeedService(LiabilityIncidentPort liabilityPort, PayerLitigationPort payerPort,
                               WorkforceDisplacementPort workforcePort, String baseUrl) {
        this.liabilityPort = liabilityPort;
        this.payerPort = payerPort;
        this.workforcePort = workforcePort;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    // ── Channels ────────────────────────────────────────────────────────────────

    public FeedChannel liabilityChannel() {
        return channel("liability", "AI Healthcare Liability Registry",
                "Lawsuits, FDA actions and other public records naming an AI system in healthcare harm.");
    }

    public FeedChannel payerLitigationChannel() {
        return channel("payer-litigation", "Payer AI Litigation Registry",
                "Lawsuits against health insurers and prior-authorization vendors over algorithmic coverage decisions.");
    }

    public FeedChannel workforceDisplacementChannel() {
        return channel("workforce-displacement", "Workforce Displacement Tracker",
                "Reported layoffs, offshoring and AI-automation job cuts in healthcare.");
    }

    // ── Entries ─────────────────────────────────────────────────────────────────

    public List<FeedEntry> liabilityEntries() {
        List<FeedEntry> out = new ArrayList<>();
        for (LiabilityIncident i : liabilityPort.findAll()) {
            if (i.status() == null || i.status() == IncidentStatus.PENDING_REVIEW) {
                continue;
            }
            StringJoiner s = new StringJoiner(" ");
            s.add(join(" · ", i.incidentType().displayName(), i.harmType() == null ? null : i.harmType().displayName(),
                    i.status().displayName()) + ".");
            addPart(s, "Defendant", i.defendant());
            addPart(s, "Court", i.court());
            addPart(s, "Filed", i.filingDate() == null ? null : i.filingDate().toString());
            out.add(entry("liability", i.incidentId(), i.title(), i.sourceUrl(), i.createdAt(), i.updatedAt(),
                    i.filingDate(), s.toString()));
        }
        return newestFirst(out);
    }

    public List<FeedEntry> payerLitigationEntries() {
        List<FeedEntry> out = new ArrayList<>();
        for (PayerLitigationEvent c : payerPort.findAll()) {
            if (c.caseStatus() == PayerCaseStatus.PENDING_REVIEW) {
                continue;
            }
            StringJoiner s = new StringJoiner(" ");
            s.add("Status: " + c.caseStatus().displayName() + ".");
            addPart(s, "Defendant", c.defendant());
            addPart(s, "Court", c.court());
            addPart(s, "Filed", c.filingDate() == null ? null : c.filingDate().toString());
            addPart(s, "AI system", c.aiSystemName());
            out.add(entry("payer-litigation", c.caseId(), c.caseCaption(), c.sourceUrl(), c.createdAt(),
                    c.updatedAt(), c.filingDate(), s.toString()));
        }
        return newestFirst(out);
    }

    public List<FeedEntry> workforceDisplacementEntries() {
        List<FeedEntry> out = new ArrayList<>();
        for (WorkforceDisplacementEvent e : workforcePort.findAll()) {
            if (e.status() == WorkforceEventStatus.PENDING_REVIEW) {
                continue;
            }
            StringJoiner s = new StringJoiner(" ");
            s.add(join(" · ", e.eventType().displayName(), e.status().displayName()) + ".");
            addPart(s, "Company", e.company());
            addPart(s, "Headcount", e.headcountAffected() == null ? null : String.valueOf(e.headcountAffected()));
            addPart(s, "Function", e.functionAffected());
            addPart(s, "Destination", e.destinationCountry());
            addPart(s, "Vendor", e.vendorInvolved());
            addPart(s, "Event date", e.eventDate() == null ? null : e.eventDate().toString());
            out.add(entry("workforce-displacement", e.eventId(), e.title(), e.sourceUrl(), e.createdAt(),
                    e.updatedAt(), e.eventDate(), s.toString()));
        }
        return newestFirst(out);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────

    private FeedChannel channel(String path, String title, String subtitle) {
        String self = baseUrl + "/feed/" + path + ".xml";
        return new FeedChannel(self, title, subtitle, self, baseUrl + "/" + path);
    }

    private FeedEntry entry(String registry, String recordId, String title, String sourceUrl,
                            Instant createdAt, Instant updatedAt, LocalDate fallbackDate, String summary) {
        Instant updated = updatedAt != null ? updatedAt
                : createdAt != null ? createdAt
                : fallbackDate != null ? fallbackDate.atStartOfDay().toInstant(ZoneOffset.UTC)
                : Instant.EPOCH;
        String link = baseUrl + "/" + registry + "?utm_source=rss&utm_medium=feed&utm_campaign=" + registry;
        String related = sourceUrl != null && (sourceUrl.startsWith("https://") || sourceUrl.startsWith("http://"))
                ? sourceUrl : null;
        return new FeedEntry(baseUrl + "/" + registry + "#" + recordId, title, link, related,
                createdAt, updated, summary);
    }

    private static List<FeedEntry> newestFirst(List<FeedEntry> entries) {
        return entries.stream()
                .sorted(Comparator.comparing(FeedEntry::updated).reversed()
                        .thenComparing(FeedEntry::id))
                .limit(MAX_ENTRIES)
                .toList();
    }

    private static void addPart(StringJoiner joiner, String label, String value) {
        if (value != null && !value.isBlank()) {
            joiner.add(label + ": " + value.trim() + ".");
        }
    }

    private static String join(String separator, String... parts) {
        StringJoiner j = new StringJoiner(separator);
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                j.add(p);
            }
        }
        return j.toString();
    }
}
