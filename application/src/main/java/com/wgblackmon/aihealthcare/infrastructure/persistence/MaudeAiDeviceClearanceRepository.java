package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data repository for {@link MaudeAiDeviceClearanceEntity}.
 *
 * <p>{@link #findAllClearanceNumbers()} projects only the primary-key column so
 * the MAUDE harvester's allowlist load never materializes full entities.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public interface MaudeAiDeviceClearanceRepository extends JpaRepository<MaudeAiDeviceClearanceEntity, String> {

    @Query("SELECT e.clearanceNumber FROM MaudeAiDeviceClearanceEntity e")
    List<String> findAllClearanceNumbers();
}
