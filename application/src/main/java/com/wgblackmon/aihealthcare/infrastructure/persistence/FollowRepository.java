package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link FollowEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public interface FollowRepository extends JpaRepository<FollowEntity, String> {

    Optional<FollowEntity> findByConfirmToken(String confirmToken);

    Optional<FollowEntity> findByUnsubscribeToken(String unsubscribeToken);

    Optional<FollowEntity> findByEmailAndCompanySlug(String email, String companySlug);

    List<FollowEntity> findByStatus(String status);

    long countByCreatedAtGreaterThanEqual(Instant since);

    long countByEmailAndCreatedAtGreaterThanEqual(String email, Instant since);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update FollowEntity f set f.lastAlertAt = :claimedAt "
            + "where f.followId = :id and f.status = 'ACTIVE' and f.lastAlertAt is null")
    int claimFirstAlert(@Param("id") String followId, @Param("claimedAt") Instant claimedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update FollowEntity f set f.lastAlertAt = :claimedAt "
            + "where f.followId = :id and f.status = 'ACTIVE' and f.lastAlertAt = :expected")
    int claimNextAlert(@Param("id") String followId, @Param("expected") Instant expected,
                       @Param("claimedAt") Instant claimedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update FollowEntity f set f.lastAlertAt = :previous "
            + "where f.followId = :id and f.lastAlertAt = :claimedAt")
    int releaseAlert(@Param("id") String followId, @Param("claimedAt") Instant claimedAt,
                     @Param("previous") Instant previous);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("delete from FollowEntity f where f.status = 'PENDING' and f.createdAt < :before")
    int deleteStalePending(@Param("before") Instant before);
}
