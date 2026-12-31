package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CampaignTrafficReport;
import com.wgblackmon.aihealthcare.domain.service.CampaignTrafficService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Admin page showing visits that arrived through UTM-tagged links (for example LinkedIn posts).
 *
 * <p>Serves {@code /admin/campaign-traffic}, protected by the existing {@code /admin/**} ADMIN-role
 * rule in SecurityConfig. Read-only: it shows a stacked daily chart by page plus a table of the
 * same counts. All counting logic lives in {@link CampaignTrafficService}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Slf4j
@Controller
@RequestMapping("/admin/campaign-traffic")
public class CampaignTrafficController {

    private static final int DEFAULT_DAYS = 30;

    private final CampaignTrafficService service;

    public CampaignTrafficController(CampaignTrafficService service) {
        log.debug("CampaignTrafficController() | service={}", service.getClass().getSimpleName());
        this.service = service;
    }

    /** Show the chart and table for the last {@code days} days (default 30, clamped 1 to 365). */
    @GetMapping
    public String view(@RequestParam(defaultValue = "" + DEFAULT_DAYS) int days, Model model) {
        log.debug("view() | days={}", days);
        CampaignTrafficReport report = service.report(days);
        model.addAttribute("report", report);
        model.addAttribute("windows", new int[] {7, 30, 90});
        log.debug("view() | return=campaign-traffic, total={}", report.total());
        return "campaign-traffic";
    }
}
