package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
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
 * Integration tests for {@link WorkforceDisplacementAdapter}.
 *
 * <p>Verifies that all enum fields round-trip correctly through the
 * String-based storage convention, that nullable fields survive a
 * save/load cycle, and that {@code findAll} returns rows in
 * descending event-date order. Mirrors {@code LiabilityIncidentAdapterTest}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@DataJpaTest
class WorkforceDisplacementAdapterTest {

    @Autowired
    private WorkforceDisplacementRepository repository;

    private WorkforceDisplacementAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new WorkforceDisplacementAdapter(repository, mock(NewsArticleRepository.class));
    }

    private WorkforceDisplacementEvent event(String id, WorkforceEventType type,
                                              WorkforceEventStatus status, LocalDate eventDate) {
        Instant now = Instant.now();
        return new WorkforceDisplacementEvent(
                id, type, status,
                "Test event " + id,
                "Test Health System",
                50,
                "Revenue Cycle",
                null,
                "Test BPO Vendor",
                eventDate,
                "https://example.com/" + id,
                null, now, now
        );
    }

    @Test
    void save_andFindById_roundTripsAllFields() {
        WorkforceDisplacementEvent original = event(UUID.randomUUID().toString(),
                WorkforceEventType.OFFSHORE, WorkforceEventStatus.CONFIRMED,
                LocalDate.of(2026, 11, 1));

        adapter.save(original);

        WorkforceDisplacementEvent loaded = adapter.findById(original.eventId());

        assertThat(loaded).isNotNull();
        assertThat(loaded.eventId()).isEqualTo(original.eventId());
        assertThat(loaded.eventType()).isEqualTo(WorkforceEventType.OFFSHORE);
        assertThat(loaded.status()).isEqualTo(WorkforceEventStatus.CONFIRMED);
        assertThat(loaded.title()).isEqualTo(original.title());
        assertThat(loaded.company()).isEqualTo("Test Health System");
        assertThat(loaded.headcountAffected()).isEqualTo(50);
        assertThat(loaded.functionAffected()).isEqualTo("Revenue Cycle");
        assertThat(loaded.vendorInvolved()).isEqualTo("Test BPO Vendor");
        assertThat(loaded.eventDate()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(loaded.destinationCountry()).isNull();
    }

    @Test
    void save_allEnumCombinations_roundTripCleanly() {
        for (WorkforceEventType type : WorkforceEventType.values()) {
            for (WorkforceEventStatus status : WorkforceEventStatus.values()) {
                String id = UUID.randomUUID().toString();
                WorkforceDisplacementEvent e = event(id, type, status, null);
                adapter.save(e);
                WorkforceDisplacementEvent loaded = adapter.findById(id);
                assertThat(loaded.eventType()).isEqualTo(type);
                assertThat(loaded.status()).isEqualTo(status);
            }
        }
    }

    @Test
    void findAll_returnsRowsInEventDateDescOrder() {
        WorkforceDisplacementEvent older = event(UUID.randomUUID().toString(),
                WorkforceEventType.LAYOFF, WorkforceEventStatus.ALLEGED,
                LocalDate.of(2026, 6, 1));
        WorkforceDisplacementEvent newer = event(UUID.randomUUID().toString(),
                WorkforceEventType.AI_AUTOMATION, WorkforceEventStatus.CONFIRMED,
                LocalDate.of(2026, 11, 13));

        adapter.save(older);
        adapter.save(newer);

        List<WorkforceDisplacementEvent> results = adapter.findAll();

        assertThat(results).hasSizeGreaterThanOrEqualTo(2);
        int newerIdx = -1;
        int olderIdx = -1;
        for (int i = 0; i < results.size(); i++) {
            if (results.get(i).eventId().equals(newer.eventId())) newerIdx = i;
            if (results.get(i).eventId().equals(older.eventId())) olderIdx = i;
        }
        assertThat(newerIdx).isLessThan(olderIdx);
    }

    @Test
    void findByStatus_returnsOnlyMatchingStatus() {
        WorkforceDisplacementEvent pending = event(UUID.randomUUID().toString(),
                WorkforceEventType.LAYOFF, WorkforceEventStatus.PENDING_REVIEW, null);
        adapter.save(pending);

        List<WorkforceDisplacementEvent> results = adapter.findByStatus(WorkforceEventStatus.PENDING_REVIEW);

        assertThat(results).extracting(WorkforceDisplacementEvent::eventId).contains(pending.eventId());
        assertThat(results).allMatch(e -> e.status() == WorkforceEventStatus.PENDING_REVIEW);
    }

    @Test
    void findById_returnsNull_whenNotFound() {
        WorkforceDisplacementEvent result = adapter.findById("nonexistent-id");
        assertThat(result).isNull();
    }

    @Test
    void deleteById_removesRecord() {
        WorkforceDisplacementEvent e = event(UUID.randomUUID().toString(),
                WorkforceEventType.AI_AUTOMATION, WorkforceEventStatus.ALLEGED, null);
        adapter.save(e);

        adapter.deleteById(e.eventId());

        assertThat(adapter.findById(e.eventId())).isNull();
    }

    @Test
    void save_withAllNullableFieldsNull_doesNotThrow() {
        Instant now = Instant.now();
        WorkforceDisplacementEvent minimal = new WorkforceDisplacementEvent(
                UUID.randomUUID().toString(),
                WorkforceEventType.LAYOFF,
                WorkforceEventStatus.ALLEGED,
                "Minimal event",
                "Minimal Co",
                null, null, null, null, null, null, null,
                now, now
        );
        adapter.save(minimal);
        WorkforceDisplacementEvent loaded = adapter.findById(minimal.eventId());
        assertThat(loaded).isNotNull();
        assertThat(loaded.headcountAffected()).isNull();
        assertThat(loaded.functionAffected()).isNull();
        assertThat(loaded.eventDate()).isNull();
    }
}
