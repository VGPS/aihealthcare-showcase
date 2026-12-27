package com.wgblackmon.aihealthcare.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookUrlPolicy}. Every address is an IP literal, so no DNS or
 * network access happens and the tests are deterministic.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-27
 * @updated 2026-12-27
 */
class WebhookUrlPolicyTest {

    private static boolean disallowed(String literal) throws Exception {
        return WebhookUrlPolicy.isDisallowedAddress(InetAddress.getByName(literal));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "127.0.0.1", "::1", "::ffff:127.0.0.1",
            "::127.0.0.1",          // IPv4-compatible loopback: the 2026-12-23 bypass
            "::10.0.0.5",           // IPv4-compatible private
            "::8.8.8.8",            // IPv4-compatible, deprecated form never allowed
            "10.0.0.1", "172.16.0.1", "172.31.255.255", "192.168.1.1",
            "169.254.169.254",      // cloud metadata
            "fe80::1", "fd00::1", "fc00::1", // link-local and unique-local IPv6
            "100.64.0.1", "100.100.100.100", "100.127.255.255", // carrier-grade NAT / Tailscale-style
            "0.0.0.0", "0.1.2.3",
            "224.0.0.1", "ff02::1",
            "64:ff9b::7f00:1",      // NAT64 wrapping 127.0.0.1
            "2002:7f00:1::1"        // 6to4 wrapping 127.0.0.1
    })
    void internalAddresses_areDisallowed(String literal) throws Exception {
        assertThat(disallowed(literal)).as(literal).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "8.8.8.8", "93.184.216.34", "172.32.0.1", "100.63.255.255", "100.128.0.1", "100.61.13.237", // last one: this EC2 host, a public address
            "2606:4700:10::ac42:93f3", "64:ff9b::808:808" // NAT64 wrapping public 8.8.8.8
    })
    void publicAddresses_areAllowed(String literal) throws Exception {
        assertThat(disallowed(literal)).as(literal).isFalse();
    }

    @Test
    void rejectionReason_blocksTheBypassUrlsFoundBySecurityTesting() {
        assertThat(WebhookUrlPolicy.rejectionReason("https://[::127.0.0.1]:22/x"))
                .isEqualTo("Webhook URL must not resolve to a private or loopback address");
        assertThat(WebhookUrlPolicy.rejectionReason("https://[::127.0.0.1]:8081/x")).isNotNull();
        assertThat(WebhookUrlPolicy.rejectionReason("https://[::1]:443/x")).isNotNull();
        assertThat(WebhookUrlPolicy.rejectionReason("https://[::ffff:127.0.0.1]/x")).isNotNull();
        assertThat(WebhookUrlPolicy.rejectionReason("https://169.254.169.254/latest/meta-data")).isNotNull();
        assertThat(WebhookUrlPolicy.rejectionReason("https://100.100.100.100/x")).isNotNull();
    }

    @Test
    void rejectionReason_requiresHttpsAndAHost() {
        assertThat(WebhookUrlPolicy.rejectionReason("http://8.8.8.8/x")).isEqualTo("Webhook URL must use HTTPS");
        assertThat(WebhookUrlPolicy.rejectionReason("ftp://8.8.8.8/x")).isEqualTo("Webhook URL must use HTTPS");
        assertThat(WebhookUrlPolicy.rejectionReason("/relative")).isEqualTo("Webhook URL must use HTTPS");
        assertThat(WebhookUrlPolicy.rejectionReason("https:///nohost")).isEqualTo("Webhook URL has no host");
        assertThat(WebhookUrlPolicy.rejectionReason("not a url at all")).startsWith("Invalid webhook URL");
    }

    @Test
    void rejectionReason_allowsPublicHttpsLiteral() {
        assertThat(WebhookUrlPolicy.rejectionReason("https://8.8.8.8/hook")).isNull();
        assertThat(WebhookUrlPolicy.rejectionReason("https://[2606:4700:10::ac42:93f3]/hook")).isNull();
    }

    @Test
    void rejectionReason_userinfoTrickUsesTheRealHost() {
        // "127.0.0.1@8.8.8.8" connects to 8.8.8.8, so it is allowed; "8.8.8.8@127.0.0.1" connects to loopback.
        assertThat(WebhookUrlPolicy.rejectionReason("https://127.0.0.1@8.8.8.8/x")).isNull();
        assertThat(WebhookUrlPolicy.rejectionReason("https://8.8.8.8@127.0.0.1/x")).isNotNull();
    }
}
