package com.wgblackmon.aihealthcare.infrastructure.ingestion.fda;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.StringReader;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Downloads and parses FDA's public "AI-Enabled Medical Devices" CSV for the FDA AI Device
 * Tracker (FDA-1).
 *
 * <p>The FDA list page offers the whole list as a CSV (header: Date of Final Decision,
 * Submission Number, Device, Company, Panel (Lead), Primary Product Code). Verified live
 * 2026-12-28: 1,709 rows, six columns each, no duplicate submission numbers, one field with an
 * embedded newline, which is why a real CSV parser is used instead of line splitting.
 *
 * <p>The CSV link is read from the page (the anchor labelled "Download a CSV File") so a new
 * FDA media ID does not break the pipeline; if the page cannot be read or has no such link, the
 * last known URL is used. The run fails loudly (so OPS-1 alerts) when the header row changes or
 * fewer than {@value #MIN_ROWS} rows come back, rather than silently storing an empty list.
 *
 * <p>Stand-alone: shares no code or data with the MD-1 {@code FdaAiDeviceListScraper}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class FdaAiDeviceCsvClient {

    static final String FDA_LIST_PAGE_URL =
            "https://www.fda.gov/medical-devices/software-medical-device-samd/"
            + "artificial-intelligence-enabled-medical-devices";
    static final String FALLBACK_CSV_URL = "https://www.fda.gov/media/178541/download?attachment";
    static final int MIN_ROWS = 1000;
    static final List<String> EXPECTED_HEADER = List.of(
            "Date of Final Decision", "Submission Number", "Device", "Company",
            "Panel (Lead)", "Primary Product Code");

    private static final String USER_AGENT = "AIHealthcare-Monitor/1.0";
    private static final Pattern MEDIA_DOWNLOAD = Pattern.compile("/media/\\d+/download");
    private static final DateTimeFormatter FDA_DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US);

    private final RestClient restClient;

    public FdaAiDeviceCsvClient(RestClient.Builder restClientBuilder) {
        log.debug("FdaAiDeviceCsvClient() | restClientBuilder={}", restClientBuilder);
        this.restClient = restClientBuilder.build();
        log.debug("FdaAiDeviceCsvClient() | return=void");
    }

    /**
     * Fetches the live CSV and parses it.
     *
     * @return one device per distinct submission number, stamped with the fetch time
     * @throws IllegalStateException if the header changed or too few rows were returned
     */
    public List<FdaAiDevice> fetchAll() {
        log.debug("fetchAll()");
        String csvUrl = resolveCsvUrl();
        String csv = restClient.get()
                .uri(csvUrl)
                .header("User-Agent", USER_AGENT)
                .retrieve()
                .body(String.class);
        List<FdaAiDevice> result = parse(csv == null ? "" : csv, Instant.now());
        log.info("fetchAll() | parsed {} devices from {}", result.size(), csvUrl);
        log.debug("fetchAll() | return={}", result.size());
        return result;
    }

    /** Finds the CSV link on the FDA page; falls back to the last known URL on any failure. */
    String resolveCsvUrl() {
        log.debug("resolveCsvUrl()");
        String url = FALLBACK_CSV_URL;
        try {
            String html = restClient.get()
                    .uri(FDA_LIST_PAGE_URL)
                    .header("User-Agent", USER_AGENT)
                    .retrieve()
                    .body(String.class);
            String found = findCsvLink(html == null ? "" : html);
            if (found != null) {
                url = found;
            } else {
                log.warn("resolveCsvUrl() | no CSV link found on FDA page, using fallback {}", FALLBACK_CSV_URL);
            }
        } catch (Exception e) {
            log.warn("resolveCsvUrl() | could not read FDA page ({}), using fallback {}", e.getMessage(), FALLBACK_CSV_URL);
        }
        log.debug("resolveCsvUrl() | return={}", url);
        return url;
    }

    /** Returns the href of the anchor labelled as a CSV download, or null. Package-private for tests. */
    String findCsvLink(String html) {
        log.debug("findCsvLink() | htmlLength={}", html.length());
        Document doc = Jsoup.parse(html, "https://www.fda.gov");
        for (Element link : doc.select("a[href]")) {
            String href = link.absUrl("href");
            if (MEDIA_DOWNLOAD.matcher(href).find() && link.text().toLowerCase(Locale.ROOT).contains("csv")) {
                log.debug("findCsvLink() | return={}", href);
                return href;
            }
        }
        log.debug("findCsvLink() | return=null");
        return null;
    }

    /**
     * Parses the CSV text. Package-private so tests can run it on a fixture with no HTTP.
     *
     * @throws IllegalStateException if the header differs from {@link #EXPECTED_HEADER} or fewer
     *                               than {@value #MIN_ROWS} devices result
     */
    List<FdaAiDevice> parse(String csv, Instant seenAt) {
        log.debug("parse() | csvLength={}, seenAt={}", csv.length(), seenAt);
        String text = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader().setSkipHeaderRecord(true).setTrim(true).build();
        Map<String, FdaAiDevice> byNumber = new LinkedHashMap<>();
        try (CSVParser parser = format.parse(new StringReader(text))) {
            List<String> header = parser.getHeaderNames().stream().map(String::trim).toList();
            if (!header.equals(EXPECTED_HEADER)) {
                throw new IllegalStateException("FDA AI device CSV header changed. Expected "
                        + EXPECTED_HEADER + " but got " + header);
            }
            for (CSVRecord row : parser) {
                String number = blankToNull(row.get(EXPECTED_HEADER.get(1)));
                if (number == null) {
                    log.warn("parse() | skipping row {} with blank submission number", row.getRecordNumber());
                    continue;
                }
                number = number.toUpperCase(Locale.ROOT);
                byNumber.putIfAbsent(number, new FdaAiDevice(
                        number,
                        blankToNull(row.get(EXPECTED_HEADER.get(2))),
                        blankToNull(row.get(EXPECTED_HEADER.get(3))),
                        parseDate(row.get(EXPECTED_HEADER.get(0)), number),
                        blankToNull(row.get(EXPECTED_HEADER.get(4))),
                        blankToNull(row.get(EXPECTED_HEADER.get(5))),
                        seenAt));
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("FDA AI device CSV could not be parsed: " + e.getMessage(), e);
        }
        if (byNumber.size() < MIN_ROWS) {
            throw new IllegalStateException("FDA AI device CSV yielded only " + byNumber.size()
                    + " devices (expected at least " + MIN_ROWS + ") — file may have changed");
        }
        List<FdaAiDevice> result = new ArrayList<>(byNumber.values());
        log.debug("parse() | return={}", result.size());
        return result;
    }

    private LocalDate parseDate(String raw, String submissionNumber) {
        String value = blankToNull(raw);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value, FDA_DATE);
        } catch (DateTimeParseException e) {
            log.warn("parseDate() | unreadable decision date '{}' for {}", value, submissionNumber);
            return null;
        }
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
