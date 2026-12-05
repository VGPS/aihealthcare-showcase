package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.DefendantType;
import com.wgblackmon.aihealthcare.domain.model.NewsArticle;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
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

/**
 * Admin controller for the Payer/Prior-Authorization AI Litigation Tracker.
 *
 * <p>Provides CRUD endpoints at {@code /admin/payer-litigation} for manually
 * seeding and maintaining {@link PayerLitigationEvent} records. All routes are
 * protected by the existing {@code /admin/**} ADMIN-role rule in SecurityConfig —
 * no additional security configuration is required. Mirrors
 * {@code LiabilityTrackerController}.
 *
 * <p>Each case row in the list view includes up to 5 related harvested
 * articles matched by the case's {@code defendant} name, surfaced via
 * {@link PayerLitigationPort#findRelatedArticles} at zero LLM cost.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-05
 * @updated 2026-12-05
 */
@Slf4j
@Controller
@RequestMapping("/admin/payer-litigation")
public class PayerLitigationController {

    private static final int RELATED_ARTICLE_LIMIT = 5;

    private final PayerLitigationPort port;

    public PayerLitigationController(PayerLitigationPort port) {
        log.debug("PayerLitigationController() | port={}", port.getClass().getSimpleName());
        this.port = port;
    }

    /**
     * List all cases, split into pending-review queue and published registry.
     */
    @GetMapping
    public String list(Model model) {
        log.debug("list()");
        List<PayerLitigationEvent> pending = port.findByStatus(PayerCaseStatus.PENDING_REVIEW);
        List<PayerLitigationEvent> cases = port.findAll().stream()
                .filter(c -> c.caseStatus() != PayerCaseStatus.PENDING_REVIEW)
                .collect(java.util.stream.Collectors.toList());

        Map<String, List<NewsArticle>> relatedByCase = new LinkedHashMap<>();
        for (PayerLitigationEvent event : cases) {
            List<NewsArticle> related = port.findRelatedArticles(
                    event.defendant(), RELATED_ARTICLE_LIMIT);
            relatedByCase.put(event.caseId(), related);
        }

        model.addAttribute("pending",        pending);
        model.addAttribute("cases",           cases);
        model.addAttribute("relatedByCase",   relatedByCase);
        model.addAttribute("caseStatuses",    PayerCaseStatus.values());
        model.addAttribute("defendantTypes",  DefendantType.values());
        log.debug("list() | return=payer-litigation-admin, cases={}, pending={}", cases.size(), pending.size());
        return "payer-litigation-admin";
    }

