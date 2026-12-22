package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.Company;
import com.wgblackmon.aihealthcare.domain.service.LogSanitizer;
import com.wgblackmon.aihealthcare.domain.model.CompanyDiscoveryResult;
import com.wgblackmon.aihealthcare.domain.model.SubscriptionTier;
import com.wgblackmon.aihealthcare.domain.port.inbound.DiscoverCompaniesUseCase;
import com.wgblackmon.aihealthcare.web.dto.CompanyDiscoveryResponse;
import com.wgblackmon.aihealthcare.web.dto.CompanyResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST controller for triggering the AI-healthcare startup company
 * discovery pipeline and retrieving results.
 *
 * <p>Exposes a POST endpoint that scrapes YC and TopStartups.io,
 * classifies companies, deduplicates, persists as articles, and
 * returns the categorized company list with newsletter markdown.
 *
 * <p>This is a <strong>Subscriber-only</strong> feature, gated on the tier of the
 * authenticated caller; non-qualifying tiers are rejected with HTTP 403.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-06-07
 * @updated 2026-12-22 — tier is resolved from the authenticated
 *          {@link Principal}, not a client-supplied {@code X-Subscriber-Email}
 *          header (the header let any caller claim another subscriber's tier
 *          to pass this gate).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/companies")
public class CompanyDiscoveryController {

    private final DiscoverCompaniesUseCase discoverCompaniesUseCase;
    private final TierResolver tierResolver;

    public CompanyDiscoveryController(DiscoverCompaniesUseCase discoverCompaniesUseCase,
                                      TierResolver tierResolver) {
        this.discoverCompaniesUseCase = discoverCompaniesUseCase;
        this.tierResolver = tierResolver;
        log.debug("CompanyDiscoveryController() | discoverCompaniesUseCase={}, tierResolver={}",
                discoverCompaniesUseCase.getClass().getSimpleName(),
                tierResolver.getClass().getSimpleName());
        log.debug("CompanyDiscoveryController() | return=void");
    }

    /**
     * Triggers the full company discovery pipeline.
     *
     * <p>Requires a SUBSCRIBER-tier (or above) caller, resolved from the
     * authenticated principal.
     *
     * @param principal the authenticated caller, used for tier gating
     * @return discovery result with companies, markdown, and summary counts
     */
    @PostMapping("/discover")
    public ResponseEntity<?> discover(Principal principal) {
        log.debug("discover() | principal={}", principal != null ? principal.getName() : "null");

        // Tier gating — SUBSCRIBER and ENTERPRISE
        SubscriptionTier tier = tierResolver.resolveTier(principal);
        if (tier == SubscriptionTier.FREE || tier == SubscriptionTier.FREE_PENDING
                || tier == SubscriptionTier.DEMO) {
            log.warn("discover() | access denied — tier={} for principal={}", tier,
                    principal != null ? LogSanitizer.maskEmail(principal.getName()) : "null");
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", "Company discovery is a Subscriber-only feature");
            body.put("tier", tier.name());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
        }

        CompanyDiscoveryResult result = discoverCompaniesUseCase.discover();

        List<CompanyResponse> companyDtos = new ArrayList<>();
        for (Company c : result.companies()) {
            companyDtos.add(new CompanyResponse(
                    c.name(),
                    c.source(),
                    c.url(),
                    c.companySite(),
                    c.description(),
                    c.tags().scribe(),
                    c.tags().agent(),
                    c.tags().imaging(),
                    c.tags().rcm(),
                    c.tags().infra(),
                    c.isAI(),
                    c.isHealth()
            ));
        }

        CompanyDiscoveryResponse response = new CompanyDiscoveryResponse(
                companyDtos,
                result.markdown(),
                result.totalScraped(),
                result.afterDedup(),
                result.aiHealthFiltered()
        );

        log.debug("discover() | return totalScraped={}, afterDedup={}, aiHealthFiltered={}",
                result.totalScraped(), result.afterDedup(), result.aiHealthFiltered());
        return ResponseEntity.ok(response);
    }

}
