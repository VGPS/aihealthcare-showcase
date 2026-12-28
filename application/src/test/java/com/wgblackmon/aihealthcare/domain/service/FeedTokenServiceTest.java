package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link FeedTokenService} (RSS-1).
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class FeedTokenServiceTest {

    @Test
    void tokensAreLongUrlSafeAndDifferent() {
        String a = FeedTokenService.newToken();
        String b = FeedTokenService.newToken();

        assertThat(a).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void hashIsStableSha256Hex() {
        assertThat(FeedTokenService.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(FeedTokenService.hash("abc")).isEqualTo(FeedTokenService.hash("abc"));
    }
}
