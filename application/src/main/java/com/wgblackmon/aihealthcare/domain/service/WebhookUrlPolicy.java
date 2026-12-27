package com.wgblackmon.aihealthcare.domain.service;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;

/**
 * Decides whether a user-supplied webhook URL may be stored and called.
 *
 * A webhook makes the server send an HTTP request to an address the user chose, so an
 * unchecked URL lets a caller probe the host's own services, the cloud metadata endpoint
 * and the private network (server-side request forgery). This policy requires HTTPS and
 * rejects any host that resolves to an internal address.
 *
 * Java's built-in {@code isLoopbackAddress()/isSiteLocalAddress()/...} checks miss several
 * forms that still reach internal services, which an admin security test found on
 * 2026-12-23: the deprecated IPv4-compatible IPv6 form of loopback ({@code ::127.0.0.1}),
 * IPv6 unique-local addresses ({@code fc00::/7}), the carrier-grade NAT range
 * ({@code 100.64.0.0/10}, used by Tailscale and some cloud networks) and "this network"
 * ({@code 0.0.0.0/8}). IPv6 forms that embed an IPv4 address (IPv4-compatible, NAT64
 * {@code 64:ff9b::/96}, 6to4 {@code 2002::/16}) are judged by the address they embed.
 *
 * This class checks the address at the moment of the call only. It does not stop a DNS
 * name that later re-resolves to an internal address, and it does not follow redirects.
 * Pure JDK: no Spring, no logging, no network access except the DNS lookup in
 * {@link #rejectionReason(String)}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-27
 * @updated 2026-12-27
 */
public final class WebhookUrlPolicy {

    private WebhookUrlPolicy() {
    }

    /**
     * Returns why the URL is not allowed, or {@code null} when it is acceptable.
     * Resolves the host via DNS (or parses it when it is an IP literal).
     */
    public static String rejectionReason(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            if (scheme == null || !scheme.equals("https")) {
                return "Webhook URL must use HTTPS";
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return "Webhook URL has no host";
            }
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (isDisallowedAddress(addr)) {
                    return "Webhook URL must not resolve to a private or loopback address";
                }
            }
        } catch (Exception e) {
            return "Invalid webhook URL: " + e.getMessage();
        }
        return null;
    }

    /** True when the address is loopback, private, link-local, multicast, or otherwise internal. */
    public static boolean isDisallowedAddress(InetAddress addr) {
        if (addr.isLoopbackAddress() || addr.isAnyLocalAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
            return true;
        }
        byte[] b = addr.getAddress();
        if (addr instanceof Inet4Address) {
            return isDisallowedIpv4(b[0] & 0xFF, b[1] & 0xFF);
        }
        if (addr instanceof Inet6Address) {
            if ((b[0] & 0xFE) == 0xFC) {
                return true; // unique local fc00::/7 (Java only knows the deprecated fec0::/10)
            }
            if (allZero(b, 0, 12)) {
                return true; // IPv4-compatible ::a.b.c.d, deprecated; never legitimate for a webhook
            }
            if (b[0] == 0x00 && b[1] == 0x64 && (b[2] & 0xFF) == 0xFF && (b[3] & 0xFF) == 0x9B
                    && allZero(b, 4, 12)) {
                return isDisallowedIpv4(b[12] & 0xFF, b[13] & 0xFF); // NAT64 64:ff9b::/96
            }
            if ((b[0] & 0xFF) == 0x20 && b[1] == 0x02) {
                return isDisallowedIpv4(b[2] & 0xFF, b[3] & 0xFF); // 6to4 2002::/16 embeds the IPv4
            }
        }
        return false;
    }

    private static boolean isDisallowedIpv4(int first, int second) {
        if (first == 0) {
            return true; // 0.0.0.0/8
        }
        if (first == 100 && (second & 0xC0) == 64) {
            return true; // 100.64.0.0/10 carrier-grade NAT (Tailscale-style addresses)
        }
        if (first == 127 || first == 10) {
            return true;
        }
        if (first == 169 && second == 254) {
            return true; // link-local incl. cloud metadata 169.254.169.254
        }
        if (first == 172 && (second & 0xF0) == 16) {
            return true;
        }
        return first == 192 && second == 168;
    }

    private static boolean allZero(byte[] bytes, int from, int toExclusive) {
        for (int i = from; i < toExclusive; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        return true;
    }
}
