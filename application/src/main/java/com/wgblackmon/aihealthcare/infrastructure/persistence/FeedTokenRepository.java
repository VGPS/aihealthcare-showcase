package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data repository for {@link FeedTokenEntity} (RSS-1), keyed by user email.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public interface FeedTokenRepository extends JpaRepository<FeedTokenEntity, String> {

    Optional<FeedTokenEntity> findByTokenHash(String tokenHash);
}
