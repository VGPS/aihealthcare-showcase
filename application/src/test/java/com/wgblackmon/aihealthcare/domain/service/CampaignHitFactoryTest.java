package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CampaignHitFactory}.
 *
 * <p>Covers the accept path (valid tag, browser user agent, page path), UTM value cleaning,
 * and every reject reason: no tag, bad characters, bot or preview user agents, and
 * asset, admin or API paths.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
class CampaignHitFactoryTest {

    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final String BROWSER =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0 Safari/537.36";

    private Optional<CampaignHit> hit(String path, String query, String ua) {
        return CampaignHitFactory.fromRequest(path, query, ua, NOW);
    }

    @Test
    void validTaggedBrowserRequest_isRecorded() {
        CampaignHit h = hit("/liability",
                "utm_source=linkedin&utm_medium=post&utm_campaign=2026-12-31-safety", BROWSER).orElseThrow();

        assertThat(h.path()).isEqualTo("/liability");
        assertThat(h.source()).isEqualTo("linkedin");
        assertThat(h.medium()).isEqualTo("post");
        assertThat(h.campaign()).isEqualTo("2026-12-31-safety");
        assertThat(h.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void valuesAreLowerCasedAndTrimmed() {
        CampaignHit h = hit("/", "utm_source=LinkedIn&utm_campaign=About", BROWSER).orElseThrow();

        assertThat(h.source()).isEqualTo("linkedin");
        assertThat(h.campaign()).isEqualTo("about");
        assertThat(h.medium()).isNull();
    }

    @Test
    void missingSource_isRejected() {
        assertThat(hit("/", "utm_medium=post", BROWSER)).isEmpty();
        assertThat(hit("/", null, BROWSER)).isEmpty();
        assertThat(hit("/", "", BROWSER)).isEmpty();
    }

    @Test
    void sourceWithIllegalCharacters_isRejected() {
        assertThat(hit("/", "utm_source=%3Cscript%3E", BROWSER)).isEmpty();
        assertThat(hit("/", "utm_source=a%20b", BROWSER)).isEmpty();
        assertThat(hit("/", "utm_source=-bad", BROWSER)).isEmpty();
    }

    @Test
    void overLongSource_isRejected() {
        assertThat(hit("/", "utm_source=" + "a".repeat(51), BROWSER)).isEmpty();
    }

    @Test
    void invalidMediumOrCampaign_isStoredAsNullButHitStays() {
        CampaignHit h = hit("/", "utm_source=linkedin&utm_medium=a%20b&utm_campaign=" + "x".repeat(101), BROWSER)
                .orElseThrow();

        assertThat(h.medium()).isNull();
        assertThat(h.campaign()).isNull();
    }

    @Test
    void malformedPercentEscape_doesNotThrow() {
        assertThat(hit("/", "utm_source=%zz", BROWSER)).isEmpty();
        assertThat(hit("/", "x=%zz&utm_source=linkedin", BROWSER)).isPresent();
    }

    @Test
    void firstDuplicateParameterWins() {
        CampaignHit h = hit("/", "utm_source=linkedin&utm_source=other", BROWSER).orElseThrow();
        assertThat(h.source()).isEqualTo("linkedin");
    }

    @Test
    void botAndPreviewUserAgents_areRejected() {
        String[] agents = {
                null, "", "LinkedInBot/1.0 (compatible; Mozilla/5.0)", "curl/8.4.0",
                "python-requests/2.31", "Mozilla/5.0 (compatible; Googlebot/2.1)",
                "Slackbot-LinkExpanding 1.0", "facebookexternalhit/1.1", "Mozilla/5.0 HeadlessChrome/120"};
        for (String ua : agents) {
            assertThat(hit("/", "utm_source=linkedin", ua)).as("ua=%s", ua).isEmpty();
        }
    }

    @Test
    void assetAdminApiAndTokenPaths_areRejected() {
        String[] paths = {"/css/site.css", "/js/app.js", "/favicon.ico", "/robots.txt",
                "/sitemap-pages.xml", "/admin/users", "/api/v1/articles", "/d/abc", "/login", "/follow/confirm"};
        for (String path : paths) {
            assertThat(hit(path, "utm_source=linkedin", BROWSER)).as("path=%s", path).isEmpty();
        }
    }

    @Test
    void relativeOrBlankPath_isRejected() {
        assertThat(hit(null, "utm_source=linkedin", BROWSER)).isEmpty();
        assertThat(hit("liability", "utm_source=linkedin", BROWSER)).isEmpty();
    }

    @Test
    void overLongPath_isTruncated() {
        CampaignHit h = hit("/" + "a".repeat(300), "utm_source=linkedin", BROWSER).orElseThrow();
        assertThat(h.path()).hasSize(200);
    }
}
