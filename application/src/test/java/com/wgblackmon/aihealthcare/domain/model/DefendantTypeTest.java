package com.wgblackmon.aihealthcare.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Enum coverage test for {@link DefendantType}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-03
 * @updated 2026-12-03
 */
class DefendantTypeTest {

    @Test
    void allValues_arePresent() {
        assertThat(DefendantType.values()).containsExactlyInAnyOrder(
                DefendantType.VENDOR,
                DefendantType.HEALTH_SYSTEM,
                DefendantType.INDIVIDUAL_CLINICIAN,
                DefendantType.PAYER,
                DefendantType.PAYER_SUBSIDIARY,
                DefendantType.OTHER
        );
    }

    @Test
    void valueOf_roundTrips() {
        for (DefendantType d : DefendantType.values()) {
            assertThat(DefendantType.valueOf(d.name())).isEqualTo(d);
        }
    }

    @Test
    void displayName_isHumanReadable() {
        assertThat(DefendantType.INDIVIDUAL_CLINICIAN.displayName()).isEqualTo("Individual Clinician");
        assertThat(DefendantType.HEALTH_SYSTEM.displayName()).isEqualTo("Health System");
    }
}
