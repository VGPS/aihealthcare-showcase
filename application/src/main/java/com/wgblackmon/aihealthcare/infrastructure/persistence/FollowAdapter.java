package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.FollowStatus;
import com.wgblackmon.aihealthcare.domain.model.FollowSubscription;
import com.wgblackmon.aihealthcare.domain.port.outbound.FollowPort;
import com.wgblackmon.aihealthcare.domain.service.LogSanitizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JPA-backed adapter implementing {@link FollowPort}.
 *
 * <p>Pure mapping and delegation between {@link FollowSubscription} and {@link FollowEntity};
 * all rules live in the domain service.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
@Slf4j
@Component
public class FollowAdapter implements FollowPort {

    private final FollowRepository repository;

    public FollowAdapter(FollowRepository repository) {
        log.debug("FollowAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(FollowSubscription follow) {
        log.debug("save() | followId={}, status={}", follow.followId(), follow.status());
        FollowEntity entity = new FollowEntity();
        entity.setFollowId(follow.followId());
        entity.setEmail(follow.email());
        entity.setCompanySlug(follow.companySlug());
        entity.setCompanyName(follow.companyName());
        entity.setStatus(follow.status().name());
        entity.setConfirmToken(follow.confirmToken());
        entity.setUnsubscribeToken(follow.unsubscribeToken());
        entity.setCreatedAt(follow.createdAt());
        entity.setConfirmedAt(follow.confirmedAt());
        entity.setLastAlertAt(follow.lastAlertAt());
        repository.save(entity);
        log.debug("save() | return=void");
    }

    @Override
    public Optional<FollowSubscription> findByConfirmToken(String token) {
        log.debug("findByConfirmToken() | token=[REDACTED]");
        Optional<FollowSubscription> result = repository.findByConfirmToken(token).map(this::toDomain);
        log.debug("findByConfirmToken() | return={}", result.isPresent() ? "found" : "empty");
        return result;
    }

    @Override
    public Optional<FollowSubscription> findByUnsubscribeToken(String token) {
        log.debug("findByUnsubscribeToken() | token=[REDACTED]");
        Optional<FollowSubscription> result = repository.findByUnsubscribeToken(token).map(this::toDomain);
        log.debug("findByUnsubscribeToken() | return={}", result.isPresent() ? "found" : "empty");
        return result;
    }

    @Override
    public Optional<FollowSubscription> findByEmailAndCompanySlug(String email, String companySlug) {
        log.debug("findByEmailAndCompanySlug() | companySlug={}", companySlug);
        Optional<FollowSubscription> result =
                repository.findByEmailAndCompanySlug(email, companySlug).map(this::toDomain);
        log.debug("findByEmailAndCompanySlug() | return={}", result.isPresent() ? "found" : "empty");
        return result;
    }

    @Override
    public List<FollowSubscription> findAllActive() {
        log.debug("findAllActive() | (no args)");
        List<FollowSubscription> result = new ArrayList<>();
        for (FollowEntity entity : repository.findByStatus(FollowStatus.ACTIVE.name())) {
            result.add(toDomain(entity));
        }
        log.debug("findAllActive() | return={} follows", result.size());
        return result;
    }

    @Override
    public long countRequestedSince(Instant since) {
        log.debug("countRequestedSince() | since={}", since);
        long count = repository.countByCreatedAtGreaterThanEqual(since);
        log.debug("countRequestedSince() | return={}", count);
        return count;
    }

    @Override
    public long countRequestedSinceForEmail(String email, Instant since) {
        log.debug("countRequestedSinceForEmail() | email={}, since={}", LogSanitizer.maskEmail(email), since);
        long count = repository.countByEmailAndCreatedAtGreaterThanEqual(email, since);
        log.debug("countRequestedSinceForEmail() | return={}", count);
        return count;
    }

    @Override
    public boolean claimAlert(String followId, Instant expectedLastAlertAt, Instant claimedAt) {
        log.debug("claimAlert() | followId={}, expected={}, claimedAt={}", followId, expectedLastAlertAt, claimedAt);
        int updated = expectedLastAlertAt == null
                ? repository.claimFirstAlert(followId, claimedAt)
                : repository.claimNextAlert(followId, expectedLastAlertAt, claimedAt);
        log.debug("claimAlert() | return={}", updated > 0);
        return updated > 0;
    }

    @Override
    public void releaseAlert(String followId, Instant claimedAt, Instant previousLastAlertAt) {
        log.debug("releaseAlert() | followId={}, claimedAt={}, previous={}", followId, claimedAt, previousLastAlertAt);
        repository.releaseAlert(followId, claimedAt, previousLastAlertAt);
        log.debug("releaseAlert() | return=void");
    }

    @Override
    public int deleteStalePending(Instant before) {
        log.debug("deleteStalePending() | before={}", before);
        int deleted = repository.deleteStalePending(before);
        log.debug("deleteStalePending() | return={}", deleted);
        return deleted;
    }

    private FollowSubscription toDomain(FollowEntity e) {
        return new FollowSubscription(
                e.getFollowId(), e.getEmail(), e.getCompanySlug(), e.getCompanyName(),
                FollowStatus.valueOf(e.getStatus()), e.getConfirmToken(), e.getUnsubscribeToken(),
                e.getCreatedAt(), e.getConfirmedAt(), e.getLastAlertAt());
    }
}
