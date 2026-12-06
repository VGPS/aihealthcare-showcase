package com.wgblackmon.aihealthcare.infrastructure.ingestion.feed;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FeedSourceDataSourceCountAdapter} verifying the count
 * is derived live from {@link FeedSourceProperties} plus the fixed API list,
 * never a hardcoded total.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-06
 * @updated 2026-12-06
 */
class FeedSourceDataSourceCountAdapterTest {

    @Test
    void countDataSources_addsConfiguredFeedCountToApiSourceCount() {
        FeedSourceProperties properties = new FeedSourceProperties();
        properties.setSources(threeFeedEntries());

        FeedSourceDataSourceCountAdapter adapter = new FeedSourceDataSourceCountAdapter(properties);

        int result = adapter.countDataSources();

        int expected = 3 + FeedSourceDataSourceCountAdapter.API_PIPELINE_SOURCES.size();
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void countDataSources_reflectsZeroConfiguredFeedsPlusApiSources() {
        FeedSourceProperties properties = new FeedSourceProperties();
        properties.setSources(List.of());

        FeedSourceDataSourceCountAdapter adapter = new FeedSourceDataSourceCountAdapter(properties);

        int result = adapter.countDataSources();

        assertThat(result).isEqualTo(FeedSourceDataSourceCountAdapter.API_PIPELINE_SOURCES.size());
    }

    private List<FeedSourceProperties.FeedEntry> threeFeedEntries() {
        List<FeedSourceProperties.FeedEntry> entries = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            FeedSourceProperties.FeedEntry entry = new FeedSourceProperties.FeedEntry();
            entry.setName("Feed " + i);
            entry.setUrl("https://example.com/feed" + i);
            entries.add(entry);
        }
        return entries;
    }
}
