package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data repository for {@link SafetyCommitmentEntity}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public interface SafetyCommitmentRepository extends JpaRepository<SafetyCommitmentEntity, String> {

    List<SafetyCommitmentEntity> findAllByOrderByCommitmentDateDescCreatedAtDesc();

    List<SafetyCommitmentEntity> findAllByVerificationOrderByCreatedAtDesc(String verification);
}
