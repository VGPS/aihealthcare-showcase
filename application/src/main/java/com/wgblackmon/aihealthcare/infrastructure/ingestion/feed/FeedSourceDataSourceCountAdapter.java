package com.wgblackmon.aihealthcare.infrastructure.ingestion.feed;

import com.wgblackmon.aihealthcare.domain.port.outbound.DataSourceCountPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * JPA-free adapter implementing {@link DataSourceCountPort} from pipeline
 * configuration rather than a hardcoded total.
 *
 * <p>The count has two parts:
 * <ul>
 *   <li>Every entry configured under {@code aihealthcare.feeds.sources} in
 *       {@code application.yml} — this single list already covers RSS/Atom
 *       feeds (ACADEMIC/REGULATORY/INDUSTRY/LEGAL/RESEARCH tiers) and
 *       {@code COMPETITOR}-tier web pages scraped by {@link
 *       com.wgblackmon.aihealthcare.infrastructure.ingestion.web.WebPageHarvester},
 *       since both share {@link FeedSourceProperties}.</li>
 *   <li>{@link #API_PIPELINE_SOURCES} — the fixed, small set of non-feed
 *       external APIs the scheduled pipelines call directly (HuggingFace,
 *       Perplexity, the FDA/CMS regulatory APIs, and Alpaca market data).
 *       Unlike the feed list this isn't config-bound, since each is a
 *       distinct adapter class rather than a data row — kept here as one
 *       named, documented list so it can't silently drift the way the old
 *       hardcoded "57+ data sources" marketing copy did. Update it when a
 *       pipeline gains or drops an external API integration; see
 *       {@code docs/architecture.md}'s "Article Ingestion Pattern" and
 *       "Research Pipeline" sections for the canonical list.</li>
 * </ul>
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
@Slf4j
@Component
public class FeedSourceDataSourceCountAdapter implements DataSourceCountPort {

    /** Non-feed external APIs called directly by scheduled pipeline processing. */
    static final List<String> API_PIPELINE_SOURCES = List.of(
            "HuggingFace Model API",
            "Perplexity Sonar API",
            "openFDA API",
            "CMS Federal Register API",
            "Alpaca Markets API"
    );

    private final FeedSourceProperties feedSourceProperties;

    public FeedSourceDataSourceCountAdapter(FeedSourceProperties feedSourceProperties) {
        log.debug("FeedSourceDataSourceCountAdapter() | feedSourceProperties={}",
                feedSourceProperties.getClass().getSimpleName());
        this.feedSourceProperties = feedSourceProperties;
    }

    @Override
    public int countDataSources() {
        log.debug("countDataSources() |");
        int result = feedSourceProperties.getSources().size() + API_PIPELINE_SOURCES.size();
        log.debug("countDataSources() | return={}", result);
        return result;
    }
}
