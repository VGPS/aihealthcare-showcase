package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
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
 * Public read-only view of the Workforce Displacement Tracker (WF-1).
 *
 * <p>Displays all approved events (status != PENDING_REVIEW) — layoffs,
 * offshoring moves, and AI-automation job cuts reported in the healthcare /
 * health-insurance sector. No authentication required — this page is part
 * of the public archive, same posture as the Liability Registry and Payer
 * Litigation registry. Supports optional {@code type}, {@code status},
 * {@code functionAffected}, and {@code sort} query-param filters.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Controller
@RequestMapping("/workforce-displacement")
public class WorkforceDisplacementPublicController {

    private static final String PAGE_DESCRIPTION =
            "A longitudinal record of layoffs, offshoring moves, and AI-automation job cuts " +
            "reported in the healthcare and health-insurance sector. Updated as new events are reported.";

    private final WorkforceDisplacementPort port;
    private final String baseUrl;

    public WorkforceDisplacementPublicController(WorkforceDisplacementPort port,
                                                  @Value("${aihealthcare.base-url}") String baseUrl) {
        log.debug("WorkforceDisplacementPublicController() | port={}", port.getClass().getSimpleName());
        this.port    = port;
        this.baseUrl = baseUrl;
    }

    @GetMapping
    public String registry(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String functionAffected,
            @RequestParam(required = false, defaultValue = "dateDesc") String sort,
            Model model) {
        log.debug("registry() | type={}, status={}, functionAffected={}, sort={}",
                  type, status, functionAffected, sort);

        List<WorkforceDisplacementEvent> all = port.findAll().stream()
                .filter(e -> e.status() != WorkforceEventStatus.PENDING_REVIEW)
                .collect(Collectors.toList());

        List<String> functions = all.stream()
                .map(WorkforceDisplacementEvent::functionAffected)
                .filter(f -> f != null && !f.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        List<WorkforceDisplacementEvent> filtered = all.stream()
                .filter(e -> type             == null || type.isBlank()             || e.eventType().name().equals(type))
                .filter(e -> status           == null || status.isBlank()           || e.status().name().equals(status))
                .filter(e -> functionAffected == null || functionAffected.isBlank()
                             || functionAffected.equals(e.functionAffected()))
                .sorted(sortComparator(sort))
                .collect(Collectors.toList());

        model.addAttribute("events",      filtered);
        model.addAttribute("totalCount",  all.size());
        model.addAttribute("eventTypes",  WorkforceEventType.values());
        model.addAttribute("statuses",
                Arrays.stream(WorkforceEventStatus.values())
                      .filter(s -> s != WorkforceEventStatus.PENDING_REVIEW)
                      .collect(Collectors.toList()));
        model.addAttribute("functions",        functions);
        model.addAttribute("activeType",       type);
        model.addAttribute("activeStatus",     status);
        model.addAttribute("activeFunction",   functionAffected);
        model.addAttribute("sort",             sort);
        model.addAttribute("baseUrl",          baseUrl);
        model.addAttribute("canonicalUrl",     baseUrl + "/workforce-displacement");
        model.addAttribute("feedUrl",          baseUrl + "/feed/workforce-displacement.xml");
        model.addAttribute("feedTitle",        "Workforce Displacement Tracker");
        model.addAttribute("pageDescription",  PAGE_DESCRIPTION);

        log.debug("registry() | return=workforce-displacement-public, displayed={} of {}", filtered.size(), all.size());
        return "workforce-displacement-public";
    }

    private Comparator<WorkforceDisplacementEvent> sortComparator(String sort) {
        Comparator<LocalDate> dateOrder = "dateAsc".equals(sort)
                ? Comparator.naturalOrder()
                : Comparator.reverseOrder();
        return Comparator.comparing(
                WorkforceDisplacementEvent::eventDate,
                Comparator.nullsLast(dateOrder));
    }
}
