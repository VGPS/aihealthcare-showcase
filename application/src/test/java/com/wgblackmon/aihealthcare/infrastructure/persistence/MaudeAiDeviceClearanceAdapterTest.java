package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.MaudeAiDeviceClearance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link MaudeAiDeviceClearanceAdapter}.
 *
 * <p>Verifies upsert-by-clearanceNumber (re-saving the same number updates the
 * existing row rather than duplicating it) and that the allowlist never shrinks
 * (a number absent from a later save is kept). Uses test-run-unique clearance
 * numbers and asserts only on its own rows, since {@code @DataJpaTest} here runs
 * against the shared Postgres test DB rather than an empty isolated instance.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
@DataJpaTest
class MaudeAiDeviceClearanceAdapterTest {

    @Autowired
    private MaudeAiDeviceClearanceRepository repository;

    private MaudeAiDeviceClearanceAdapter adapter;
    private String prefix;

    @BeforeEach
    void setUp() {
        adapter = new MaudeAiDeviceClearanceAdapter(repository);
        // clearance_number is varchar(30) — keep the unique prefix short.
        prefix = "T" + Integer.toHexString(UUID.randomUUID().hashCode()).toUpperCase();
    }

    @Test
    void savesAndReturnsClearanceNumbers() {
        Instant seen = Instant.parse("2026-12-01T06:15:00Z");
        adapter.saveAll(List.of(
                new MaudeAiDeviceClearance(prefix + "K1", "QUANTRA", seen),
                new MaudeAiDeviceClearance(prefix + "DEN1", null, seen)));

        assertThat(adapter.allClearanceNumbers()).contains(prefix + "K1", prefix + "DEN1");
    }

    @Test
    void reSavingSameClearanceNumberUpsertsRatherThanDuplicates() {
        String number = prefix + "K2";
        adapter.saveAll(List.of(new MaudeAiDeviceClearance(number, "Old Name",
                Instant.parse("2026-11-01T06:15:00Z"))));
        Instant later = Instant.parse("2026-12-01T06:15:00Z");
        adapter.saveAll(List.of(new MaudeAiDeviceClearance(number, "New Name", later)));

        long rowsForNumber = repository.findAll().stream()
                .filter(e -> e.getClearanceNumber().equals(number))
                .count();
        MaudeAiDeviceClearanceEntity entity = repository.findById(number).orElseThrow();
        assertThat(rowsForNumber).isEqualTo(1);
        assertThat(entity.getDeviceName()).isEqualTo("New Name");
        assertThat(entity.getLastSeenOnFdaList()).isEqualTo(later);
    }

    @Test
    void clearanceMissingFromALaterScrapeIsKept() {
        Instant first = Instant.parse("2026-11-01T06:15:00Z");
        adapter.saveAll(List.of(
                new MaudeAiDeviceClearance(prefix + "K3", "Kept Device", first),
                new MaudeAiDeviceClearance(prefix + "K4", "Other Device", first)));
        adapter.saveAll(List.of(new MaudeAiDeviceClearance(prefix + "K4", "Other Device",
                Instant.parse("2026-12-01T06:15:00Z"))));

        assertThat(adapter.allClearanceNumbers()).contains(prefix + "K3", prefix + "K4");
        assertThat(repository.findById(prefix + "K3").orElseThrow().getLastSeenOnFdaList()).isEqualTo(first);
    }
}
