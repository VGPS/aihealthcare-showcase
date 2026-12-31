package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.CampaignHitCount;
import com.wgblackmon.aihealthcare.domain.model.CampaignTrafficReport;
import com.wgblackmon.aihealthcare.domain.port.outbound.CampaignHitPort;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the {@link CampaignTrafficReport} behind the admin chart.
 *
 * <p>Reads aggregated counts from {@link CampaignHitPort} and fills in zero-hit days so the chart
 * axis is continuous. The window is clamped to 1 to 365 days and always ends today (UTC).
 * Takes a {@link Clock} so tests control "today".
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public class CampaignTrafficService {

    static final int MIN_DAYS = 1;
    static final int MAX_DAYS = 365;

    private final CampaignHitPort port;
    private final Clock clock;

    public CampaignTrafficService(CampaignHitPort port, Clock clock) {
        this.port  = port;
        this.clock = clock;
    }

    /** Build the report for the last {@code days} UTC days including today. */
    public CampaignTrafficReport report(int days) {
        int window = Math.max(MIN_DAYS, Math.min(MAX_DAYS, days));
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate first = today.minusDays(window - 1L);
        Instant since = first.atStartOfDay(ZoneOffset.UTC).toInstant();

        List<CampaignHitCount> counts = port.countsSince(since);

        List<String> labels = new ArrayList<>();
        for (int i = 0; i < window; i++) {
            labels.add(first.plusDays(i).toString());
        }

        Map<String, Long> totalByPath = new LinkedHashMap<>();
        long total = 0;
        for (CampaignHitCount c : counts) {
            totalByPath.merge(c.path(), c.hits(), Long::sum);
            total += c.hits();
        }
        List<String> pathsBusiestFirst = totalByPath.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();

        Map<String, List<Long>> series = new LinkedHashMap<>();
        for (String path : pathsBusiestFirst) {
            List<Long> perDay = new ArrayList<>();
            for (int i = 0; i < window; i++) {
                perDay.add(0L);
            }
            series.put(path, perDay);
        }
        for (CampaignHitCount c : counts) {
            int index = (int) java.time.temporal.ChronoUnit.DAYS.between(first, c.day());
            if (index >= 0 && index < window) {
                List<Long> perDay = series.get(c.path());
                perDay.set(index, perDay.get(index) + c.hits());
            }
        }

        List<CampaignHitCount> rows = new ArrayList<>(counts);
        rows.sort(Comparator.comparing(CampaignHitCount::day).reversed()
                .thenComparing(Comparator.comparingLong(CampaignHitCount::hits).reversed())
                .thenComparing(CampaignHitCount::path));

        return new CampaignTrafficReport(window, labels, series, rows, total);
    }
}
