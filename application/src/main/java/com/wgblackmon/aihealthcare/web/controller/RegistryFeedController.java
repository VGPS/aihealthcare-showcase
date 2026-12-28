package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.FeedChannel;
import com.wgblackmon.aihealthcare.domain.model.FeedEntry;
import com.wgblackmon.aihealthcare.domain.port.outbound.FeedWriterPort;
import com.wgblackmon.aihealthcare.domain.service.RegistryFeedService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Duration;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

/**
 * Public Atom feeds for the three registries (RSS-1): liability, payer litigation and
 * workforce displacement. Three separate feeds, never merged.
 *
 * Subscriber-level: login required (SecurityConfig) and FREE tiers get 403, so the registry data
 * cannot be bulk-copied by anonymous clients.
 *
 * Each response is cacheable for 10 minutes and carries an ETag (hash of the body) and a
 * Last-Modified (newest entry), so feed readers that re-ask get a 304 with no body.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@RestController
public class RegistryFeedController {

    private static final MediaType ATOM = MediaType.parseMediaType("application/atom+xml;charset=UTF-8");

    private final RegistryFeedService feedService;
    private final FeedWriterPort feedWriter;
    private final TierResolver tierResolver;

    public RegistryFeedController(RegistryFeedService feedService, FeedWriterPort feedWriter,
                                  TierResolver tierResolver) {
        this.feedService = feedService;
        this.feedWriter = feedWriter;
        this.tierResolver = tierResolver;
    }

    @GetMapping("/feed/liability.xml")
    public ResponseEntity<String> liability(WebRequest request, Principal principal) {
        log.debug("liability() | request={}", request.getDescription(false));
        return respond(request, principal, feedService.liabilityChannel(), feedService.liabilityEntries());
    }

    @GetMapping("/feed/payer-litigation.xml")
    public ResponseEntity<String> payerLitigation(WebRequest request, Principal principal) {
        log.debug("payerLitigation() | request={}", request.getDescription(false));
        return respond(request, principal, feedService.payerLitigationChannel(), feedService.payerLitigationEntries());
    }

    @GetMapping("/feed/workforce-displacement.xml")
    public ResponseEntity<String> workforceDisplacement(WebRequest request, Principal principal) {
        log.debug("workforceDisplacement() | request={}", request.getDescription(false));
        return respond(request, principal, feedService.workforceDisplacementChannel(),
                feedService.workforceDisplacementEntries());
    }

    private ResponseEntity<String> respond(WebRequest request, Principal principal, FeedChannel channel,
                                           List<FeedEntry> entries) {
        if (!tierResolver.hasFullAccess(principal)) {
            log.debug("respond() | return=403 (subscriber feature) for {}", channel.id());
            return ResponseEntity.status(403).build();
        }
        String xml = feedWriter.writeAtom(channel, entries);
        String etag = "\"" + sha256Prefix(xml) + "\"";
        long lastModified = entries.stream().map(FeedEntry::updated).max(Comparator.naturalOrder())
                .map(java.time.Instant::toEpochMilli).orElse(0L);
        if (request.checkNotModified(etag, lastModified)) {
            log.debug("respond() | return=304 for {}", channel.id());
            return null;
        }
        ResponseEntity<String> result = ResponseEntity.ok()
                .contentType(ATOM)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic())
                .eTag(etag)
                .lastModified(lastModified)
                .body(xml);
        log.debug("respond() | return=200 for {} ({} entries)", channel.id(), entries.size());
        return result;
    }

    private static String sha256Prefix(String text) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
