package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HealthcareAiCompanyClassifier#classifyDefendantType}.
 *
 * <p>Verifies payer/subsidiary keyword matching is case-insensitive and that
 * unrelated companies are left unclassified (null, not a VENDOR guess).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
class HealthcareAiCompanyClassifierTest {

    private final HealthcareAiCompanyClassifier classifier = new HealthcareAiCompanyClassifier();

    @Test
    void classifyDefendantType_knownPayer_returnsPayer() {
        assertThat(classifier.classifyDefendantType("UnitedHealth Group")).isEqualTo(DefendantType.PAYER);
        assertThat(classifier.classifyDefendantType("Cigna")).isEqualTo(DefendantType.PAYER);
        assertThat(classifier.classifyDefendantType("cvs health")).isEqualTo(DefendantType.PAYER);
    }

    @Test
    void classifyDefendantType_knownPayerSubsidiary_returnsPayerSubsidiary() {
        assertThat(classifier.classifyDefendantType("naviHealth")).isEqualTo(DefendantType.PAYER_SUBSIDIARY);
    }

    @Test
    void classifyDefendantType_unrelatedCompany_returnsNull() {
        assertThat(classifier.classifyDefendantType("Tempus AI")).isNull();
        assertThat(classifier.classifyDefendantType("Cohere Health")).isNull();
    }

    @Test
    void classifyDefendantType_nullName_returnsNull() {
        assertThat(classifier.classifyDefendantType(null)).isNull();
    }
}
