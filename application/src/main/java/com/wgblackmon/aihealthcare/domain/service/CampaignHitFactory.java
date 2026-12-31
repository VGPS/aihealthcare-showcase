package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Turns the raw parts of an HTTP request into a {@link CampaignHit}, or into nothing.
 *
 * <p>Pure Java with no framework types, so the rules are unit-testable. A hit is produced only
 * when the request has a valid {@code utm_source}, comes from something that looks like a browser,
 * and targets a page rather than an asset or an admin, API or token path. Link-preview crawlers
 * (LinkedIn fetches a link once when it is posted) are rejected by user-agent markers so they are
 * not counted as visitors.
 *
 * <p>UTM values are lower-cased and must match {@code [a-z0-9][a-z0-9._-]*} within a length cap.
 * An invalid source rejects the whole hit; an invalid medium or campaign is stored as {@code null}.
 * The strict character set keeps a stranger from filling the table with arbitrary text.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public final class CampaignHitFactory {

    static final int PATH_MAX     = 200;
    static final int SOURCE_MAX   = 50;
    static final int MEDIUM_MAX   = 50;
    static final int CAMPAIGN_MAX = 100;

    private static final Pattern TOKEN = Pattern.compile("^[a-z0-9][a-z0-9._-]*$");

    private static final List<String> BOT_MARKERS = List.of(
            "bot", "crawl", "spider", "slurp", "curl", "wget", "python", "java/", "httpclient",
            "okhttp", "go-http", "headless", "preview", "facebookexternalhit", "whatsapp", "slack",
            "telegram", "discord", "monitor", "uptime", "scan", "embedly", "postman");

    private static final List<String> SKIPPED_PREFIXES = List.of(
            "/admin", "/api/", "/actuator", "/monitoring", "/d/", "/follow", "/login", "/error");

    private static final List<String> ASSET_SUFFIXES = List.of(
            ".css", ".js", ".png", ".jpg", ".jpeg", ".gif", ".svg", ".ico", ".webp", ".woff",
            ".woff2", ".map", ".txt", ".xml", ".json");

    private CampaignHitFactory() {
    }

    /**
     * Build a hit from request parts.
     *
     * @param path        request path without the query string
     * @param queryString raw query string or {@code null}
     * @param userAgent   the User-Agent header or {@code null}
     * @param now         the time to stamp on the hit
     * @return the hit, or empty when the request should not be counted
     */
    public static Optional<CampaignHit> fromRequest(String path, String queryString,
                                                    String userAgent, Instant now) {
        if (!isTrackablePath(path) || isBot(userAgent) || queryString == null || queryString.isBlank()) {
            return Optional.empty();
        }
        Map<String, String> params = parse(queryString);
        String source = clean(params.get("utm_source"), SOURCE_MAX);
        if (source == null) {
            return Optional.empty();
        }
        String medium   = clean(params.get("utm_medium"), MEDIUM_MAX);
        String campaign = clean(params.get("utm_campaign"), CAMPAIGN_MAX);
        String shortPath = path.length() > PATH_MAX ? path.substring(0, PATH_MAX) : path;
        return Optional.of(new CampaignHit(now, shortPath, source, medium, campaign));
    }

    /** True when the user agent is missing or looks like a bot, crawler or link-preview fetcher. */
    public static boolean isBot(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return true;
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        for (String marker : BOT_MARKERS) {
            if (ua.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    /** True for page paths worth counting; false for assets and admin, API or token paths. */
    public static boolean isTrackablePath(String path) {
        if (path == null || path.isBlank() || !path.startsWith("/")) {
            return false;
        }
        String lower = path.toLowerCase(Locale.ROOT);
        for (String prefix : SKIPPED_PREFIXES) {
            if (lower.startsWith(prefix)) {
                return false;
            }
        }
        for (String suffix : ASSET_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, String> parse(String queryString) {
        Map<String, String> result = new HashMap<>();
        for (String pair : queryString.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            try {
                String key   = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                result.putIfAbsent(key, value);
            } catch (IllegalArgumentException ignored) {
                // malformed percent escape: skip this pair
            }
        }
        return result;
    }

    private static String clean(String raw, int maxLength) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > maxLength || !TOKEN.matcher(value).matches()) {
            return null;
        }
        return value;
    }
}
