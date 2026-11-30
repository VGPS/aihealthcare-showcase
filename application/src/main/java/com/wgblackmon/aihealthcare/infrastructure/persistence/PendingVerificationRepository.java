package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data JPA repository for {@link PendingVerificationEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-30
 * @updated 2026-11-30
 */
public interface PendingVerificationRepository extends JpaRepository<PendingVerificationEntity, String> {

    Optional<PendingVerificationEntity> findByToken(String token);

    void deleteByEmail(String email);
}
