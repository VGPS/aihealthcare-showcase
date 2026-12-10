package com.wgblackmon.aihealthcare.infrastructure.ingestion.web;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.port.outbound.ContentHashPort;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceConfig;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceConfig.FeedTier;
import com.wgblackmon.aihealthcare.infrastructure.ingestion.feed.FeedSourceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link WebPageHarvester}.
 *
 * <p>Uses a spy on the harvester to override {@code fetchPageHtml()} so
 * that tests never make real HTTP calls.  Verifies change-detection logic,
 * SHA-256 hashing, and content extraction.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-04-19
 * @updated 2026-05-20
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class WebPageHarvesterTest {

    @Mock
    private ContentHashPort contentHashPort;

    @Mock
    private RobotsTxtGate robotsTxtGate;

    private WebPageHarvester harvester;

    private static final FeedSourceConfig COMPETITOR_SOURCE = new FeedSourceConfig(
            1L, "Test Competitor", "Google Healthcare",
            "https://example.com/health",
            FeedTier.COMPETITOR, 0.7, 1, java.util.List.of(), true);

    @BeforeEach
    void setUp() {
        when(robotsTxtGate.isAllowed(anyString())).thenReturn(true);

        FeedSourceProperties properties = new FeedSourceProperties();
        FeedSourceProperties.FeedEntry entry = new FeedSourceProperties.FeedEntry();
        entry.setTopicId(1L);
        entry.setName("Test Competitor");
        entry.setTopic("Google Healthcare");
        entry.setUrl("https://example.com/health");
        entry.setTier(FeedTier.COMPETITOR);
        entry.setBaseWeight(0.7);
        entry.setMaxItems(1);
        entry.setKeywords(List.of());
        properties.setSources(List.of(entry));

        harvester = spy(new WebPageHarvester(properties, contentHashPort, robotsTxtGate));
    }

    @Test
    void harvestChangedPages_firstCheck_returnsArticle() {
        doReturn("<html><head><title>Health AI News</title></head>" +
                 "<body><main>Important health AI content here</main></body></html>")
                .when(harvester).fetchPageHtml("https://example.com/health");
        when(contentHashPort.getHash("https://example.com/health")).thenReturn(null);

        List<NewsArticle> result = harvester.harvestChangedPages();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).title()).isEqualTo("Health AI News");
        assertThat(result.get(0).sourceTier()).isEqualTo("COMPETITOR");
        assertThat(result.get(0).sourceWeight()).isEqualTo(0.7);
        verify(contentHashPort).saveHash(eq("https://example.com/health"), anyString());
    }

    @Test
    void harvestChangedPages_contentUnchanged_returnsEmpty() {
        String html = "<html><head><title>Health AI</title></head>" +
                      "<body><main>Same content</main></body></html>";
        doReturn(html).when(harvester).fetchPageHtml("https://example.com/health");

        String expectedHash = harvester.sha256("Same content");
        when(contentHashPort.getHash("https://example.com/health")).thenReturn(expectedHash);

        List<NewsArticle> result = harvester.harvestChangedPages();

        assertThat(result).isEmpty();
        verify(contentHashPort, never()).saveHash(anyString(), anyString());
    }

    @Test
    void harvestChangedPages_contentChanged_returnsArticle() {
        doReturn("<html><head><title>Updated Page</title></head>" +
                 "<body><main>New content after update</main></body></html>")
                .when(harvester).fetchPageHtml("https://example.com/health");
        when(contentHashPort.getHash("https://example.com/health")).thenReturn("old-hash-value");

        List<NewsArticle> result = harvester.harvestChangedPages();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).title()).isEqualTo("Updated Page");
        verify(contentHashPort).saveHash(eq("https://example.com/health"), anyString());
    }

    @Test
    void harvestChangedPages_fetchFails_returnsEmpty() {
        doReturn("").when(harvester).fetchPageHtml("https://example.com/health");
        when(contentHashPort.getHash("https://example.com/health")).thenReturn(null);

        List<NewsArticle> result = harvester.harvestChangedPages();

        // Empty page still produces an article on first check (hash is new)
        // But content will be empty string
        assertThat(result).hasSize(1);
        assertThat(result.get(0).bodyText()).isEmpty();
    }

    @Test
    void sha256_producesConsistentHash() {
        String hash1 = harvester.sha256("hello world");
        String hash2 = harvester.sha256("hello world");

        assertThat(hash1).isEqualTo(hash2);
        assertThat(hash1).hasSize(64);
    }

    @Test
    void sha256_differentInputs_produceDifferentHashes() {
        String hash1 = harvester.sha256("content version 1");
        String hash2 = harvester.sha256("content version 2");

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void extractMainContent_prefersMainElement() {
        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(
                "<html><body><nav>Nav stuff</nav><main>Main content here</main>" +
                "<footer>Footer</footer></body></html>");

        String content = harvester.extractMainContent(doc);

        assertThat(content).isEqualTo("Main content here");
    }

    @Test
    void extractMainContent_fallsBackToBody() {
        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(
                "<html><body><div>All body content</div></body></html>");

        String content = harvester.extractMainContent(doc);

        assertThat(content).isEqualTo("All body content");
    }

    @Test
    @DisplayName("extractMainContent() strips nav/header/footer chrome when falling back to body, "
            + "so volatile markup there does not produce false hash changes")
    void extractMainContent_fallbackToBody_stripsVolatileChrome() {
        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(
                "<html><body>"
                + "<nav>Nav links change per deploy</nav>"
                + "<header>Header with a rotating banner</header>"
                + "<div>Stable article content</div>"
                + "<aside class=\"related-posts\">Randomly ordered related posts</aside>"
                + "<footer>Footer with a dynamic year</footer>"
                + "</body></html>");

        String content = harvester.extractMainContent(doc);

        assertThat(content).isEqualTo("Stable article content");
    }

    @Test
    void harvestChangedPages_articleUrl_containsSnapshotFragment() {
        doReturn("<html><head><title>Page</title></head>" +
                 "<body><main>Content</main></body></html>")
                .when(harvester).fetchPageHtml("https://example.com/health");
        when(contentHashPort.getHash("https://example.com/health")).thenReturn(null);

        List<NewsArticle> result = harvester.harvestChangedPages();

        assertThat(result.get(0).url().toString()).startsWith("https://example.com/health#snapshot-");
    }

    @Test
    void harvestChangedPages_keywordMatch_returnsArticle() {
        FeedSourceProperties props = new FeedSourceProperties();
        FeedSourceProperties.FeedEntry entry = new FeedSourceProperties.FeedEntry();
        entry.setTopicId(1L);
        entry.setName("Filtered Source");
        entry.setTopic("Anthropic Healthcare");
        entry.setUrl("https://example.com/anthropic");
        entry.setTier(FeedTier.COMPETITOR);
        entry.setBaseWeight(0.7);
        entry.setMaxItems(5);
        entry.setKeywords(List.of("healthcare"));
        props.setSources(List.of(entry));

        WebPageHarvester filteredHarvester = spy(new WebPageHarvester(props, contentHashPort, robotsTxtGate));
        doReturn("<html><head><title>Anthropic in Healthcare</title></head>" +
                 "<body><main>New healthcare AI content from Anthropic</main></body></html>")
                .when(filteredHarvester).fetchPageHtml("https://example.com/anthropic");
        when(contentHashPort.getHash("https://example.com/anthropic")).thenReturn(null);

        List<NewsArticle> result = filteredHarvester.harvestChangedPages();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).topic()).isEqualTo("Anthropic Healthcare");
        verify(contentHashPort).saveHash(eq("https://example.com/anthropic"), anyString());
    }

    @Test
    void harvestChangedPages_keywordMismatch_returnsEmptyButSavesHash() {
        FeedSourceProperties props = new FeedSourceProperties();
        FeedSourceProperties.FeedEntry entry = new FeedSourceProperties.FeedEntry();
        entry.setTopicId(1L);
        entry.setName("Filtered Source");
        entry.setTopic("Anthropic Healthcare");
        entry.setUrl("https://example.com/anthropic");
        entry.setTier(FeedTier.COMPETITOR);
        entry.setBaseWeight(0.7);
        entry.setMaxItems(5);
        entry.setKeywords(List.of("healthcare"));
        props.setSources(List.of(entry));

        WebPageHarvester filteredHarvester = spy(new WebPageHarvester(props, contentHashPort, robotsTxtGate));
        doReturn("<html><head><title>Anthropic Safety Research</title></head>" +
                 "<body><main>New safety policy announcement with no medical content</main></body></html>")
                .when(filteredHarvester).fetchPageHtml("https://example.com/anthropic");
        when(contentHashPort.getHash("https://example.com/anthropic")).thenReturn(null);

        List<NewsArticle> result = filteredHarvester.harvestChangedPages();

        assertThat(result).isEmpty();
        // Hash must still be saved to avoid re-triggering on unchanged content next cycle
        verify(contentHashPort).saveHash(eq("https://example.com/anthropic"), anyString());
    }

    @Test
    void harvestChangedPages_robotsBlocked_skipsPage() {
        when(robotsTxtGate.isAllowed("https://example.com/health")).thenReturn(false);

        List<NewsArticle> result = harvester.harvestChangedPages();

        assertThat(result).isEmpty();
        verify(harvester, never()).fetchPageHtml(anyString());
    }

    @Test
    void harvestChangedPages_bodyTextTruncatedTo500Chars() {
        String longContent = "First sentence about healthcare AI. " + "X".repeat(1000);
        doReturn("<html><head><title>Long Page</title></head>" +
                 "<body><main>" + longContent + "</main></body></html>")
                .when(harvester).fetchPageHtml("https://example.com/health");
        when(contentHashPort.getHash("https://example.com/health")).thenReturn(null);

        List<NewsArticle> result = harvester.harvestChangedPages();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).bodyText().length())
                .isLessThanOrEqualTo(WebPageHarvester.MAX_BODY_LENGTH);
    }
}
