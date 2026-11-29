package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ClaimVerdict;
import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiCompanyTimeline;
import com.wgblackmon.aihealthcare.domain.service.RoiClaimService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Thymeleaf controller for the ROI Watch dashboard at {@code GET /dashboard/roi}.
 *
 * <p>Displays per-company timelines of COST_CLAIM and OUTCOME_CLAIM records,
 * showing how healthcare AI vendors' ROI assertions evolve over time. Includes
 * verdict distribution, escalation detection, and Chart.js timeline visualization.
 *
 * <p>FREE-tier users see at most {@value #FREE_LIMIT} companies; SUBSCRIBER,
 * DEMO, and ADMIN users see all.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
@Slf4j
@Controller
@RequestMapping("/dashboard/roi")
public class RoiWatchController {

    static final int FREE_LIMIT = 5;

    private static final DateTimeFormatter DISPLAY_FMT =
            DateTimeFormatter.ofPattern("MMM d, yyyy")
                             .withZone(ZoneId.of("America/Chicago"));

    private final RoiClaimService roiClaimService;

    public RoiWatchController(RoiClaimService roiClaimService) {
        log.debug("RoiWatchController() | roiClaimService={}", roiClaimService.getClass().getSimpleName());
        this.roiClaimService = roiClaimService;
    }

    @GetMapping
    public String roiWatch(Model model) {
        log.debug("roiWatch()");

        List<RoiCompanyTimeline> timelines = roiClaimService.getRoiEvolution();
        String tier = (String) model.getAttribute("footerTier");
        boolean fullAccess = !"FREE".equals(tier) && !"FREE_PENDING".equals(tier) && !"ANONYMOUS".equals(tier);

        List<RoiCompanyTimeline> visible = fullAccess ? timelines
                : timelines.subList(0, Math.min(FREE_LIMIT, timelines.size()));

        int totalClaims = 0;
        int totalEvidenceBacked = 0;
        int totalHype = 0;
        int totalContradicted = 0;
        int escalationCount = 0;
        for (RoiCompanyTimeline t : timelines) {
            totalClaims += t.claimCount();
            totalEvidenceBacked += t.evidenceBackedCount();
            totalHype += t.marketingHypeCount();
            totalContradicted += t.contradictedCount();
            if (t.hasEscalation()) escalationCount++;
        }

        model.addAttribute("timelines", visible);
        model.addAttribute("totalCompanies", timelines.size());
        model.addAttribute("totalClaims", totalClaims);
        model.addAttribute("totalEvidenceBacked", totalEvidenceBacked);
        model.addAttribute("totalHype", totalHype);
        model.addAttribute("totalContradicted", totalContradicted);
        model.addAttribute("escalationCount", escalationCount);
        model.addAttribute("fullAccess", fullAccess);
        model.addAttribute("chartData", buildChartData(timelines));
        model.addAttribute("activePage", "roi");

        log.debug("roiWatch() | return=roi-watch, companies={}", visible.size());
        return "roi-watch";
    }

    @GetMapping("/{company}")
    public String roiCompanyDetail(@PathVariable String company, Model model) {
        log.debug("roiCompanyDetail() | company={}", company);

        List<FrontierClaim> claims = roiClaimService.getRoiClaimsByCompany(company);
        if (claims.isEmpty()) {
            log.debug("roiCompanyDetail() | no claims found for company={}", company);
            return "redirect:/dashboard/roi";
        }

        List<Map<String, String>> claimRows = new ArrayList<>();
        for (FrontierClaim c : claims) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("claimId", c.claimId());
            row.put("claimText", c.claimText());
            row.put("claimType", c.claimType().name());
            row.put("verdict", c.verdict().name());
            row.put("detectedAt", DISPLAY_FMT.format(c.detectedAt()));
            row.put("sourceUrl", c.sourceUrl() != null ? c.sourceUrl() : "");
            row.put("sourceTitle", c.sourceTitle() != null ? c.sourceTitle() : "");
            row.put("metric", c.claimedMetric() != null ? c.claimedMetric() : "");
            row.put("value", c.claimedValue() != null ? c.claimedValue() : "");
            row.put("unit", c.claimedUnit() != null ? c.claimedUnit() : "");
            row.put("evidenceNotes", c.evidenceNotes() != null ? c.evidenceNotes() : "");
            row.put("hypeSeverity", c.hypeSeverity() != null ? c.hypeSeverity().name() : "");
            row.put("deploymentContext", c.deploymentContext() != null ? c.deploymentContext().name() : "");
            claimRows.add(row);
        }

        model.addAttribute("company", company);
        model.addAttribute("claims", claimRows);
        model.addAttribute("claimCount", claims.size());
        model.addAttribute("activePage", "roi");

        log.debug("roiCompanyDetail() | return=roi-company-detail, claims={}", claims.size());
        return "roi-company-detail";
    }

    private Map<String, Object> buildChartData(List<RoiCompanyTimeline> timelines) {
        List<String> labels = new ArrayList<>();
        List<Integer> claimCounts = new ArrayList<>();
        List<Integer> hypeCounts = new ArrayList<>();
        List<Integer> evidenceCounts = new ArrayList<>();

        int limit = Math.min(10, timelines.size());
        for (int i = 0; i < limit; i++) {
            RoiCompanyTimeline t = timelines.get(i);
            labels.add(t.company());
            claimCounts.add(t.claimCount());
            hypeCounts.add(t.marketingHypeCount());
            evidenceCounts.add(t.evidenceBackedCount());
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("labels", labels);
        data.put("claimCounts", claimCounts);
        data.put("hypeCounts", hypeCounts);
        data.put("evidenceCounts", evidenceCounts);
        return data;
    }
}
