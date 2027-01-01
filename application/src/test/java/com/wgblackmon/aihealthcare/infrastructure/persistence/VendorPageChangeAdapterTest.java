package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link VendorPageChangeAdapter}.
 *
 * <p>Verifies that added and removed lines round-trip through the newline-joined TEXT columns
 * and that {@code findRecent} returns newest first. Assertions use only rows created in each
 * test, because the shared Postgres test database may hold rows from other tests.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@DataJpaTest
class VendorPageChangeAdapterTest {

    @Autowired
    private VendorPageChangeRepository repository;

    private VendorPageChangeAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new VendorPageChangeAdapter(repository);
    }

    private VendorPageChange change(String id, Instant detectedAt, List<String> added, List<String> removed) {
        return new VendorPageChange(id, "https://example.com/" + id, "Test Vendor", "Title " + id,
                detectedAt, added, removed, added.size(), removed.size(), "a".repeat(64), "b".repeat(64));
    }

    @Test
    void saveThenFindRecent_roundTripsLines() {
        String id = UUID.randomUUID().toString();
        adapter.save(change(id, Instant.now(), List.of("new line", "another"), List.of("old line")));

        VendorPageChange found = adapter.findRecent(500).stream()
                .filter(c -> c.changeId().equals(id)).findFirst().orElseThrow();

        assertThat(found.addedLines()).containsExactly("new line", "another");
        assertThat(found.removedLines()).containsExactly("old line");
        assertThat(found.addedCount()).isEqualTo(2);
        assertThat(found.vendorName()).isEqualTo("Test Vendor");
    }

    @Test
    void emptyLineLists_roundTripAsEmpty() {
        String id = UUID.randomUUID().toString();
        adapter.save(change(id, Instant.now(), List.of(), List.of()));

        VendorPageChange found = adapter.findRecent(500).stream()
                .filter(c -> c.changeId().equals(id)).findFirst().orElseThrow();

        assertThat(found.addedLines()).isEmpty();
        assertThat(found.removedLines()).isEmpty();
    }

    @Test
    void findRecent_ordersNewestFirst() {
        String older = UUID.randomUUID().toString();
        String newer = UUID.randomUUID().toString();
        Instant base = Instant.parse("2099-01-01T00:00:00Z");
        adapter.save(change(older, base, List.of("a"), List.of()));
        adapter.save(change(newer, base.plusSeconds(60), List.of("b"), List.of()));

        List<String> ids = adapter.findRecent(2).stream().map(VendorPageChange::changeId).toList();

        assertThat(ids).containsExactly(newer, older);
    }

    @Test
    void archiveChange_roundTripsSourceAndArchiveUrl_andExistsByArchiveUrl() {
        String id = UUID.randomUUID().toString();
        String archive = "https://web.archive.org/web/20240215000000/https://example.com/" + id;
        adapter.save(new VendorPageChange(id, "https://example.com/" + id, "Test Vendor", "T",
                Instant.now(), List.of("a"), List.of(), 1, 0, "a".repeat(64), "b".repeat(64),
                com.wgblackmon.aihealthcare.domain.model.PageChangeSource.ARCHIVE, archive));

        VendorPageChange found = adapter.findRecent(500).stream()
                .filter(c -> c.changeId().equals(id)).findFirst().orElseThrow();

        assertThat(found.isArchive()).isTrue();
        assertThat(found.archiveUrl()).isEqualTo(archive);
        assertThat(adapter.existsByArchiveUrl(archive)).isTrue();
        assertThat(adapter.existsByArchiveUrl(archive + "-other")).isFalse();
        assertThat(adapter.existsByArchiveUrl(null)).isFalse();
    }

    @Test
    void liveChange_defaultsToLiveWithNoArchiveUrl() {
        String id = UUID.randomUUID().toString();
        adapter.save(change(id, Instant.now(), List.of("a"), List.of()));

        VendorPageChange found = adapter.findRecent(500).stream()
                .filter(c -> c.changeId().equals(id)).findFirst().orElseThrow();

        assertThat(found.isArchive()).isFalse();
        assertThat(found.archiveUrl()).isNull();
    }

    @Test
    void findRecent_zeroLimit_returnsEmpty() {
        assertThat(adapter.findRecent(0)).isEmpty();
    }
}
