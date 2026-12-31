package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CommitmentEnforcement;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitmentType;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.SafetyCommitmentPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Public read-only view of the Safety Commitment Tracker (SC-1).
 *
 * <p>Lists every published commitment (verification other than PENDING_REVIEW) with
 * optional {@code type}, {@code verification}, {@code enforcement} and {@code sort}
 * query-param filters. No authentication required, same posture as the Liability and
 * Workforce Displacement registries. Contains no business logic beyond filtering.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Slf4j
@Controller
@RequestMapping("/safety-commitments")
public class SafetyCommitmentPublicController {

    private static final String PAGE_DESCRIPTION =
            "A record of public AI safety commitments by developers, vendors and health organizations, " +
            "showing whether anyone outside the organization has checked each one and what enforces it.";

    private final SafetyCommitmentPort port;
    private final String baseUrl;

    public SafetyCommitmentPublicController(SafetyCommitmentPort port,
                                            @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("SafetyCommitmentPublicController() | port={}", port.getClass().getSimpleName());
        this.port    = port;
        this.baseUrl = baseUrl;
    }

    @GetMapping
    public String registry(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String verification,
            @RequestParam(required = false) String enforcement,
            @RequestParam(required = false, defaultValue = "dateDesc") String sort,
            Model model) {
        log.debug("registry() | type={}, verification={}, enforcement={}, sort={}",
                  type, verification, enforcement, sort);

        List<SafetyCommitment> all = port.findAll().stream()
                .filter(c -> c.verification() != SafetyVerification.PENDING_REVIEW)
                .collect(Collectors.toList());

        List<SafetyCommitment> filtered = all.stream()
                .filter(c -> type        == null || type.isBlank()        || c.commitmentType().name().equals(type))
                .filter(c -> verification == null || verification.isBlank() || c.verification().name().equals(verification))
                .filter(c -> enforcement == null || enforcement.isBlank() || c.enforcement().name().equals(enforcement))
                .sorted(sortComparator(sort))
                .collect(Collectors.toList());

        model.addAttribute("commitments",    filtered);
        model.addAttribute("totalCount",     all.size());
        model.addAttribute("types",          SafetyCommitmentType.values());
        model.addAttribute("verifications",
                Arrays.stream(SafetyVerification.values())
                      .filter(v -> v != SafetyVerification.PENDING_REVIEW)
                      .collect(Collectors.toList()));
        model.addAttribute("enforcements",   CommitmentEnforcement.values());
        model.addAttribute("activeType",         type);
        model.addAttribute("activeVerification", verification);
        model.addAttribute("activeEnforcement",  enforcement);
        model.addAttribute("sort",               sort);
        model.addAttribute("baseUrl",            baseUrl);
        model.addAttribute("canonicalUrl",       baseUrl + "/safety-commitments");
        model.addAttribute("pageDescription",    PAGE_DESCRIPTION);

        log.debug("registry() | return=safety-commitments-public, displayed={} of {}", filtered.size(), all.size());
        return "safety-commitments-public";
    }

    private Comparator<SafetyCommitment> sortComparator(String sort) {
        Comparator<LocalDate> dateOrder = "dateAsc".equals(sort)
                ? Comparator.naturalOrder()
                : Comparator.reverseOrder();
        return Comparator.comparing(
                SafetyCommitment::commitmentDate,
                Comparator.nullsLast(dateOrder));
    }
}
