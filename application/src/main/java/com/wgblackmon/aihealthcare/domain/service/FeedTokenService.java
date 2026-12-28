package com.wgblackmon.aihealthcare.domain.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Creates and hashes the per-user feed tokens used in registry feed URLs (RSS-1).
 *
 * A token is 32 random bytes (256 bits) in URL-safe Base64, so guessing one is not feasible.
 * Only the SHA-256 hash is stored; the plain token is shown to the user once. Pure Java.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public final class FeedTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private FeedTokenService() {
    }

    /** A new random token, 43 URL-safe characters. */
    public static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 of the token as lower-case hex (64 characters). */
    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
