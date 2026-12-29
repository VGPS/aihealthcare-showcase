package com.wgblackmon.aihealthcare.domain.service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Speed-bump anti-bot check for public forms (FOLLOW-1): a signed "form was shown at" timestamp.
 *
 * <p>The page embeds {@link #issue(Instant)} in a hidden field. On submit, {@link #check} accepts
 * the token only if its signature is ours, and it is between {@link #MIN_AGE} and {@link #MAX_AGE}
 * old. A script that posts straight away, replays an old token or invents one is refused. This is
 * deliberately weak on its own: a script can wait three seconds. It needs no third-party service,
 * no cookie and no JavaScript, and it sits beside the honeypot, the rate limits and the caps.
 *
 * <p>The key lives in memory only, so every restart invalidates open forms (the visitor is asked
 * to reload the page). Pure JDK, no framework types.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public class FormTimeTrap {

    /** Outcome of checking a submitted token. */
    public enum Result { VALID, TOO_FAST, EXPIRED, INVALID }

    private static final DomainLogger log = new DomainLogger(FormTimeTrap.class);

    static final Duration MIN_AGE = Duration.ofSeconds(3);
    static final Duration MAX_AGE = Duration.ofHours(2);
    private static final String HMAC = "HmacSHA256";

    private final byte[] secret;

    public FormTimeTrap(byte[] secret) {
        if (secret == null || secret.length < 16) {
            throw new IllegalArgumentException("secret must be at least 16 bytes");
        }
        this.secret = secret.clone();
    }

    /** Creates the hidden-field value for a form shown at {@code now}: {@code epochSeconds.signature}. */
    public String issue(Instant now) {
        String stamp = Long.toString(now.getEpochSecond());
        String token = stamp + "." + sign(stamp);
        log.debug("issue() | return=[token]");
        return token;
    }

    /** Checks a submitted token against the current time. Never throws. */
    public Result check(String token, Instant now) {
        log.debug("check() | token=[REDACTED]");
        Result result = evaluate(token, now);
        log.debug("check() | return={}", result);
        return result;
    }

    private Result evaluate(String token, Instant now) {
        if (token == null) {
            return Result.INVALID;
        }
        int dot = token.indexOf('.');
        if (dot <= 0 || dot == token.length() - 1) {
            return Result.INVALID;
        }
        String stamp = token.substring(0, dot);
        String signature = token.substring(dot + 1);
        long issuedAt;
        try {
            issuedAt = Long.parseLong(stamp);
        } catch (NumberFormatException ex) {
            return Result.INVALID;
        }
        boolean signatureOk = MessageDigest.isEqual(
                sign(stamp).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
        if (!signatureOk) {
            return Result.INVALID;
        }
        Duration age = Duration.between(Instant.ofEpochSecond(issuedAt), now);
        if (age.compareTo(MIN_AGE) < 0) {
            return Result.TOO_FAST;
        }
        if (age.compareTo(MAX_AGE) > 0) {
            return Result.EXPIRED;
        }
        return Result.VALID;
    }

    private String sign(String stamp) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(secret, HMAC));
            return HexFormat.of().formatHex(mac.doFinal(stamp.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC unavailable", ex);
        }
    }
}
