package com.wgblackmon.aihealthcare.infrastructure.ingestion.web;

import com.wgblackmon.aihealthcare.domain.model.PageChangeSource;
import com.wgblackmon.aihealthcare.domain.model.PageDiff;
import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;
import com.wgblackmon.aihealthcare.domain.port.outbound.VendorPageChangePort;
import com.wgblackmon.aihealthcare.domain.service.PageChangeDiffer;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceConfig;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceProperties;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Backfills the vendor page change history from Internet Archive snapshots (VC-1 pilot).
 *
 * <p>For each configured pilot page it lists one archived snapshot per month, fetches them oldest
 * first, extracts the main text with the same extraction the live monitor uses, and diffs each
 * snapshot against the previous usable one. Every difference is saved as an
 * {@link PageChangeSource#ARCHIVE} change whose time is the later snapshot's date and whose
 * {@code archiveUrl} points at that snapshot. The first usable snapshot is only a baseline.
 * Snapshots that extract to blank text (pages rendered by script are often archived as empty
 * shells) are skipped without moving the comparison point.
 *
 * <p>Politeness: a fixed pause precedes every request to the Archive, and an HTTP 429 stops the
 * whole run immediately (partial results are kept, and the run then fails so the admin is told).
 * Re-running is safe: a change whose archive URL is already stored is not saved again, at the cost
 * of re-fetching the snapshots. Like the live monitor this stores only changed lines, never a page.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Slf4j
@Component
public class VendorPageBackfillService {

    /** Outcome for one page. */
    public record PageReport(String sourceName, int snapshotsListed, int fetched, int emptySnapshots,
                             int failed, int changesSaved, int alreadyStored) {}

    /** Outcome for a whole run. */
    public record BackfillReport(List<PageReport> pages, boolean rateLimited) {}

    private final FeedSourceProperties feedSourceProperties;
    private final WaybackClient waybackClient;
    private final WebPageHarvester pageHarvester;
    private final VendorPageChangePort changePort;
    private final List<String> pilotSourceNames;
    private final int fromYear;
    private final int maxSnapshots;
    private final long delayMs;

    public VendorPageBackfillService(
            FeedSourceProperties feedSourceProperties,
            WaybackClient waybackClient,
            WebPageHarvester pageHarvester,
            VendorPageChangePort changePort,
            @Value("${aihealthcare.vendor-history.backfill.sources:OpenAI Usage Policies,Anthropic Acceptable Use Policy,Google Generative AI Prohibited Use Policy}")
            String pilotSources,
            @Value("${aihealthcare.vendor-history.backfill.from-year:2024}") int fromYear,
            @Value("${aihealthcare.vendor-history.backfill.max-snapshots:40}") int maxSnapshots,
            @Value("${aihealthcare.vendor-history.backfill.delay-ms:6000}") long delayMs) {
        log.debug("VendorPageBackfillService() | pilotSources={}, fromYear={}, maxSnapshots={}, delayMs={}",
                  pilotSources, fromYear, maxSnapshots, delayMs);
        this.feedSourceProperties = feedSourceProperties;
        this.waybackClient = waybackClient;
        this.pageHarvester = pageHarvester;
        this.changePort = changePort;
        List<String> names = new ArrayList<>();
        for (String name : pilotSources.split(",")) {
            if (!name.isBlank()) {
                names.add(name.trim());
            }
        }
        this.pilotSourceNames = List.copyOf(names);
        this.fromYear = fromYear;
        this.maxSnapshots = maxSnapshots;
        this.delayMs = delayMs;
    }

    /**
     * Runs the backfill for every configured pilot page.
     *
     * @return the per-page report
     * @throws IllegalStateException if the Archive rate-limited the run (after logging the partial report)
     */
    public BackfillReport run() {
        log.debug("run() | pilotSourceNames={}", pilotSourceNames);
        List<PageReport> pages = new ArrayList<>();
        boolean rateLimited = false;

        for (FeedSourceConfig source : pilotSources()) {
            try {
                pages.add(backfillPage(source));
            } catch (WaybackClient.RateLimitedException ex) {
                log.warn("run() | rate limited while processing '{}': {}", source.name(), ex.getMessage());
                rateLimited = true;
                break;
            }
        }

        BackfillReport report = new BackfillReport(List.copyOf(pages), rateLimited);
        log.info("run() | vendor page backfill finished: rateLimited={}, pages={}", rateLimited, pages);
        if (rateLimited) {
            throw new IllegalStateException(
                    "Wayback Machine rate-limited the vendor page backfill; partial results kept: " + pages);
        }
        log.debug("run() | return={}", report);
        return report;
    }

    private List<FeedSourceConfig> pilotSources() {
        List<FeedSourceConfig> result = new ArrayList<>();
        for (FeedSourceConfig config : feedSourceProperties.toFeedSourceConfigs()) {
            if (config.tier() == FeedSourceConfig.FeedTier.COMPETITOR && config.active()
                    && pilotSourceNames.contains(config.name())) {
                result.add(config);
            }
        }
        return result;
    }

    private PageReport backfillPage(FeedSourceConfig source) {
        log.debug("backfillPage() | source={}, url={}", source.name(), source.url());
        pause();
        List<WaybackClient.Snapshot> snapshots = waybackClient.listMonthlySnapshots(source.url(), fromYear);
        int listed = snapshots.size();
        if (snapshots.size() > maxSnapshots) {
            snapshots = snapshots.subList(snapshots.size() - maxSnapshots, snapshots.size());
        }

        int fetched = 0;
        int empty = 0;
        int failed = 0;
        int saved = 0;
        int alreadyStored = 0;
        String previousText = null;
        String previousHash = null;
        java.time.Instant previousCapturedAt = null;

        for (WaybackClient.Snapshot snapshot : snapshots) {
            pause();
            String html;
            try {
                html = waybackClient.fetchRaw(snapshot);
            } catch (WaybackClient.RateLimitedException ex) {
                throw ex;
            } catch (Exception ex) {
                failed++;
                log.warn("backfillPage() | fetch failed for '{}' snapshot {}: {}",
                         source.name(), snapshot.timestamp(), ex.getMessage());
                continue;
            }
            fetched++;

            Document doc = Jsoup.parse(html);
            String text = pageHarvester.extractMainContent(doc);
            if (text == null || text.isBlank()) {
                empty++;
                log.debug("backfillPage() | '{}' snapshot {} extracted to blank text; skipped",
                          source.name(), snapshot.timestamp());
                continue;
            }
            String hash = pageHarvester.sha256(text);

            if (previousText != null) {
                PageDiff diff = PageChangeDiffer.diff(previousText, text);
                if (!diff.isEmpty()) {
                    if (changePort.existsByArchiveUrl(snapshot.viewUrl())) {
                        alreadyStored++;
                    } else {
                        String title = doc.title().isBlank() ? source.name() : doc.title();
                        changePort.save(new VendorPageChange(
                                UUID.randomUUID().toString(), source.url(), source.name(), title,
                                snapshot.capturedAt(), diff.added(), diff.removed(),
                                diff.addedCount(), diff.removedCount(), previousHash, hash,
                                PageChangeSource.ARCHIVE, snapshot.viewUrl(), previousCapturedAt));
                        saved++;
                    }
                }
            }
            previousText = text;
            previousHash = hash;
            previousCapturedAt = snapshot.capturedAt();
        }

        PageReport report = new PageReport(source.name(), listed, fetched, empty, failed, saved, alreadyStored);
        log.info("backfillPage() | {}", report);
        log.debug("backfillPage() | return={}", report);
        return report;
    }

    private void pause() {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Vendor page backfill interrupted", ex);
        }
    }
}
