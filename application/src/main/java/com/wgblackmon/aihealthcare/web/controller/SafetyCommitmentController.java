package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.CommitmentEnforcement;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitmentType;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.SafetyCommitmentPort;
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
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Admin controller for the Safety Commitment Tracker (SC-1).
 *
 * <p>CRUD endpoints at {@code /admin/safety-commitments} for manually adding and reviewing
 * {@link SafetyCommitment} records. Protected by the existing {@code /admin/**} ADMIN-role
 * rule in SecurityConfig. A draft added with status PENDING_REVIEW stays out of the public
 * registry until approved; approval publishes it as SELF_REPORTED, never as a stronger
 * status, so a higher verification level must be set deliberately on the edit form after
 * the checking source has been read. Mirrors {@code WorkforceDisplacementController} with
 * no classifier and no article linking.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Slf4j
@Controller
@RequestMapping("/admin/safety-commitments")
public class SafetyCommitmentController {

    private static final String LIST_REDIRECT = "redirect:/admin/safety-commitments";

    private final SafetyCommitmentPort port;

    public SafetyCommitmentController(SafetyCommitmentPort port) {
        log.debug("SafetyCommitmentController() | port={}", port.getClass().getSimpleName());
        this.port = port;
    }

    /** List all commitments, split into the pending-review queue and the published registry. */
    @GetMapping
    public String list(Model model) {
        log.debug("list()");
        List<SafetyCommitment> pending = port.findByVerification(SafetyVerification.PENDING_REVIEW);
        List<SafetyCommitment> commitments = port.findAll().stream()
                .filter(c -> c.verification() != SafetyVerification.PENDING_REVIEW)
                .collect(Collectors.toList());

        model.addAttribute("pending",       pending);
        model.addAttribute("commitments",   commitments);
        model.addAttribute("types",         SafetyCommitmentType.values());
        model.addAttribute("verifications", SafetyVerification.values());
        model.addAttribute("enforcements",  CommitmentEnforcement.values());
        log.debug("list() | return=safety-commitments-admin, commitments={}, pending={}",
                  commitments.size(), pending.size());
        return "safety-commitments-admin";
    }

    /** Create a new commitment from the add form. */
    @PostMapping("/add")
    public String add(
            @RequestParam String title,
            @RequestParam String commitmentType,
            @RequestParam String verification,
            @RequestParam String enforcement,
            @RequestParam String organization,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate commitmentDate,
            @RequestParam(required = false) String independentReviewer,
            @RequestParam(required = false) String publicationTerms,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {

        log.debug("add() | title={}, commitmentType={}, organization={}", title, commitmentType, organization);
        try {
            Instant now = Instant.now();
            SafetyCommitment commitment = new SafetyCommitment(
                    UUID.randomUUID().toString(),
                    SafetyCommitmentType.valueOf(commitmentType),
                    SafetyVerification.valueOf(verification),
                    CommitmentEnforcement.valueOf(enforcement),
                    title,
                    organization,
                    commitmentDate,
                    blankToNull(independentReviewer),
                    blankToNull(publicationTerms),
                    blankToNull(sourceUrl),
                    blankToNull(notes),
                    now,
                    now
            );
            port.save(commitment);
            redirectAttributes.addFlashAttribute("successMsg", "Commitment added: " + title);
        } catch (Exception e) {
            log.error("add() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to add commitment: " + e.getMessage());
        }
        log.debug("add() | return={}", LIST_REDIRECT);
        return LIST_REDIRECT;
    }

    /** Show the edit form pre-populated for the given commitment. */
    @GetMapping("/{commitmentId}/edit")
    public String editForm(@PathVariable String commitmentId, Model model) {
        log.debug("editForm() | commitmentId={}", commitmentId);
        SafetyCommitment commitment = port.findById(commitmentId);
        if (commitment == null) {
            log.warn("editForm() | commitment not found: {}", commitmentId);
            return LIST_REDIRECT;
        }
        model.addAttribute("commitment",    commitment);
        model.addAttribute("types",         SafetyCommitmentType.values());
        model.addAttribute("verifications", SafetyVerification.values());
        model.addAttribute("enforcements",  CommitmentEnforcement.values());
        log.debug("editForm() | return=safety-commitments-edit");
        return "safety-commitments-edit";
    }

    /** Save edits to an existing commitment. */
    @PostMapping("/{commitmentId}/update")
    public String update(
            @PathVariable String commitmentId,
            @RequestParam String title,
            @RequestParam String commitmentType,
            @RequestParam String verification,
            @RequestParam String enforcement,
            @RequestParam String organization,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate commitmentDate,
            @RequestParam(required = false) String independentReviewer,
            @RequestParam(required = false) String publicationTerms,
            @RequestParam(required = false) String sourceUrl,
            @RequestParam(required = false) String notes,
            RedirectAttributes redirectAttributes) {

        log.debug("update() | commitmentId={}, title={}", commitmentId, title);
        try {
            SafetyCommitment existing = port.findById(commitmentId);
            if (existing == null) {
                redirectAttributes.addFlashAttribute("errorMsg", "Commitment not found: " + commitmentId);
                log.debug("update() | return={} (not found)", LIST_REDIRECT);
                return LIST_REDIRECT;
            }
            SafetyCommitment updated = new SafetyCommitment(
                    commitmentId,
                    SafetyCommitmentType.valueOf(commitmentType),
                    SafetyVerification.valueOf(verification),
                    CommitmentEnforcement.valueOf(enforcement),
                    title,
                    organization,
                    commitmentDate,
                    blankToNull(independentReviewer),
                    blankToNull(publicationTerms),
                    blankToNull(sourceUrl),
                    blankToNull(notes),
                    existing.createdAt(),
                    Instant.now()
            );
            port.save(updated);
            redirectAttributes.addFlashAttribute("successMsg", "Commitment updated: " + title);
        } catch (Exception e) {
            log.error("update() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to update: " + e.getMessage());
        }
        log.debug("update() | return={}", LIST_REDIRECT);
        return LIST_REDIRECT;
    }

    /** Delete a commitment by id. */
    @PostMapping("/{commitmentId}/delete")
    public String delete(@PathVariable String commitmentId, RedirectAttributes redirectAttributes) {
        log.debug("delete() | commitmentId={}", commitmentId);
        port.deleteById(commitmentId);
        redirectAttributes.addFlashAttribute("successMsg", "Commitment deleted.");
        log.debug("delete() | return={}", LIST_REDIRECT);
        return LIST_REDIRECT;
    }

    /** Approve a PENDING_REVIEW draft. Publishes it as SELF_REPORTED, never a stronger status. */
    @PostMapping("/{commitmentId}/approve")
    public String approve(@PathVariable String commitmentId, RedirectAttributes redirectAttributes) {
        log.debug("approve() | commitmentId={}", commitmentId);
        SafetyCommitment c = port.findById(commitmentId);
        if (c == null || c.verification() != SafetyVerification.PENDING_REVIEW) {
            redirectAttributes.addFlashAttribute("errorMsg", "Commitment not found or not pending review.");
            log.debug("approve() | return={} (not found or wrong status)", LIST_REDIRECT);
            return LIST_REDIRECT;
        }
        SafetyCommitment approved = new SafetyCommitment(
                c.commitmentId(), c.commitmentType(), SafetyVerification.SELF_REPORTED, c.enforcement(),
                c.title(), c.organization(), c.commitmentDate(), c.independentReviewer(),
                c.publicationTerms(), c.sourceUrl(), c.notes(), c.createdAt(), Instant.now()
        );
        port.save(approved);
        redirectAttributes.addFlashAttribute("successMsg", "Commitment approved: " + c.title());
        log.debug("approve() | return={}", LIST_REDIRECT);
        return LIST_REDIRECT;
    }

    /** Reject a PENDING_REVIEW draft by deleting it permanently. */
    @PostMapping("/{commitmentId}/reject")
    public String reject(@PathVariable String commitmentId, RedirectAttributes redirectAttributes) {
        log.debug("reject() | commitmentId={}", commitmentId);
        SafetyCommitment c = port.findById(commitmentId);
        if (c == null || c.verification() != SafetyVerification.PENDING_REVIEW) {
            redirectAttributes.addFlashAttribute("errorMsg", "Commitment not found or not pending review.");
            log.debug("reject() | return={} (not found or wrong status)", LIST_REDIRECT);
            return LIST_REDIRECT;
        }
        port.deleteById(commitmentId);
        redirectAttributes.addFlashAttribute("successMsg", "Commitment rejected and removed.");
        log.debug("reject() | return={}", LIST_REDIRECT);
        return LIST_REDIRECT;
    }

    // -------------------------------------------------------------------------

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
