package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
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
 * Public read-only view of the Payer/Prior-Authorization AI Litigation registry.
 *
 * <p>Displays all approved cases (status != PENDING_REVIEW). No authentication
 * required — this page is part of the public archive. Supports optional
 * {@code status}, {@code defendantType}, and {@code sort} query-param filters.
 * Mirrors {@code LiabilityController}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Slf4j
@Controller
@RequestMapping("/payer-litigation")
public class PayerLitigationPublicController {

    private static final String PAGE_DESCRIPTION =
            "A longitudinal record of lawsuits and class actions against health insurers " +
            "and prior-authorization AI vendors over algorithmic coverage and denial decisions " +
            "— including Lokken v. UnitedHealth (nH Predict) and Kisting-Leung v. Cigna (PxDx).";

    private final PayerLitigationPort port;
    private final String baseUrl;

    public PayerLitigationPublicController(PayerLitigationPort port,
                                            @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("PayerLitigationPublicController() | port={}", port.getClass().getSimpleName());
        this.port    = port;
        this.baseUrl = baseUrl;
    }

    @GetMapping
    public String registry(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String defendantType,
            @RequestParam(required = false, defaultValue = "dateDesc") String sort,
            Model model) {
        log.debug("registry() | status={}, defendantType={}, sort={}", status, defendantType, sort);

        List<PayerLitigationEvent> all = port.findAll().stream()
                .filter(c -> c.caseStatus() != PayerCaseStatus.PENDING_REVIEW)
                .collect(Collectors.toList());

        List<PayerLitigationEvent> filtered = all.stream()
                .filter(c -> status        == null || status.isBlank()        || c.caseStatus().name().equals(status))
                .filter(c -> defendantType == null || defendantType.isBlank()
                             || (c.defendantType() != null && c.defendantType().name().equals(defendantType)))
                .sorted(sortComparator(sort))
                .collect(Collectors.toList());

        model.addAttribute("cases",         filtered);
        model.addAttribute("totalCount",    all.size());
        model.addAttribute("caseStatuses",
                Arrays.stream(PayerCaseStatus.values())
                      .filter(s -> s != PayerCaseStatus.PENDING_REVIEW)
                      .collect(Collectors.toList()));
        model.addAttribute("defendantTypes",      DefendantType.values());
        model.addAttribute("activeStatus",        status);
        model.addAttribute("activeDefendantType", defendantType);
        model.addAttribute("sort",                sort);
        model.addAttribute("baseUrl",              baseUrl);
        model.addAttribute("canonicalUrl",         baseUrl + "/payer-litigation");
        model.addAttribute("feedUrl",              baseUrl + "/feed/payer-litigation.xml");
        model.addAttribute("feedTitle",            "Payer AI Litigation Registry");
        model.addAttribute("pageDescription",      PAGE_DESCRIPTION);

        log.debug("registry() | return=payer-litigation-public, displayed={} of {}", filtered.size(), all.size());
        return "payer-litigation-public";
    }

    private Comparator<PayerLitigationEvent> sortComparator(String sort) {
        Comparator<LocalDate> dateOrder = "dateAsc".equals(sort)
                ? Comparator.naturalOrder()
                : Comparator.reverseOrder();
        return Comparator.comparing(
                PayerLitigationEvent::filingDate,
                Comparator.nullsLast(dateOrder));
    }
}
