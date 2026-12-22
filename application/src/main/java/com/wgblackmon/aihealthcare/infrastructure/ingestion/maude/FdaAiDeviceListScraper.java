package com.wgblackmon.aihealthcare.infrastructure.ingestion.maude;

import com.wgblackmon.aihealthcare.domain.model.MaudeAiDeviceClearance;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scrapes FDA's public "AI-Enabled Medical Devices" list page into the
 * clearance-number allowlist used by the MD-1 MAUDE harvester.
 *
 * <p>Each table row on the page links its device's authorization number to an
 * {@code accessdata.fda.gov/scripts/cdrh/cfdocs/...} database entry. Verified
 * live 2026-12-19 (the page now redirects to a renamed permalink, which the
 * Boot-managed client follows): 1,709 links — 1,647 510(k)
 * ({@code cfPMN/pmn.cfm?ID=K######}), 40 De Novo ({@code cfpmn/denovo.cfm?id=DEN######},
 * note the lower-case {@code id}), and 22 PMA ({@code cfpma/pma.cfm?id=P######},
 * some with a supplement suffix such as {@code P980016S939}). The match is
 * therefore case-insensitive, and the number is upper-cased.
 *
 * <p>PMA supplement numbers are deliberately kept verbatim rather than reduced
 * to their base PMA: MAUDE's {@code pma_pmn_number} only ever carries the base
 * number, and a base PMA (e.g. an implantable defibrillator family) can span
 * hundreds of supplements of which FDA listed only one for an AI feature.
 * Stripping the suffix would sweep every adverse event for the whole device
 * family into the review queue; keeping it means supplement-scoped listings
 * simply never match — the precise, authoritative-or-nothing choice.
 *
 * <p>The device name is taken best-effort from the table cell immediately after
 * the link's cell. An empty extraction throws, so a silent page-structure change
 * surfaces as a failed run (OPS-1 alert) instead of a zero-row "success".
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-19
 * @updated 2026-12-22 — also extracts the manufacturer/applicant name (one more
 *          cell after the device-name cell) for company-discovery wiring
 */
@Slf4j
@Component
public class FdaAiDeviceListScraper {

    static final String FDA_AI_DEVICE_LIST_URL =
            "https://www.fda.gov/medical-devices/software-medical-device-samd/"
            + "artificial-intelligence-and-machine-learning-aiml-enabled-medical-devices";

    private static final String USER_AGENT = "AIHealthcare-Monitor/1.0";

    private static final Pattern CLEARANCE_LINK = Pattern.compile(
            "/cfdocs/[^?]*\\?id=(K\\d+|DEN\\d+|P\\d+(?:S\\d+)?)", Pattern.CASE_INSENSITIVE);

    private final RestClient restClient;

    public FdaAiDeviceListScraper(RestClient.Builder restClientBuilder) {
        log.debug("FdaAiDeviceListScraper() | restClientBuilder={}", restClientBuilder);
        this.restClient = restClientBuilder.build();
        log.debug("FdaAiDeviceListScraper() | return=void");
    }

    /**
     * Fetches the live FDA list page and extracts every clearance number on it.
     *
     * @return one entry per distinct clearance number, stamped with the scrape time
     * @throws IllegalStateException if the page yields no clearance numbers at all
     */
    public List<MaudeAiDeviceClearance> scrape() {
        log.debug("scrape()");
        String html = restClient.get()
                .uri(FDA_AI_DEVICE_LIST_URL)
                .header("User-Agent", USER_AGENT)
                .retrieve()
                .body(String.class);
        List<MaudeAiDeviceClearance> result = parse(html == null ? "" : html, Instant.now());
        if (result.isEmpty()) {
            throw new IllegalStateException("FDA AI-Enabled Medical Devices page yielded zero clearance numbers"
                    + " — page structure may have changed");
        }
        log.info("scrape() | extracted {} clearance numbers from FDA AI device list", result.size());
        log.debug("scrape() | return={}", result.size());
        return result;
    }

    /**
     * Extracts clearance numbers from the page HTML. Package-private so it can be
     * unit-tested against a fixture without any HTTP call.
     */
    List<MaudeAiDeviceClearance> parse(String html, Instant seenAt) {
        log.debug("parse() | htmlLength={}, seenAt={}", html.length(), seenAt);
        Document doc = Jsoup.parse(html);
        Map<String, MaudeAiDeviceClearance> byNumber = new LinkedHashMap<>();
        for (Element link : doc.select("a[href]")) {
            Matcher matcher = CLEARANCE_LINK.matcher(link.attr("href"));
            if (!matcher.find()) {
                continue;
            }
            String number = matcher.group(1).toUpperCase(Locale.ROOT);
            byNumber.putIfAbsent(number,
                    new MaudeAiDeviceClearance(number, deviceNameFor(link), companyNameFor(link), seenAt));
        }
        List<MaudeAiDeviceClearance> result = new ArrayList<>(byNumber.values());
        log.debug("parse() | return={}", result.size());
        return result;
    }

    private String deviceNameFor(Element link) {
        Element next = deviceCellFor(link);
        if (next == null) {
            return null;
        }
        String text = next.text().trim();
        return text.isEmpty() ? null : text;
    }

    /** Company/manufacturer cell is one more hop after the device-name cell. */
    private String companyNameFor(Element link) {
        Element deviceCell = deviceCellFor(link);
        if (deviceCell == null) {
            return null;
        }
        Element companyCell = deviceCell.nextElementSibling();
        if (companyCell == null) {
            return null;
        }
        String text = companyCell.text().trim();
        return text.isEmpty() ? null : text;
    }

    private Element deviceCellFor(Element link) {
        Element cell = link.closest("td");
        if (cell == null) {
            return null;
        }
        return cell.nextElementSibling();
    }
}
