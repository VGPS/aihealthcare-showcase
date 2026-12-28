package com.wgblackmon.aihealthcare.infrastructure.ingestion.fda;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Looks up the FDA's public 510(k) records for a set of K numbers through the free openFDA
 * {@code device/510k} endpoint (FDA-1).
 *
 * <p>K numbers are queried in batches of {@value #BATCH_SIZE}. openFDA answers HTTP 404 when
 * nothing in a batch matches, which is treated as "no records" rather than a failure. Any other
 * HTTP or parse error propagates so the scheduler can report it. Only fields the tracker shows
 * are kept: contact names and street addresses are deliberately never read.
 *
 * <p>openFDA data is public domain (CC0). The FDA states the data is unvalidated, which the
 * public page repeats.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class OpenFda510kClient {

    static final String BASE_URL = "https://api.fda.gov/device/510k.json";
    static final int BATCH_SIZE = 100;
    private static final String USER_AGENT = "AIHealthcare-Monitor/1.0";

    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OpenFda510kClient(RestClient.Builder restClientBuilder) {
        log.debug("OpenFda510kClient() | restClientBuilder={}", restClientBuilder);
        this.restClient = restClientBuilder.build();
        log.debug("OpenFda510kClient() | return=void");
    }

    /**
     * Fetches the 510(k) record for each K number that openFDA knows.
     *
     * @return one record per K number found; numbers openFDA does not return are simply absent
     */
    public List<Fda510kDetail> fetch(Collection<String> kNumbers) {
        log.debug("fetch() | count={}", kNumbers.size());
        List<String> numbers = new ArrayList<>(kNumbers);
        List<Fda510kDetail> result = new ArrayList<>();
        Instant fetchedAt = Instant.now();
        for (int from = 0; from < numbers.size(); from += BATCH_SIZE) {
            List<String> batch = numbers.subList(from, Math.min(from + BATCH_SIZE, numbers.size()));
            result.addAll(fetchBatch(batch, fetchedAt));
        }
        log.info("fetch() | requested={}, found={}", numbers.size(), result.size());
        log.debug("fetch() | return={}", result.size());
        return result;
    }

    private List<Fda510kDetail> fetchBatch(List<String> batch, Instant fetchedAt) {
        log.debug("fetchBatch() | size={}", batch.size());
        String search = "k_number:(" + batch.stream().map(k -> "\"" + k + "\"").collect(Collectors.joining(" OR ")) + ")";
        String body;
        try {
            body = restClient.get()
                    .uri(BASE_URL + "?search={s}&limit={l}", search, BATCH_SIZE)
                    .header("User-Agent", USER_AGENT)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException.NotFound e) {
            log.debug("fetchBatch() | return=0 (openFDA 404: no matches)");
            return List.of();
        }
        List<Fda510kDetail> parsed = parse(body, fetchedAt);
        log.debug("fetchBatch() | return={}", parsed.size());
        return parsed;
    }

    /** Parses an openFDA 510(k) response body; rows without a K number are skipped. */
    List<Fda510kDetail> parse(String body, Instant fetchedAt) {
        log.debug("parse() | bodyLength={}", body == null ? 0 : body.length());
        List<Fda510kDetail> out = new ArrayList<>();
        try {
            JsonNode results = objectMapper.readTree(body == null ? "{}" : body).path("results");
            for (JsonNode r : results) {
                String k = text(r, "k_number");
                if (k == null) {
                    continue;
                }
                out.add(new Fda510kDetail(
                        k.toUpperCase(java.util.Locale.ROOT),
                        text(r, "applicant"), text(r, "city"), text(r, "state"), text(r, "country_code"),
                        date(r, "date_received"), date(r, "decision_date"),
                        text(r, "decision_code"), text(r, "decision_description"), text(r, "clearance_type"),
                        "Y".equalsIgnoreCase(text(r, "third_party_flag")),
                        text(r, "statement_or_summary"), fetchedAt));
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("openFDA 510(k) response was not valid JSON: " + e.getMessage(), e);
        }
        log.debug("parse() | return={}", out.size());
        return out;
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        if (v.isMissingNode() || v.isNull()) {
            return null;
        }
        String s = v.asText().trim();
        return s.isEmpty() ? null : s;
    }

    private static LocalDate date(JsonNode node, String field) {
        String s = text(node, field);
        if (s == null) {
            return null;
        }
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
