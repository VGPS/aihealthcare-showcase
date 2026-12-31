package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure unit tests for the {@link SafetyCommitment} record's constructor validation.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
class SafetyCommitmentTest {

    private final Instant now = Instant.now();

    private SafetyCommitment build(String id, SafetyCommitmentType type, SafetyVerification verification,
                                   CommitmentEnforcement enforcement, String title, String organization,
                                   Instant createdAt, Instant updatedAt) {
        return new SafetyCommitment(id, type, verification, enforcement, title, organization,
                null, null, null, null, null, createdAt, updatedAt);
    }

    @Test
    void validRecord_withOnlyRequiredFields_isCreated() {
        SafetyCommitment c = build("id", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.NONE_STATED,
                "Title", "Org", now, now);

        assertThat(c.title()).isEqualTo("Title");
        assertThat(c.independentReviewer()).isNull();
    }

    @Test
    void blankId_isRejected() {
        assertThatThrownBy(() -> build(" ", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.NONE_STATED, "T", "O", now, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("commitmentId");
    }

    @Test
    void nullEnums_areRejected() {
        assertThatThrownBy(() -> build("id", null, SafetyVerification.SELF_REPORTED,
                CommitmentEnforcement.NONE_STATED, "T", "O", now, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("commitmentType");
        assertThatThrownBy(() -> build("id", SafetyCommitmentType.TRAINING_PAUSE, null,
                CommitmentEnforcement.NONE_STATED, "T", "O", now, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("verification");
        assertThatThrownBy(() -> build("id", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, null, "T", "O", now, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("enforcement");
    }

    @Test
    void blankTitleOrOrganization_isRejected() {
        assertThatThrownBy(() -> build("id", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.NONE_STATED, "", "O", now, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("title");
        assertThatThrownBy(() -> build("id", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.NONE_STATED, "T", " ", now, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("organization");
    }

    @Test
    void nullTimestamps_areRejected() {
        assertThatThrownBy(() -> build("id", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.NONE_STATED, "T", "O", null, now))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("createdAt");
        assertThatThrownBy(() -> build("id", SafetyCommitmentType.TRAINING_PAUSE,
                SafetyVerification.SELF_REPORTED, CommitmentEnforcement.NONE_STATED, "T", "O", now, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("updatedAt");
    }
}
