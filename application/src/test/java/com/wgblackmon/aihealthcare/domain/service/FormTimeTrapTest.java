package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.service.FormTimeTrap.Result;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FormTimeTrap}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
class FormTimeTrapTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes();
    private final FormTimeTrap trap = new FormTimeTrap(KEY);
    private final Instant shown = Instant.parse("2026-12-29T12:00:00Z");

    @Test
    void check_afterMinimumAge_isValid() {
        String token = trap.issue(shown);

        assertThat(trap.check(token, shown.plusSeconds(10))).isEqualTo(Result.VALID);
        assertThat(trap.check(token, shown.plus(FormTimeTrap.MIN_AGE))).isEqualTo(Result.VALID);
    }

    @Test
    void check_submittedAtOnce_isTooFast() {
        String token = trap.issue(shown);

        assertThat(trap.check(token, shown)).isEqualTo(Result.TOO_FAST);
        assertThat(trap.check(token, shown.plusSeconds(2))).isEqualTo(Result.TOO_FAST);
    }

    @Test
    void check_clockBeforeIssueTime_isTooFastNotAnError() {
        assertThat(trap.check(trap.issue(shown), shown.minusSeconds(30))).isEqualTo(Result.TOO_FAST);
    }

    @Test
    void check_tooOld_isExpired() {
        String token = trap.issue(shown);

        assertThat(trap.check(token, shown.plus(FormTimeTrap.MAX_AGE).plusSeconds(1))).isEqualTo(Result.EXPIRED);
        assertThat(trap.check(token, shown.plus(FormTimeTrap.MAX_AGE))).isEqualTo(Result.VALID);
    }

    @Test
    void check_forgedOrMalformedTokens_areInvalid() {
        String good = trap.issue(shown);
        String stamp = good.substring(0, good.indexOf('.'));
        Instant later = shown.plus(Duration.ofMinutes(5));

        assertThat(trap.check(null, later)).isEqualTo(Result.INVALID);
        assertThat(trap.check("", later)).isEqualTo(Result.INVALID);
        assertThat(trap.check("garbage", later)).isEqualTo(Result.INVALID);
        assertThat(trap.check("abc.def", later)).isEqualTo(Result.INVALID);
        assertThat(trap.check(stamp + ".", later)).isEqualTo(Result.INVALID);
        assertThat(trap.check("." + good.substring(good.indexOf('.') + 1), later)).isEqualTo(Result.INVALID);
        // Correct signature, but for a different timestamp: an attacker cannot back-date a token.
        long earlier = Long.parseLong(stamp) - 3600;
        assertThat(trap.check(earlier + good.substring(good.indexOf('.')), later)).isEqualTo(Result.INVALID);
        // Flipped signature character.
        String flipped = good.substring(0, good.length() - 1) + (good.endsWith("0") ? "1" : "0");
        assertThat(trap.check(flipped, later)).isEqualTo(Result.INVALID);
    }

    @Test
    void check_tokenFromAnotherKey_isInvalid() {
        FormTimeTrap other = new FormTimeTrap("ffffffffffffffffffffffffffffffff".getBytes());

        assertThat(trap.check(other.issue(shown), shown.plusSeconds(10))).isEqualTo(Result.INVALID);
    }

    @Test
    void constructor_rejectsShortOrMissingSecret() {
        assertThatThrownBy(() -> new FormTimeTrap(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FormTimeTrap(new byte[8])).isInstanceOf(IllegalArgumentException.class);
    }
}
