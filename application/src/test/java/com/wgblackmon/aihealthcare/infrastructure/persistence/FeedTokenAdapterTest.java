package com.wgblackmon.aihealthcare.infrastructure.persistence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Persistence tests for {@link FeedTokenAdapter} (RSS-1). Uses unique emails and hashes so rows
 * in the shared test database never collide.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@DataJpaTest
class FeedTokenAdapterTest {

    @Autowired
    private FeedTokenRepository repository;

    private FeedTokenAdapter adapter;
    private String email;
    private String hashA;
    private String hashB;

    @BeforeEach
    void setUp() {
        adapter = new FeedTokenAdapter(repository);
        String id = UUID.randomUUID().toString().replace("-", "");
        email = "feedtest-" + id + "@example.test";
        hashA = ("a" + id + "0".repeat(31)).substring(0, 64);
        hashB = ("b" + id + "0".repeat(31)).substring(0, 64);
    }

    @Test
    void storedHashFindsItsOwner() {
        adapter.replace(email, hashA);

        assertThat(adapter.findEmailByTokenHash(hashA)).contains(email);
        assertThat(adapter.exists(email)).isTrue();
    }

    @Test
    void replacingStopsTheOldTokenWorking() {
        adapter.replace(email, hashA);
        adapter.replace(email, hashB);

        assertThat(adapter.findEmailByTokenHash(hashA)).isEmpty();
        assertThat(adapter.findEmailByTokenHash(hashB)).contains(email);
    }

    @Test
    void revokeRemovesTheToken() {
        adapter.replace(email, hashA);
        adapter.revoke(email);

        assertThat(adapter.exists(email)).isFalse();
        assertThat(adapter.findEmailByTokenHash(hashA)).isEmpty();
        adapter.revoke(email);
    }
}
