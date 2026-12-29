package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.FollowStatus;
import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link FollowAdapter}. Runs against the local Postgres test DB, so every
 * assertion filters on this test's own unique emails rather than assuming an empty table.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@DataJpaTest
@Import(FollowAdapter.class)
class FollowAdapterTest {

    @Autowired
    private FollowAdapter adapter;

    private FollowSubscription follow(String email, FollowStatus status, Instant createdAt) {
        String id = UUID.randomUUID().toString();
        return new FollowSubscription(id, email, "acme-" + id.substring(0, 6), "Acme AI", status,
                "c" + id.replace("-", ""), "u" + id.replace("-", ""), createdAt, null, null);
    }

    @Test
    void saveAndFindByTokensAndEmailSlug() {
        String email = "t-" + UUID.randomUUID() + "@test.com";
        FollowSubscription f = follow(email, FollowStatus.PENDING, Instant.now());

        adapter.save(f);

        assertThat(adapter.findByConfirmToken(f.confirmToken())).isPresent();
        assertThat(adapter.findByUnsubscribeToken(f.unsubscribeToken())).isPresent();
        Optional<FollowSubscription> byKey = adapter.findByEmailAndCompanySlug(email, f.companySlug());
        assertThat(byKey).isPresent();
        assertThat(byKey.get().status()).isEqualTo(FollowStatus.PENDING);
    }

    @Test
    void saveUpdatesExistingRowById() {
        String email = "t-" + UUID.randomUUID() + "@test.com";
        FollowSubscription f = follow(email, FollowStatus.PENDING, Instant.now());
        adapter.save(f);

        adapter.save(new FollowSubscription(f.followId(), email, f.companySlug(), f.companyName(),
                FollowStatus.ACTIVE, f.confirmToken(), f.unsubscribeToken(), f.createdAt(),
                Instant.now(), Instant.now()));

        FollowSubscription loaded = adapter.findByEmailAndCompanySlug(email, f.companySlug()).orElseThrow();
        assertThat(loaded.status()).isEqualTo(FollowStatus.ACTIVE);
        assertThat(loaded.confirmedAt()).isNotNull();
        assertThat(loaded.lastAlertAt()).isNotNull();
    }

    @Test
    void findAllActiveReturnsOnlyActiveRows() {
        String tag = UUID.randomUUID().toString();
        FollowSubscription active = follow("a-" + tag + "@test.com", FollowStatus.ACTIVE, Instant.now());
        FollowSubscription pending = follow("p-" + tag + "@test.com", FollowStatus.PENDING, Instant.now());
        adapter.save(active);
        adapter.save(pending);

        List<FollowSubscription> result = adapter.findAllActive();

        assertThat(result).extracting(FollowSubscription::email)
                .contains(active.email())
                .doesNotContain(pending.email());
    }

    @Test
    void countRequestedSinceCountsOnlyRecentRows() {
        Instant marker = Instant.now().minus(Duration.ofSeconds(1));
        long before = adapter.countRequestedSince(marker);
        adapter.save(follow("n-" + UUID.randomUUID() + "@test.com", FollowStatus.PENDING, Instant.now()));
        adapter.save(follow("o-" + UUID.randomUUID() + "@test.com", FollowStatus.PENDING,
                Instant.now().minus(Duration.ofDays(3))));

        assertThat(adapter.countRequestedSince(marker)).isEqualTo(before + 1);
    }

    @Test
    void unknownTokensReturnEmpty() {
        assertThat(adapter.findByConfirmToken("nope-" + UUID.randomUUID())).isEmpty();
        assertThat(adapter.findByUnsubscribeToken("nope-" + UUID.randomUUID())).isEmpty();
    }

    @Test
    void countRequestedSinceForEmailCountsOnlyThatAddress() {
        String mine = "m-" + UUID.randomUUID() + "@test.com";
        Instant marker = Instant.now().minus(Duration.ofSeconds(1));
        adapter.save(follow(mine, FollowStatus.PENDING, Instant.now()));
        adapter.save(follow(mine, FollowStatus.ACTIVE, Instant.now()));
        adapter.save(follow(mine, FollowStatus.PENDING, Instant.now().minus(Duration.ofDays(3))));
        adapter.save(follow("x-" + UUID.randomUUID() + "@test.com", FollowStatus.PENDING, Instant.now()));

        assertThat(adapter.countRequestedSinceForEmail(mine, marker)).isEqualTo(2);
    }

