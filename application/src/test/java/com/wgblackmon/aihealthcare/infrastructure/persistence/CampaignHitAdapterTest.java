package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;
import com.wgblackmon.aihealthcare.domain.model.CampaignHitCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link CampaignHitAdapter}.
 *
 * <p>Checks that rows round-trip, that counts are grouped by UTC day, path, source and campaign,
 * that nullable medium and campaign survive, and that rows older than {@code since} are excluded.
 * Assertions use a unique source label per test because the shared Postgres test database may
 * hold rows from other tests.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@DataJpaTest
class CampaignHitAdapterTest {

    @Autowired
    private CampaignHitRepository repository;

    private CampaignHitAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new CampaignHitAdapter(repository);
    }

    private List<CampaignHitCount> forSource(Instant since, String source) {
        return adapter.countsSince(since).stream().filter(c -> c.source().equals(source)).toList();
    }

    @Test
    void save_thenCounts_groupsByDayPathSourceAndCampaign() {
        String src = "t-group";
        Instant d1 = Instant.parse("2026-12-30T08:00:00Z");
        Instant d1b = Instant.parse("2026-12-30T23:59:00Z");
        Instant d2 = Instant.parse("2026-12-31T01:00:00Z");
        adapter.save(new CampaignHit(d1, "/liability", src, "post", "a"));
        adapter.save(new CampaignHit(d1b, "/liability", src, "post", "a"));
        adapter.save(new CampaignHit(d2, "/liability", src, "post", "a"));
        adapter.save(new CampaignHit(d2, "/", src, null, null));

        List<CampaignHitCount> counts = forSource(Instant.parse("2026-12-30T00:00:00Z"), src);

        assertThat(counts).hasSize(3);
        assertThat(counts).contains(
                new CampaignHitCount(LocalDate.of(2026, 12, 30), "/liability", src, "a", 2),
                new CampaignHitCount(LocalDate.of(2026, 12, 31), "/liability", src, "a", 1),
                new CampaignHitCount(LocalDate.of(2026, 12, 31), "/", src, null, 1));
    }

    @Test
    void countsSince_excludesOlderRows() {
        String src = "t-since";
        adapter.save(new CampaignHit(Instant.parse("2026-12-01T10:00:00Z"), "/old", src, null, null));
        adapter.save(new CampaignHit(Instant.parse("2026-12-31T10:00:00Z"), "/new", src, null, null));

        List<CampaignHitCount> counts = forSource(Instant.parse("2026-12-20T00:00:00Z"), src);

        assertThat(counts).extracting(CampaignHitCount::path).containsExactly("/new");
    }

    @Test
    void save_storesNullableMediumAndCampaign() {
        String src = "t-null";
        adapter.save(new CampaignHit(Instant.parse("2026-12-31T10:00:00Z"), "/x", src, null, null));

        assertThat(repository.findByOccurredAtGreaterThanEqual(Instant.parse("2026-12-31T00:00:00Z")))
                .filteredOn(e -> src.equals(e.getSource()))
                .singleElement()
                .satisfies(e -> {
                    assertThat(e.getMedium()).isNull();
                    assertThat(e.getCampaign()).isNull();
                });
    }
}
