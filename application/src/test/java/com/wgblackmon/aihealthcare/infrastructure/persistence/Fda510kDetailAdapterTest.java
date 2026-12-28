package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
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
 * Integration tests for {@link Fda510kDetailAdapter} (FDA-1): round trip of every field, upsert
 * by K number, case-insensitive lookup and the K-number listing. Uses run-unique K numbers and
 * asserts only on its own rows because the Postgres test database is shared.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@DataJpaTest
class Fda510kDetailAdapterTest {

    @Autowired
    private Fda510kDetailRepository repository;

    private Fda510kDetailAdapter adapter;
    private String prefix;

    @BeforeEach
    void setUp() {
        adapter = new Fda510kDetailAdapter(repository);
        prefix = "T" + Integer.toHexString(UUID.randomUUID().hashCode()).toUpperCase();
    }

    private Fda510kDetail detail(String k, String applicant) {
        return new Fda510kDetail(k, applicant, "Singapore", null, "SG", LocalDate.of(2026, 1, 20),
                LocalDate.of(2026, 9, 25), "SESE", "Substantially Equivalent", "Traditional", true,
                "Summary", Instant.parse("2026-12-28T12:00:00Z"));
    }

    @Test
    void savesAndReadsBackEveryField() {
        adapter.saveAll(List.of(detail(prefix + "K1", "Aevice")));

        Fda510kDetail found = adapter.findByKNumber(prefix + "K1").orElseThrow();

        assertThat(found.applicantName()).isEqualTo("Aevice");
        assertThat(found.city()).isEqualTo("Singapore");
        assertThat(found.countryCode()).isEqualTo("SG");
        assertThat(found.dateReceived()).isEqualTo(LocalDate.of(2026, 1, 20));
        assertThat(found.decisionDate()).isEqualTo(LocalDate.of(2026, 9, 25));
        assertThat(found.decisionCode()).isEqualTo("SESE");
        assertThat(found.decisionDescription()).isEqualTo("Substantially Equivalent");
        assertThat(found.clearanceType()).isEqualTo("Traditional");
        assertThat(found.thirdPartyReview()).isTrue();
        assertThat(found.summaryType()).isEqualTo("Summary");
        assertThat(found.fetchedAt()).isEqualTo(Instant.parse("2026-12-28T12:00:00Z"));
    }

    @Test
    void reSavingTheSameKNumberUpdatesInsteadOfDuplicating() {
        String k = prefix + "K2";
        adapter.saveAll(List.of(detail(k, "Old Name")));
        adapter.saveAll(List.of(detail(k, "New Name")));

        assertThat(adapter.findByKNumber(k).orElseThrow().applicantName()).isEqualTo("New Name");
        assertThat(adapter.allKNumbers().stream().filter(s -> s.equals(k))).hasSize(1);
    }

    @Test
    void lookupIsCaseInsensitiveAndNullSafe() {
        adapter.saveAll(List.of(detail(prefix + "K3", "Co")));

        assertThat(adapter.findByKNumber((prefix + "k3").toLowerCase())).isPresent();
        assertThat(adapter.findByKNumber(null)).isEmpty();
        assertThat(adapter.findByKNumber("NOPE-" + prefix)).isEmpty();
        assertThat(adapter.allKNumbers()).contains(prefix + "K3");
    }
}
