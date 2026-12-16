package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventType;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Admin controller for the Workforce Displacement Tracker (WF-1).
 *
 * <p>Provides CRUD endpoints at {@code /admin/workforce-displacement} for manually
 * seeding and maintaining {@link WorkforceDisplacementEvent} records. All routes are
 * protected by the existing {@code /admin/**} ADMIN-role rule in SecurityConfig — no
 * additional security configuration is required. Mirrors {@code LiabilityTrackerController}.
 *
 * <p>Each event row in the list view includes up to 5 related harvested articles
 * matched by the event's {@code company} name, surfaced via
 * {@link WorkforceDisplacementPort#findRelatedArticles} at zero LLM cost.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Slf4j
@Controller
@RequestMapping("/admin/workforce-displacement")
public class WorkforceDisplacementController {

    private static final int RELATED_ARTICLE_LIMIT = 5;

    private final WorkforceDisplacementPort port;

    public WorkforceDisplacementController(WorkforceDisplacementPort port) {
        log.debug("WorkforceDisplacementController() | port={}", port.getClass().getSimpleName());
        this.port = port;
    }

    /**
     * List all events, split into pending-review queue and published registry.
     */
    @GetMapping
    public String list(Model model) {
        log.debug("list()");
        List<WorkforceDisplacementEvent> pending = port.findByStatus(WorkforceEventStatus.PENDING_REVIEW);
        List<WorkforceDisplacementEvent> events = port.findAll().stream()
                .filter(e -> e.status() != WorkforceEventStatus.PENDING_REVIEW)
                .collect(Collectors.toList());

        Map<String, List<NewsArticle>> relatedByEvent = new LinkedHashMap<>();
        for (WorkforceDisplacementEvent event : events) {
            List<NewsArticle> related = port.findRelatedArticles(event.company(), RELATED_ARTICLE_LIMIT);
            relatedByEvent.put(event.eventId(), related);
        }

        model.addAttribute("pending",        pending);
        model.addAttribute("events",         events);
        model.addAttribute("relatedByEvent", relatedByEvent);
        model.addAttribute("eventTypes",     WorkforceEventType.values());
        model.addAttribute("statuses",       WorkforceEventStatus.values());
        log.debug("list() | return=workforce-displacement-admin, events={}, pending={}", events.size(), pending.size());
        return "workforce-displacement-admin";
    }

    /**
     * Create a new event from the add form.
     */
    @PostMapping("/add")
    public String add(
            @RequestParam String title,
            @RequestParam String eventType,
            @RequestParam String status,
            @RequestParam String company,
            @RequestParam(required = false) Integer headcountAffected,
            @RequestParam(required = false) String functionAffected,
            @RequestParam(required = false) String destinationCountry,
            @RequestParam(required = false) String vendorInvolved,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDate,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {

        log.debug("add() | title={}, eventType={}, company={}", title, eventType, company);
        try {
            Instant now = Instant.now();
            WorkforceDisplacementEvent event = new WorkforceDisplacementEvent(
                    UUID.randomUUID().toString(),
                    WorkforceEventType.valueOf(eventType),
                    WorkforceEventStatus.valueOf(status),
                    title,
                    company,
                    headcountAffected,
                    blankToNull(functionAffected),
                    blankToNull(destinationCountry),
                    blankToNull(vendorInvolved),
                    eventDate,
                    blankToNull(sourceUrl),
                    blankToNull(notes),
                    now,
                    now
            );
            port.save(event);
            redirectAttributes.addFlashAttribute("successMsg", "Event added: " + title);
        } catch (Exception e) {
            log.error("add() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to add event: " + e.getMessage());
        }
        log.debug("add() | return=redirect:/admin/workforce-displacement");
        return "redirect:/admin/workforce-displacement";
    }

    /**
     * Show the edit form pre-populated for the given event.
     */
    @GetMapping("/{eventId}/edit")
    public String editForm(@PathVariable String eventId, Model model) {
        log.debug("editForm() | eventId={}", eventId);
        WorkforceDisplacementEvent event = port.findById(eventId);
        if (event == null) {
            log.warn("editForm() | event not found: {}", eventId);
            return "redirect:/admin/workforce-displacement";
        }
        model.addAttribute("event",      event);
        model.addAttribute("eventTypes", WorkforceEventType.values());
        model.addAttribute("statuses",   WorkforceEventStatus.values());
        log.debug("editForm() | return=workforce-displacement-edit");
        return "workforce-displacement-edit";
    }

    /**
     * Save edits to an existing event.
     */
    @PostMapping("/{eventId}/update")
    public String update(
            @PathVariable String eventId,
            @RequestParam String title,
            @RequestParam String eventType,
            @RequestParam String status,
            @RequestParam String company,
            @RequestParam(required = false) Integer headcountAffected,
            @RequestParam(required = false) String functionAffected,
            @RequestParam(required = false) String destinationCountry,
            @RequestParam(required = false) String vendorInvolved,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDate,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {

        log.debug("update() | eventId={}, title={}", eventId, title);
        try {
            WorkforceDisplacementEvent existing = port.findById(eventId);
            if (existing == null) {
                redirectAttributes.addFlashAttribute("errorMsg", "Event not found: " + eventId);
                log.debug("update() | return=redirect:/admin/workforce-displacement (not found)");
                return "redirect:/admin/workforce-displacement";
            }
            WorkforceDisplacementEvent updated = new WorkforceDisplacementEvent(
                    eventId,
                    WorkforceEventType.valueOf(eventType),
                    WorkforceEventStatus.valueOf(status),
                    title,
                    company,
                    headcountAffected,
                    blankToNull(functionAffected),
                    blankToNull(destinationCountry),
                    blankToNull(vendorInvolved),
                    eventDate,
                    blankToNull(sourceUrl),
                    blankToNull(notes),
                    existing.createdAt(),
                    Instant.now()
            );
            port.save(updated);
            redirectAttributes.addFlashAttribute("successMsg", "Event updated: " + title);
        } catch (Exception e) {
            log.error("update() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to update: " + e.getMessage());
        }
        log.debug("update() | return=redirect:/admin/workforce-displacement");
        return "redirect:/admin/workforce-displacement";
    }

    /**
     * Delete an event by id.
     */
    @PostMapping("/{eventId}/delete")
    public String delete(@PathVariable String eventId, RedirectAttributes redirectAttributes) {
        log.debug("delete() | eventId={}", eventId);
        port.deleteById(eventId);
        redirectAttributes.addFlashAttribute("successMsg", "Event deleted.");
        log.debug("delete() | return=redirect:/admin/workforce-displacement");
        return "redirect:/admin/workforce-displacement";
    }

    /**
     * Approve a PENDING_REVIEW event — changes status to ALLEGED and publishes it.
     */
    @PostMapping("/{eventId}/approve")
    public String approve(@PathVariable String eventId, RedirectAttributes redirectAttributes) {
        log.debug("approve() | eventId={}", eventId);
        WorkforceDisplacementEvent event = port.findById(eventId);
        if (event == null || event.status() != WorkforceEventStatus.PENDING_REVIEW) {
            redirectAttributes.addFlashAttribute("errorMsg", "Event not found or not pending review.");
            log.debug("approve() | return=redirect (not found or wrong status)");
            return "redirect:/admin/workforce-displacement";
        }
        WorkforceDisplacementEvent approved = new WorkforceDisplacementEvent(
                event.eventId(), event.eventType(),
                WorkforceEventStatus.ALLEGED,
                event.title(), event.company(), event.headcountAffected(),
                event.functionAffected(), event.destinationCountry(), event.vendorInvolved(),
                event.eventDate(), event.sourceUrl(), event.notes(),
                event.createdAt(), Instant.now()
        );
        port.save(approved);
        redirectAttributes.addFlashAttribute("successMsg", "Event approved: " + event.title());
        log.debug("approve() | return=redirect:/admin/workforce-displacement");
        return "redirect:/admin/workforce-displacement";
    }

    /**
     * Reject a PENDING_REVIEW event — deletes it permanently.
     */
    @PostMapping("/{eventId}/reject")
    public String reject(@PathVariable String eventId, RedirectAttributes redirectAttributes) {
        log.debug("reject() | eventId={}", eventId);
        WorkforceDisplacementEvent event = port.findById(eventId);
        if (event == null || event.status() != WorkforceEventStatus.PENDING_REVIEW) {
            redirectAttributes.addFlashAttribute("errorMsg", "Event not found or not pending review.");
            log.debug("reject() | return=redirect (not found or wrong status)");
            return "redirect:/admin/workforce-displacement";
        }
        port.deleteById(eventId);
        redirectAttributes.addFlashAttribute("successMsg", "Event rejected and removed.");
        log.debug("reject() | return=redirect:/admin/workforce-displacement");
        return "redirect:/admin/workforce-displacement";
    }

    // -------------------------------------------------------------------------

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
