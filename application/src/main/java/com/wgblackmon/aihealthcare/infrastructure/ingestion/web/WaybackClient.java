package com.wgblackmon.aihealthcare.infrastructure.ingestion.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal client for the Internet Archive's Wayback Machine (VC-1 backfill).
 *
 * <p>Two calls only: list one successful snapshot per month for a URL (the CDX index), and fetch
 * the raw archived copy of one snapshot (the {@code id_} URL form returns the original page
 * without the archive's banner or rewritten links). The Archive throttles automated traffic
 * aggressively, so an HTTP 429 is surfaced as {@link RateLimitedException} and callers must stop,
 * not retry. Pacing between calls is the caller's job. Does not parse pages or persist anything.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Slf4j
@Component
public class WaybackClient {

    static final String BASE = "https://web.archive.org";

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** One archived capture of a page. */
    public record Snapshot(String timestamp, String originalUrl) {

        /** @return URL of the raw archived page (no archive banner) */
        public String rawUrl() {
            return BASE + "/web/" + timestamp + "id_/" + originalUrl;
        }

        /** @return URL a person can open to see the archived page */
        public String viewUrl() {
            return BASE + "/web/" + timestamp + "/" + originalUrl;
        }

        /** @return the capture time (UTC) */
        public Instant capturedAt() {
            return LocalDateTime.parse(timestamp, TS_FORMAT).toInstant(ZoneOffset.UTC);
        }
    }

    /** Thrown on HTTP 429; the caller should stop the whole run. */
    public static class RateLimitedException extends RuntimeException {
        public RateLimitedException(String message) {
            super(message);
        }
    }

    private final RestClient restClient;

    public WaybackClient(RestClient.Builder restClientBuilder) {
        log.debug("WaybackClient() | restClientBuilder={}", restClientBuilder.getClass().getSimpleName());
        this.restClient = restClientBuilder
                .defaultHeader("User-Agent", "AIHealthcare-Monitor/1.0")
                .build();
    }

    /**
     * Lists one successful (HTTP 200) snapshot per calendar month, oldest first.
     *
     * @param pageUrl  the live page URL
     * @param fromYear first year to include
     * @return snapshots ordered by time ascending (never null)
     * @throws RateLimitedException on HTTP 429
     */
    public List<Snapshot> listMonthlySnapshots(String pageUrl, int fromYear) {
        log.debug("listMonthlySnapshots() | pageUrl={}, fromYear={}", pageUrl, fromYear);
        URI uri = UriComponentsBuilder.fromUriString(BASE + "/cdx/search/cdx")
                .queryParam("url", pageUrl)
                .queryParam("output", "json")
                .queryParam("fl", "timestamp")
                .queryParam("collapse", "timestamp:6")
                .queryParam("filter", "statuscode:200")
                .queryParam("from", fromYear)
                .build().encode().toUri();

        String body = get(uri);
        List<Snapshot> result = new ArrayList<>();
        try {
            JsonNode root = MAPPER.readTree(body == null || body.isBlank() ? "[]" : body);
            // Row 0 is the header row ["timestamp"]; data rows follow.
            for (int i = 1; i < root.size(); i++) {
                result.add(new Snapshot(root.get(i).get(0).asText(), pageUrl));
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Unreadable Wayback index response for " + pageUrl, ex);
        }
        log.debug("listMonthlySnapshots() | return={} snapshots", result.size());
        return result;
    }

    /**
     * Fetches the raw archived page.
     *
     * @param snapshot the snapshot to fetch
     * @return the HTML (may be empty)
     * @throws RateLimitedException on HTTP 429
     */
    public String fetchRaw(Snapshot snapshot) {
        log.debug("fetchRaw() | snapshot={}", snapshot);
        String html = get(URI.create(snapshot.rawUrl()));
        String result = html == null ? "" : html;
        log.debug("fetchRaw() | return={} chars", result.length());
        return result;
    }

    private String get(URI uri) {
        try {
            return restClient.get().uri(uri).retrieve().body(String.class);
        } catch (HttpClientErrorException.TooManyRequests ex) {
            throw new RateLimitedException("Wayback Machine returned HTTP 429 for " + uri);
        }
    }
}
