package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;

import java.util.List;

/**
 * Outbound port for persisting and querying {@link SafetyCommitment} records.
 *
 * <p>Uses domain types only. Entries are added and reviewed by an admin; there is no
 * automated classifier behind this port, so no method here costs an LLM call.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
public interface SafetyCommitmentPort {

    /** Persist a new or updated commitment record. */
    void save(SafetyCommitment commitment);

    /** Return all commitments ordered by commitment date descending, nulls last. */
    List<SafetyCommitment> findAll();

    /** Return the commitment with the given id, or {@code null} if not found. */
    SafetyCommitment findById(String commitmentId);

    /** Delete the commitment with the given id. No-op if not found. */
    void deleteById(String commitmentId);

    /** Return all commitments with the given verification status, newest first. */
    List<SafetyCommitment> findByVerification(SafetyVerification verification);
}
