package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.CommitmentEnforcement;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitmentType;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;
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
 * Integration tests for {@link SafetyCommitmentAdapter}.
 *
 * <p>Verifies that every enum field round-trips through the String-based storage
 * convention, that nullable fields survive a save/load cycle, and that {@code findAll}
 * orders rows by commitment date descending. Assertions use only rows created in each
 * test, because the shared Postgres test database may hold seed rows from {@code data.sql}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@DataJpaTest
class SafetyCommitmentAdapterTest {

    @Autowired
    private SafetyCommitmentRepository repository;

    private SafetyCommitmentAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new SafetyCommitmentAdapter(repository);
    }

    private SafetyCommitment commitment(String id, SafetyCommitmentType type,
                                        SafetyVerification verification, LocalDate date) {
        Instant now = Instant.now();
        return new SafetyCommitment(
                id, type, verification, CommitmentEnforcement.VOLUNTARY,
                "Test commitment " + id, "Test Lab", date,
                "Test Reviewer", "No veto; redaction of defined categories",
                "https://example.com/" + id, "notes", now, now);
    }

    @Test
    void save_andFindById_roundTripsAllFields() {
        SafetyCommitment original = commitment(UUID.randomUUID().toString(),
                SafetyCommitmentType.THIRD_PARTY_EVALUATION,
                SafetyVerification.PARTIALLY_VERIFIED, LocalDate.of(2026, 10, 15));

        adapter.save(original);
        SafetyCommitment loaded = adapter.findById(original.commitmentId());

        assertThat(loaded).isNotNull();
        assertThat(loaded.commitmentType()).isEqualTo(SafetyCommitmentType.THIRD_PARTY_EVALUATION);
        assertThat(loaded.verification()).isEqualTo(SafetyVerification.PARTIALLY_VERIFIED);
        assertThat(loaded.enforcement()).isEqualTo(CommitmentEnforcement.VOLUNTARY);
        assertThat(loaded.title()).isEqualTo(original.title());
        assertThat(loaded.organization()).isEqualTo("Test Lab");
        assertThat(loaded.commitmentDate()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(loaded.independentReviewer()).isEqualTo("Test Reviewer");
        assertThat(loaded.publicationTerms()).isEqualTo("No veto; redaction of defined categories");
        assertThat(loaded.sourceUrl()).isEqualTo(original.sourceUrl());
    }

    @Test
    void save_allEnumCombinations_roundTripCleanly() {
        for (SafetyCommitmentType type : SafetyCommitmentType.values()) {
            for (SafetyVerification verification : SafetyVerification.values()) {
                String id = UUID.randomUUID().toString();
                adapter.save(commitment(id, type, verification, null));
                SafetyCommitment loaded = adapter.findById(id);
                assertThat(loaded.commitmentType()).isEqualTo(type);
                assertThat(loaded.verification()).isEqualTo(verification);
            }
        }
    }

    @Test
    void save_allEnforcementValues_roundTripCleanly() {
        Instant now = Instant.now();
        for (CommitmentEnforcement enforcement : CommitmentEnforcement.values()) {
            String id = UUID.randomUUID().toString();
            adapter.save(new SafetyCommitment(id, SafetyCommitmentType.LIMITS_PROPOSAL,
                    SafetyVerification.SELF_REPORTED, enforcement, "t", "o",
                    null, null, null, null, null, now, now));
            assertThat(adapter.findById(id).enforcement()).isEqualTo(enforcement);
        }
    }

    @Test
    void findAll_returnsRowsInCommitmentDateDescOrder() {
        SafetyCommitment older = commitment(UUID.randomUUID().toString(),
                SafetyCommitmentType.LIMITS_PROPOSAL, SafetyVerification.SELF_REPORTED,
                LocalDate.of(2026, 6, 1));
        SafetyCommitment newer = commitment(UUID.randomUUID().toString(),
                SafetyCommitmentType.LEGISLATIVE_REQUEST, SafetyVerification.SELF_REPORTED,
                LocalDate.of(2026, 12, 8));

        adapter.save(older);
        adapter.save(newer);

        List<SafetyCommitment> results = adapter.findAll();

        int newerIdx = -1;
        int olderIdx = -1;
        for (int i = 0; i < results.size(); i++) {
            if (results.get(i).commitmentId().equals(newer.commitmentId())) newerIdx = i;
            if (results.get(i).commitmentId().equals(older.commitmentId())) olderIdx = i;
        }
        assertThat(newerIdx).isGreaterThanOrEqualTo(0);
        assertThat(newerIdx).isLessThan(olderIdx);
    }

    @Test
    void findByVerification_returnsOnlyMatchingStatus() {
        SafetyCommitment pending = commitment(UUID.randomUUID().toString(),
                SafetyCommitmentType.INCIDENT_DISCLOSURE, SafetyVerification.PENDING_REVIEW, null);
        adapter.save(pending);

        List<SafetyCommitment> results = adapter.findByVerification(SafetyVerification.PENDING_REVIEW);

        assertThat(results).extracting(SafetyCommitment::commitmentId).contains(pending.commitmentId());
        assertThat(results).allMatch(c -> c.verification() == SafetyVerification.PENDING_REVIEW);
    }

    @Test
    void findById_returnsNull_whenNotFound() {
        assertThat(adapter.findById("nonexistent-id")).isNull();
    }

    @Test
    void deleteById_removesRecord() {
        SafetyCommitment c = commitment(UUID.randomUUID().toString(),
                SafetyCommitmentType.TRAINING_PAUSE, SafetyVerification.SELF_REPORTED, null);
        adapter.save(c);

        adapter.deleteById(c.commitmentId());

        assertThat(adapter.findById(c.commitmentId())).isNull();
    }

    @Test
    void save_withAllNullableFieldsNull_doesNotThrow() {
        Instant now = Instant.now();
        SafetyCommitment minimal = new SafetyCommitment(
                UUID.randomUUID().toString(),
                SafetyCommitmentType.GOVERNANCE_PROGRAM,
                SafetyVerification.SELF_REPORTED,
                CommitmentEnforcement.NONE_STATED,
                "Minimal", "Minimal Org",
                null, null, null, null, null, now, now);

        adapter.save(minimal);
        SafetyCommitment loaded = adapter.findById(minimal.commitmentId());

        assertThat(loaded).isNotNull();
        assertThat(loaded.commitmentDate()).isNull();
        assertThat(loaded.independentReviewer()).isNull();
        assertThat(loaded.publicationTerms()).isNull();
        assertThat(loaded.sourceUrl()).isNull();
        assertThat(loaded.notes()).isNull();
    }

    @Test
    void save_truncatesOverLongPublicationTerms() {
        Instant now = Instant.now();
        String id = UUID.randomUUID().toString();
        adapter.save(new SafetyCommitment(id, SafetyCommitmentType.THIRD_PARTY_EVALUATION,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.CONTRACTUAL,
                "t", "o", null, null, "x".repeat(1500), null, null, now, now));

        assertThat(adapter.findById(id).publicationTerms()).hasSize(1000);
    }
}