    @Test
    void claimAlert_firstClaimWinsAndASecondClaimIsRefused() {
        FollowSubscription f = follow("c-" + UUID.randomUUID() + "@test.com", FollowStatus.ACTIVE, Instant.now());
        adapter.save(f);
        Instant claimed = Instant.now();

        assertThat(adapter.claimAlert(f.followId(), null, claimed)).isTrue();
        // A second run that read the same (null) lastAlertAt must lose, so no double send is possible.
        assertThat(adapter.claimAlert(f.followId(), null, Instant.now())).isFalse();

        Instant stored = adapter.findByEmailAndCompanySlug(f.email(), f.companySlug()).orElseThrow().lastAlertAt();
        assertThat(stored).isNotNull();
        assertThat(adapter.claimAlert(f.followId(), stored, Instant.now().plusSeconds(60))).isTrue();
        assertThat(adapter.claimAlert(f.followId(), stored, Instant.now().plusSeconds(120))).isFalse();
    }

    @Test
    void claimAlert_refusedWhenFollowIsNotActive() {
        FollowSubscription pending = follow("p-" + UUID.randomUUID() + "@test.com", FollowStatus.PENDING, Instant.now());
        FollowSubscription off = follow("u-" + UUID.randomUUID() + "@test.com", FollowStatus.UNSUBSCRIBED, Instant.now());
        adapter.save(pending);
        adapter.save(off);

        assertThat(adapter.claimAlert(pending.followId(), null, Instant.now())).isFalse();
        assertThat(adapter.claimAlert(off.followId(), null, Instant.now())).isFalse();
    }

    @Test
    void releaseAlert_restoresPreviousValueIncludingNullAndNeverChangesStatus() {
        FollowSubscription f = follow("r-" + UUID.randomUUID() + "@test.com", FollowStatus.ACTIVE, Instant.now());
        adapter.save(f);
        adapter.claimAlert(f.followId(), null, Instant.now());
        Instant claimed = adapter.findByEmailAndCompanySlug(f.email(), f.companySlug()).orElseThrow().lastAlertAt();

        adapter.releaseAlert(f.followId(), claimed, null);

        FollowSubscription after = adapter.findByEmailAndCompanySlug(f.email(), f.companySlug()).orElseThrow();
        assertThat(after.lastAlertAt()).isNull();
        assertThat(after.status()).isEqualTo(FollowStatus.ACTIVE);
        // Released, so it can be claimed again.
        assertThat(adapter.claimAlert(f.followId(), null, Instant.now())).isTrue();
    }

    @Test
    void deleteStalePending_removesOnlyOldPendingRows() {
        String tag = UUID.randomUUID().toString();
        FollowSubscription oldPending = follow("o-" + tag + "@test.com", FollowStatus.PENDING, Instant.now().minus(Duration.ofDays(10)));
        FollowSubscription freshPending = follow("f-" + tag + "@test.com", FollowStatus.PENDING, Instant.now());
        FollowSubscription oldActive = follow("a-" + tag + "@test.com", FollowStatus.ACTIVE, Instant.now().minus(Duration.ofDays(10)));
        FollowSubscription oldUnsub = follow("s-" + tag + "@test.com", FollowStatus.UNSUBSCRIBED, Instant.now().minus(Duration.ofDays(10)));
        adapter.save(oldPending);
        adapter.save(freshPending);
        adapter.save(oldActive);
        adapter.save(oldUnsub);

        adapter.deleteStalePending(Instant.now().minus(Duration.ofDays(7)));

        assertThat(adapter.findByConfirmToken(oldPending.confirmToken())).isEmpty();
        assertThat(adapter.findByConfirmToken(freshPending.confirmToken())).isPresent();
        assertThat(adapter.findByConfirmToken(oldActive.confirmToken())).isPresent();
        // The unsubscribed row stays on purpose: it is the suppression record.
        assertThat(adapter.findByConfirmToken(oldUnsub.confirmToken())).isPresent();
    }
}
