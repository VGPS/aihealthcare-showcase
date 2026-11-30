package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.ReliabilityTier;
import com.wgblackmon.aihealthcare.domain.model.RoiSource;
import com.wgblackmon.aihealthcare.domain.model.RoiSourceType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JPA round-trip tests for {@link RoiSourceAdapter}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
@DataJpaTest
@Import(RoiSourceAdapter.class)
class RoiSourceAdapterTest {

    @Autowired
    private RoiSourceAdapter adapter;

    @Test
    void saveAndFindById_roundTrips() {
        RoiSource source = new RoiSource("T01", "Test Survey", "https://test.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", 9, null, null);
        adapter.save(source);

        Optional<RoiSource> found = adapter.findById("T01");
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo("Test Survey");
        assertThat(found.get().sourceType()).isEqualTo(RoiSourceType.SURVEY);
        assertThat(found.get().reliabilityTier()).isEqualTo(ReliabilityTier.TIER_3);
        assertThat(found.get().cadence()).isEqualTo("annual");
        assertThat(found.get().expectedPublishMonth()).isEqualTo(9);
    }

    @Test
    void findAll_returnsSortedByTierThenName() {
        adapter.save(new RoiSource("Z01", "Zebra Vendor", "https://z.com",
                RoiSourceType.VENDOR, ReliabilityTier.TIER_5, "irregular", null, null, null));
        adapter.save(new RoiSource("A01", "Alpha Trial", "https://a.com",
                RoiSourceType.PEER_REVIEWED, ReliabilityTier.TIER_1, "irregular", null, null, null));
        adapter.save(new RoiSource("B01", "Beta Survey", "https://b.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", null, null, null));

        List<RoiSource> all = adapter.findAll();
        assertThat(all).hasSizeGreaterThanOrEqualTo(3);
        // Tier 1 sources appear before Tier 3, which appear before Tier 5
        int idxA = -1, idxB = -1, idxZ = -1;
        for (int i = 0; i < all.size(); i++) {
            if ("A01".equals(all.get(i).id())) idxA = i;
            if ("B01".equals(all.get(i).id())) idxB = i;
            if ("Z01".equals(all.get(i).id())) idxZ = i;
        }
        assertThat(idxA).isGreaterThanOrEqualTo(0);
        assertThat(idxB).isGreaterThan(idxA);
        assertThat(idxZ).isGreaterThan(idxB);
    }

    @Test
    void findByReliabilityTier_filtersCorrectly() {
        adapter.save(new RoiSource("T1A", "Tier1A", "https://a.com",
                RoiSourceType.PEER_REVIEWED, ReliabilityTier.TIER_1, "irregular", null, null, null));
        adapter.save(new RoiSource("T3A", "Tier3A", "https://b.com",
                RoiSourceType.SURVEY, ReliabilityTier.TIER_3, "annual", null, null, null));

        List<RoiSource> tier1 = adapter.findByReliabilityTier(1);
        assertThat(tier1).extracting(RoiSource::id).contains("T1A");
        assertThat(tier1).extracting(RoiSource::id).doesNotContain("T3A");
    }

    @Test
    void deleteById_removesRecord() {
        adapter.save(new RoiSource("DEL", "ToDelete", "https://del.com",
                RoiSourceType.JOURNALISM, ReliabilityTier.TIER_4, "daily", null, null, null));
        assertThat(adapter.findById("DEL")).isPresent();

        adapter.deleteById("DEL");
        assertThat(adapter.findById("DEL")).isEmpty();
    }

    @Test
    void nullableFields_persistAndRetrieveAsNull() {
        RoiSource source = new RoiSource("N01", "Minimal", "https://min.com",
                RoiSourceType.GOVERNMENT, ReliabilityTier.TIER_2, "quarterly",
                null, null, null);
        adapter.save(source);

        RoiSource found = adapter.findById("N01").orElseThrow();
        assertThat(found.expectedPublishMonth()).isNull();
        assertThat(found.lastCheckedAt()).isNull();
        assertThat(found.lastSeenVersion()).isNull();
    }

    @Test
    void lastCheckedAt_persistsInstant() {
        Instant checked = Instant.parse("2026-11-30T08:00:00Z");
        adapter.save(new RoiSource("IC", "Instant Check", "https://ic.com",
                RoiSourceType.VC_RESEARCH, ReliabilityTier.TIER_3, "annual",
                null, checked, "v2.1"));

        RoiSource found = adapter.findById("IC").orElseThrow();
        assertThat(found.lastCheckedAt()).isEqualTo(checked);
        assertThat(found.lastSeenVersion()).isEqualTo("v2.1");
    }
}
