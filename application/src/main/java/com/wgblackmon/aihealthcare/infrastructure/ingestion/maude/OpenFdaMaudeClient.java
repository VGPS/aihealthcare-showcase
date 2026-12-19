package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Thin client over openFDA's MAUDE adverse-event endpoint
 * ({@code https://api.fda.gov/device/event.json}).
 *
 * <p>Pulls every {@code event_type:(Death OR Injury)} report whose
 * {@code date_received} falls inside a rolling lookback window
 * ({@code aihealthcare.maude.lookback-days}, default 35) and hands each one to a
 * caller-supplied sink as a lightweight {@link MaudeReport}. No allowlist
 * filtering happens here — that is {@link MaudeHarvestAdapter}'s job.
 *
 * <p>Two openFDA constraints shape the paging, both measured live on 2026-12-19:
 * <ul>
 *   <li>Volume — a 35-day window held 50,763 Death/Injury reports across all
 *       devices, but openFDA rejects any {@code skip} above 25,000. The window is
 *       therefore queried one {@code date_received} day at a time (peak ~4,800
 *       reports/day), so no single query ever approaches the skip ceiling.</li>
 *   <li>Page size — {@code limit=1000} is refused with {@code API_KEY_MISSING}
 *       when no key is supplied, so pages are 100 reports without a key and 1,000
 *       with one.</li>
 * </ul>
 * Reports are streamed to the sink page by page rather than collected, so the
 * full window's narratives are never held in memory at once. openFDA answers a
 * zero-match query with HTTP 404 {@code NOT_FOUND}; that is treated as an empty
 * day. Any other non-2xx response propagates as an exception so the calling
 * scheduler records a failure (OPS-1 alerting).
 *
 * <p>The optional {@code aihealthcare.maude.api-key} is appended as
 * {@code &api_key=} only when non-blank, and is never logged.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
@Slf4j
@Component
public class OpenFdaMaudeClient {

    static final String BASE_URL = "https://api.fda.gov/device/event.json";
    static final int PAGE_SIZE_WITHOUT_KEY = 100;
    static final int PAGE_SIZE_WITH_KEY = 1000;
    static final int MAX_SKIP = 25_000;
    static final int NARRATIVE_MAX = 2000;

    private static final DateTimeFormatter FDA_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final int lookbackDays;
    private final String apiKey;
    private final Clock clock;

    /** Spring-managed constructor — builds a {@link RestClient} from the Boot-managed {@link RestClient.Builder}. */
    @Autowired
    public OpenFdaMaudeClient(RestClient.Builder restClientBuilder,
                              @Value("${aihealthcare.maude.lookback-days:35}") int lookbackDays,
                              @Value("${aihealthcare.maude.api-key:}") String apiKey) {
        this(restClientBuilder, lookbackDays, apiKey, Clock.systemUTC());
    }

    /** Package-private constructor for unit testing — accepts a fixed {@link Clock}. */
    OpenFdaMaudeClient(RestClient.Builder restClientBuilder, int lookbackDays, String apiKey, Clock clock) {
        log.debug("OpenFdaMaudeClient() | lookbackDays={}, apiKeyConfigured={}, clock={}",
                  lookbackDays, apiKey != null && !apiKey.isBlank(), clock);
        this.restClient = restClientBuilder.build();
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.lookbackDays = lookbackDays;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.clock = clock;
        log.debug("OpenFdaMaudeClient() | return=void");
    }

    /**
     * Streams every Death/Injury MAUDE report received within the lookback
     * window (today minus {@code lookbackDays} through today, UTC, inclusive)
     * to {@code sink}, one {@code date_received} day at a time.
     *
     * @param sink receives each report as it is deserialized
     * @return total number of reports passed to the sink
     */
    public int forEachDeathInjuryReport(Consumer<MaudeReport> sink) {
        log.debug("forEachDeathInjuryReport() | sink={}", sink);
        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.minusDays(lookbackDays);
        int total = 0;
        for (LocalDate day = from; !day.isAfter(today); day = day.plusDays(1)) {
            total += fetchDay(day, sink);
        }
        log.info("forEachDeathInjuryReport() | streamed {} Death/Injury reports for {}..{}", total, from, today);
        log.debug("forEachDeathInjuryReport() | return={}", total);
        return total;
    }

    private int fetchDay(LocalDate day, Consumer<MaudeReport> sink) {
        log.debug("fetchDay() | day={}", day);
        int pageSize = apiKey.isEmpty() ? PAGE_SIZE_WITHOUT_KEY : PAGE_SIZE_WITH_KEY;
        int count = 0;
        int skip = 0;
        while (true) {
            List<MaudeReport> page = fetchPage(day, pageSize, skip);
            for (MaudeReport report : page) {
                sink.accept(report);
            }
            count += page.size();
            if (page.size() < pageSize) {
                break;
            }
            skip += pageSize;
            if (skip > MAX_SKIP) {
                log.warn("fetchDay() | day={} hit openFDA skip ceiling ({}) — remaining reports for this day not fetched",
                         day, MAX_SKIP);
                break;
            }
        }
        log.debug("fetchDay() | return={}", count);
        return count;
    }

    private List<MaudeReport> fetchPage(LocalDate day, int pageSize, int skip) {
        log.debug("fetchPage() | day={}, pageSize={}, skip={}", day, pageSize, skip);
        String body = restClient.get()
                .uri(buildPageUri(day, pageSize, skip))
                .retrieve()
                // openFDA returns 404 NOT_FOUND for "No matches found!" — an empty day, not an error.
                .onStatus(status -> status.value() == 404, (request, response) -> { })
                .body(String.class);

        List<MaudeReport> result = new ArrayList<>();
        if (body == null || body.isBlank()) {
            log.debug("fetchPage() | return=0 (empty body)");
            return result;
        }
        try {
            JsonNode results = objectMapper.readTree(body).path("results");
            for (JsonNode node : results) {
                result.add(toReport(node));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse openFDA MAUDE response for day=" + day
                    + ", skip=" + skip + ": " + e.getMessage(), e);
        }
        log.debug("fetchPage() | return={}", result.size());
        return result;
    }

    /** Builds the pre-encoded query URI; never logged, since it may carry the API key. */
    URI buildPageUri(LocalDate day, int pageSize, int skip) {
        log.debug("buildPageUri() | day={}, pageSize={}, skip={}", day, pageSize, skip);
        String date = day.format(FDA_DATE);
        StringBuilder sb = new StringBuilder(BASE_URL)
                .append("?search=date_received:%5B").append(date).append("+TO+").append(date).append("%5D")
                .append("+AND+event_type:(Death+OR+Injury)")
                .append("&limit=").append(pageSize)
                .append("&skip=").append(skip);
        if (!apiKey.isEmpty()) {
            sb.append("&api_key=").append(URLEncoder.encode(apiKey, StandardCharsets.UTF_8));
        }
        URI result = URI.create(sb.toString());
        log.debug("buildPageUri() | return=(uri for day={}, skip={})", day, skip);
        return result;
    }

    private MaudeReport toReport(JsonNode node) {
        JsonNode device = node.path("device").path(0);
        String manufacturer = textOrNull(node, "manufacturer_name");
        if (manufacturer == null) {
            // Top-level manufacturer_name is routinely blank on real reports (confirmed live
            // 2026-12-19); the device-level manufacturer_d_name is the reliably populated one.
            manufacturer = textOrNull(device, "manufacturer_d_name");
        }
        return new MaudeReport(
                textOrNull(node, "mdr_report_key"),
                textOrNull(node, "report_number"),
                textOrNull(node, "event_type"),
                parseDate(textOrNull(node, "date_received")),
                parseDate(textOrNull(node, "date_of_event")),
                textOrNull(node, "pma_pmn_number"),
                manufacturer,
                textOrNull(device, "brand_name"),
                textOrNull(device, "generic_name"),
                buildNarrative(node.path("mdr_text"))
        );
    }

    private String buildNarrative(JsonNode mdrText) {
        StringBuilder sb = new StringBuilder();
        for (JsonNode entry : mdrText) {
            String text = textOrNull(entry, "text");
            if (text != null) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(text);
            }
        }
        if (sb.length() == 0) {
            return null;
        }
        // Same 2,000-char cap WikiCompilationAdapter.truncateBody() applies to article bodies.
        if (sb.length() > NARRATIVE_MAX) {
            return sb.substring(0, NARRATIVE_MAX) + "...";
        }
        return sb.toString();
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.length() < 8) {
            return null;
        }
        try {
            return LocalDate.parse(value.substring(0, 8), FDA_DATE);
        } catch (DateTimeParseException e) {
            log.warn("parseDate() | unparseable openFDA date '{}'", value);
            return null;
        }
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        String text = child.asText().trim();
        return text.isEmpty() ? null : text;
    }
}
