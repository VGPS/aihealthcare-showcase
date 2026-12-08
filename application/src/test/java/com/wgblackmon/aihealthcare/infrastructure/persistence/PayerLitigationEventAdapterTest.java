package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Integration tests for {@link PayerLitigationEventAdapter}.
 *
 * <p>Verifies that all enum fields round-trip correctly through the
 * String-based storage convention, that nullable fields survive a
 * save/load cycle, and that {@code findAll} returns rows in
 * descending filing-date order. Mirrors {@code LiabilityIncidentAdapterTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@DataJpaTest
class PayerLitigationEventAdapterTest {

    @Autowired
    private PayerLitigationEventRepository repository;

    private PayerLitigationEventAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new PayerLitigationEventAdapter(repository, mock(NewsArticleRepository.class));
    }

    private PayerLitigationEvent caseEvent(String id, PayerCaseStatus status, LocalDate filingDate) {
        Instant now = Instant.now();
        return new PayerLitigationEvent(
                id,
                "Test Case " + id,
                "District of Minnesota",
                filingDate,
                "0:23-cv-03514",
                "Estate of Test Plaintiff",
                "UnitedHealth Group",
                DefendantType.PAYER,
                "nH Predict",
                90.0,
                "Systematic denial of post-acute care coverage",
                status,
                "https://example.com/" + id,
                "Source title",
                null,
                null,
                now,
                now
        );
    }

    @Test
    void save_andFindById_roundTripsAllFields() {
        PayerLitigationEvent original = caseEvent(UUID.randomUUID().toString(),
                PayerCaseStatus.DISCOVERY, LocalDate.of(2026, 11, 1));

        adapter.save(original);
        PayerLitigationEvent loaded = adapter.findById(original.caseId());

        assertThat(loaded).isNotNull();
        assertThat(loaded.caseId()).isEqualTo(original.caseId());
        assertThat(loaded.caseCaption()).isEqualTo(original.caseCaption());
        assertThat(loaded.defendant()).isEqualTo("UnitedHealth Group");
        assertThat(loaded.defendantType()).isEqualTo(DefendantType.PAYER);
        assertThat(loaded.aiSystemName()).isEqualTo("nH Predict");
        assertThat(loaded.allegedErrorRate()).isEqualTo(90.0);
        assertThat(loaded.caseStatus()).isEqualTo(PayerCaseStatus.DISCOVERY);
        assertThat(loaded.filingDate()).isEqualTo(LocalDate.of(2026, 11, 1));
    }

    @Test
    void save_googleNewsLengthArticleId_isStoredInFull() {
        String id = UUID.randomUUID().toString();
        String longId = "CBMi" + "z".repeat(700);
        PayerLitigationEvent base = caseEvent(id, PayerCaseStatus.DISCOVERY, LocalDate.of(2026, 11, 1));
        PayerLitigationEvent event = new PayerLitigationEvent(base.caseId(), base.caseCaption(), base.court(),
                base.filingDate(), base.caseNumber(), base.plaintiff(), base.defendant(), base.defendantType(),
                base.aiSystemName(), base.allegedErrorRate(), base.claimsAtIssue(), base.caseStatus(),
                base.sourceUrl(), base.sourceTitle(), null, longId, base.createdAt(), base.updatedAt());
        adapter.save(event);

        assertThat(adapter.findById(id).articleId()).isEqualTo(longId);
    }

    @Test
    void save_allCaseStatusValues_roundTripCleanly() {
        for (PayerCaseStatus status : PayerCaseStatus.values()) {
            String id = UUID.randomUUID().toString();
            PayerLitigationEvent e = caseEvent(id, status, null);
            adapter.save(e);
            PayerLitigationEvent loaded = adapter.findById(id);
            assertThat(loaded.caseStatus()).isEqualTo(status);
        }
    }

    @Test
    void findAll_returnsRowsInFilingDateDescOrder() {
        PayerLitigationEvent older = caseEvent(UUID.randomUUID().toString(),
                PayerCaseStatus.DISCOVERY, LocalDate.of(2026, 6, 1));
        PayerLitigationEvent newer = caseEvent(UUID.randomUUID().toString(),
                PayerCaseStatus.CERTIFICATION_SOUGHT, LocalDate.of(2026, 11, 13));

        adapter.save(older);
        adapter.save(newer);

        List<PayerLitigationEvent> results = adapter.findAll();

        assertThat(results).hasSizeGreaterThanOrEqualTo(2);
        int newerIdx = -1;
        int olderIdx = -1;
        for (int i = 0; i < results.size(); i++) {
            if (results.get(i).caseId().equals(newer.caseId())) newerIdx = i;
            if (results.get(i).caseId().equals(older.caseId())) olderIdx = i;
        }
        assertThat(newerIdx).isLessThan(olderIdx);
    }

    @Test
    void findByStatus_returnsOnlyMatchingStatus() {
        String pendingId = UUID.randomUUID().toString();
        adapter.save(caseEvent(pendingId, PayerCaseStatus.PENDING_REVIEW, null));
        adapter.save(caseEvent(UUID.randomUUID().toString(), PayerCaseStatus.SETTLED, null));

        List<PayerLitigationEvent> pending = adapter.findByStatus(PayerCaseStatus.PENDING_REVIEW);

        assertThat(pending).extracting(PayerLitigationEvent::caseId).contains(pendingId);
        assertThat(pending).allMatch(e -> e.caseStatus() == PayerCaseStatus.PENDING_REVIEW);
    }

    @Test
    void findById_returnsNull_whenNotFound() {
        assertThat(adapter.findById("nonexistent-id")).isNull();
    }

    @Test
    void deleteById_removesRecord() {
        PayerLitigationEvent e = caseEvent(UUID.randomUUID().toString(), PayerCaseStatus.DISCOVERY, null);
        adapter.save(e);

        adapter.deleteById(e.caseId());

        assertThat(adapter.findById(e.caseId())).isNull();
    }

    @Test
    void existsBySourceUrl_trueAfterSave() {
        PayerLitigationEvent e = caseEvent(UUID.randomUUID().toString(), PayerCaseStatus.DISCOVERY, null);
        adapter.save(e);

        assertThat(adapter.existsBySourceUrl(e.sourceUrl())).isTrue();
        assertThat(adapter.existsBySourceUrl("https://nonexistent.example.com")).isFalse();
    }

    /**
     * Regression test for a real gap found 2026-12-05: the PAY-1 plan called
     * for seeding the 2 real, well-documented active litigation cases
     * (Lokken v. UnitedHealth, Kisting-Leung/Snyder v. Cigna) directly in
     * {@code data.sql}, but the INSERT statements were never actually
     * written — {@code /payer-litigation} rendered empty on prod as a
     * result. This asserts both seed rows are present and correctly
     * populated, so a future accidental removal of the seed data fails
     * this test instead of silently shipping an empty public page.
     */
    @Test
    void seedData_includesTheTwoRealLitigationCases() {
        PayerLitigationEvent lokken = adapter.findById("case-lokken-unitedhealth");
        assertThat(lokken).isNotNull();
        assertThat(lokken.caseCaption()).isEqualTo("Lokken v. UnitedHealth Group");
        assertThat(lokken.defendant()).isEqualTo("UnitedHealth Group");
        assertThat(lokken.defendantType()).isEqualTo(DefendantType.PAYER);
        assertThat(lokken.aiSystemName()).isEqualTo("nH Predict");
        assertThat(lokken.caseStatus()).isEqualTo(PayerCaseStatus.CERTIFICATION_SOUGHT);

        PayerLitigationEvent cigna = adapter.findById("case-kistingleung-cigna");
        assertThat(cigna).isNotNull();
        assertThat(cigna.caseCaption()).isEqualTo("Kisting-Leung v. Cigna / Snyder v. Cigna");
        assertThat(cigna.defendant()).isEqualTo("Cigna");
        assertThat(cigna.defendantType()).isEqualTo(DefendantType.PAYER);
        assertThat(cigna.aiSystemName()).isEqualTo("PxDx");
    }

    @Test
    void save_withAllNullableFieldsNull_doesNotThrow() {
        Instant now = Instant.now();
        PayerLitigationEvent minimal = new PayerLitigationEvent(
                UUID.randomUUID().toString(),
                "Minimal Case",
                null, null, null, null,
                "Defendant Co",
                null, null, null, null,
                PayerCaseStatus.PENDING_REVIEW,
                null, null, null, null,
                now, now
        );
        adapter.save(minimal);
        PayerLitigationEvent loaded = adapter.findById(minimal.caseId());
        assertThat(loaded).isNotNull();
        assertThat(loaded.plaintiff()).isNull();
        assertThat(loaded.court()).isNull();
        assertThat(loaded.filingDate()).isNull();
        assertThat(loaded.defendantType()).isNull();
    }
}