    /**
     * Create a new case from the add form.
     */
    @PostMapping("/add")
    public String add(
            @RequestParam String caseCaption,
            @RequestParam(required = false) String court,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate filingDate,
            @RequestParam(required = false) String caseNumber,
            @RequestParam(required = false) String plaintiff,
            @RequestParam String defendant,
            @RequestParam(required = false) String defendantType,
            @RequestParam(required = false) String aiSystemName,
            @RequestParam(required = false) Double allegedErrorRate,
            @RequestParam(required = false) String claimsAtIssue,
            @RequestParam String caseStatus,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam(required = false) String sourceTitle,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {

        log.debug("add() | caseCaption={}, defendant={}", caseCaption, defendant);
        try {
            Instant now = Instant.now();
            PayerLitigationEvent event = new PayerLitigationEvent(
                    UUID.randomUUID().toString(),
                    caseCaption,
                    blankToNull(court),
                    filingDate,
                    blankToNull(caseNumber),
                    blankToNull(plaintiff),
                    defendant,
                    blankToNull(defendantType) != null ? DefendantType.valueOf(defendantType) : null,
                    blankToNull(aiSystemName),
                    allegedErrorRate,
                    blankToNull(claimsAtIssue),
                    PayerCaseStatus.valueOf(caseStatus),
                    blankToNull(sourceUrl),
                    blankToNull(sourceTitle),
                    blankToNull(notes),
                    null,
                    now,
                    now
            );
            port.save(event);
            redirectAttributes.addFlashAttribute("successMsg", "Case added: " + caseCaption);
        } catch (Exception e) {
            log.error("add() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to add case: " + e.getMessage());
        }
        log.debug("add() | return=redirect:/admin/payer-litigation");
        return "redirect:/admin/payer-litigation";
    }

    /**
     * Show the edit form pre-populated for the given case.
     */
    @GetMapping("/{caseId}/edit")
    public String editForm(@PathVariable String caseId, Model model) {
        log.debug("editForm() | caseId={}", caseId);
        PayerLitigationEvent event = port.findById(caseId);
        if (event == null) {
            log.warn("editForm() | case not found: {}", caseId);
            return "redirect:/admin/payer-litigation";
        }
        model.addAttribute("caseEvent",      event);
        model.addAttribute("caseStatuses",   PayerCaseStatus.values());
        model.addAttribute("defendantTypes", DefendantType.values());
        log.debug("editForm() | return=payer-litigation-edit");
        return "payer-litigation-edit";
    }

    /**
     * Save edits to an existing case.
     */
    @PostMapping("/{caseId}/update")
    public String update(
            @PathVariable String caseId,
            @RequestParam String caseCaption,
            @RequestParam(required = false) String court,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate filingDate,
            @RequestParam(required = false) String caseNumber,
            @RequestParam(required = false) String plaintiff,
            @RequestParam String defendant,
            @RequestParam(required = false) String defendantType,
            @RequestParam(required = false) String aiSystemName,
            @RequestParam(required = false) Double allegedErrorRate,
            @RequestParam(required = false) String claimsAtIssue,
            @RequestParam String caseStatus,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam(required = false) String sourceTitle,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {

        log.debug("update() | caseId={}, caseCaption={}", caseId, caseCaption);
        try {
            PayerLitigationEvent existing = port.findById(caseId);
            if (existing == null) {
                redirectAttributes.addFlashAttribute("errorMsg", "Case not found: " + caseId);
                log.debug("update() | return=redirect:/admin/payer-litigation (not found)");
                return "redirect:/admin/payer-litigation";
            }
            PayerLitigationEvent updated = new PayerLitigationEvent(
                    caseId,
                    caseCaption,
                    blankToNull(court),
                    filingDate,
                    blankToNull(caseNumber),
                    blankToNull(plaintiff),
                    defendant,
                    blankToNull(defendantType) != null ? DefendantType.valueOf(defendantType) : null,
                    blankToNull(aiSystemName),
                    allegedErrorRate,
                    blankToNull(claimsAtIssue),
                    PayerCaseStatus.valueOf(caseStatus),
                    blankToNull(sourceUrl),
                    blankToNull(sourceTitle),
                    blankToNull(notes),
                    existing.articleId(),
                    existing.createdAt(),
                    Instant.now()
            );
            port.save(updated);
            redirectAttributes.addFlashAttribute("successMsg", "Case updated: " + caseCaption);
        } catch (Exception e) {
            log.error("update() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to update: " + e.getMessage());
        }
        log.debug("update() | return=redirect:/admin/payer-litigation");
        return "redirect:/admin/payer-litigation";
    }

    /**
     * Delete a case by id.
     */
    @PostMapping("/{caseId}/delete")
    public String delete(@PathVariable String caseId, RedirectAttributes redirectAttributes) {
        log.debug("delete() | caseId={}", caseId);
        port.deleteById(caseId);
        redirectAttributes.addFlashAttribute("successMsg", "Case deleted.");
        log.debug("delete() | return=redirect:/admin/payer-litigation");
        return "redirect:/admin/payer-litigation";
    }

    /**
     * Approve a PENDING_REVIEW case — changes status to DISCOVERY and publishes it.
     */
    @PostMapping("/{caseId}/approve")
    public String approve(@PathVariable String caseId, RedirectAttributes redirectAttributes) {
        log.debug("approve() | caseId={}", caseId);
        PayerLitigationEvent event = port.findById(caseId);
        if (event == null || event.caseStatus() != PayerCaseStatus.PENDING_REVIEW) {
            redirectAttributes.addFlashAttribute("errorMsg", "Case not found or not pending review.");
            log.debug("approve() | return=redirect (not found or wrong status)");
            return "redirect:/admin/payer-litigation";
        }
        PayerLitigationEvent approved = new PayerLitigationEvent(
                event.caseId(), event.caseCaption(), event.court(), event.filingDate(),
                event.caseNumber(), event.plaintiff(), event.defendant(), event.defendantType(),
                event.aiSystemName(), event.allegedErrorRate(), event.claimsAtIssue(),
                PayerCaseStatus.DISCOVERY,
                event.sourceUrl(), event.sourceTitle(), event.notes(), event.articleId(),
                event.createdAt(), Instant.now()
        );
        port.save(approved);
        redirectAttributes.addFlashAttribute("successMsg", "Case approved: " + event.caseCaption());
        log.debug("approve() | return=redirect:/admin/payer-litigation");
        return "redirect:/admin/payer-litigation";
    }

    /**
     * Reject a PENDING_REVIEW case — deletes it permanently.
     */
    @PostMapping("/{caseId}/reject")
    public String reject(@PathVariable String caseId, RedirectAttributes redirectAttributes) {
        log.debug("reject() | caseId={}", caseId);
        PayerLitigationEvent event = port.findById(caseId);
        if (event == null || event.caseStatus() != PayerCaseStatus.PENDING_REVIEW) {
            redirectAttributes.addFlashAttribute("errorMsg", "Case not found or not pending review.");
            log.debug("reject() | return=redirect (not found or wrong status)");
            return "redirect:/admin/payer-litigation";
        }
        port.deleteById(caseId);
        redirectAttributes.addFlashAttribute("successMsg", "Case rejected and removed.");
        log.debug("reject() | return=redirect:/admin/payer-litigation");
        return "redirect:/admin/payer-litigation";
    }

    // -------------------------------------------------------------------------

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
