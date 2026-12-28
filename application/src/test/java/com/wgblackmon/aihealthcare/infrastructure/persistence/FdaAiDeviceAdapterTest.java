package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link FdaAiDeviceAdapter} (FDA-1).
 *
 * <p>Verifies upsert by submission number, that nothing is ever removed, and the
 * case-insensitive lookup. Uses run-unique submission numbers and asserts only on its own
 * rows, because {@code @DataJpaTest} here runs against the shared Postgres test database.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@DataJpaTest
class FdaAiDeviceAdapterTest {

    @Autowired
    private FdaAiDeviceRepository repository;

    private FdaAiDeviceAdapter adapter;
    private String prefix;

    @BeforeEach
    void setUp() {
        adapter = new FdaAiDeviceAdapter(repository);
        // submission_number is varchar(30): keep the unique prefix short.
        prefix = "T" + Integer.toHexString(UUID.randomUUID().hashCode()).toUpperCase();
    }

    @Test
    void savesAndReadsBackEveryField() {
        Instant seen = Instant.parse("2026-12-28T06:30:00Z");
        adapter.saveAll(List.of(new FdaAiDevice(prefix + "K1", "Dev One", "Acme, Inc.",
                LocalDate.of(2026, 9, 30), "Cardiovascular", "QYE", seen)));

        FdaAiDevice found = adapter.findBySubmissionNumber(prefix + "K1").orElseThrow();

        assertThat(found.deviceName()).isEqualTo("Dev One");
        assertThat(found.companyName()).isEqualTo("Acme, Inc.");
        assertThat(found.decisionDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(found.panel()).isEqualTo("Cardiovascular");
        assertThat(found.productCode()).isEqualTo("QYE");
        assertThat(found.lastSeenOnFdaList()).isEqualTo(seen);
    }

    @Test
    void reSavingTheSameNumberUpdatesInsteadOfDuplicating() {
        String number = prefix + "K2";
        adapter.saveAll(List.of(new FdaAiDevice(number, "Old", "Old Co", null, "A", "AAA",
                Instant.parse("2026-12-01T00:00:00Z"))));
        adapter.saveAll(List.of(new FdaAiDevice(number, "New", "New Co", LocalDate.of(2026, 1, 2), "B", "BBB",
                Instant.parse("2026-12-28T00:00:00Z"))));

        List<FdaAiDevice> mine = adapter.findAll().stream()
                .filter(d -> d.submissionNumber().equals(number)).toList();

        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).deviceName()).isEqualTo("New");
        assertThat(mine.get(0).panel()).isEqualTo("B");
    }

    @Test
    void aNumberMissingFromALaterSaveIsKept() {
        String kept = prefix + "K3";
        adapter.saveAll(List.of(new FdaAiDevice(kept, "Dev", "Co", null, null, null,
                Instant.parse("2026-12-01T00:00:00Z"))));
        adapter.saveAll(List.of(new FdaAiDevice(prefix + "K4", "Other", "Co", null, null, null,
                Instant.parse("2026-12-28T00:00:00Z"))));

        assertThat(adapter.findBySubmissionNumber(kept)).isPresent();
    }

    @Test
    void lookupIsCaseInsensitiveAndNullSafe() {
        adapter.saveAll(List.of(new FdaAiDevice(prefix + "DEN5", "Dev", "Co", null, null, null,
                Instant.parse("2026-12-28T00:00:00Z"))));

        assertThat(adapter.findBySubmissionNumber((prefix + "den5").toLowerCase())).isPresent();
        assertThat(adapter.findBySubmissionNumber(null)).isEmpty();
        assertThat(adapter.findBySubmissionNumber("NOPE-" + prefix)).isEmpty();
    }
}
