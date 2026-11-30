package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.ConfidenceLevel;
import com.wgblackmon.aihealthcare.domain.model.EvidenceType;
import com.wgblackmon.aihealthcare.domain.model.ReliabilityTier;
import com.wgblackmon.aihealthcare.domain.model.ReviewStatus;
import com.wgblackmon.aihealthcare.domain.model.RoiClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiMeasurementType;
import com.wgblackmon.aihealthcare.domain.model.RoiSource;
import com.wgblackmon.aihealthcare.domain.model.RoiSourceType;
import com.wgblackmon.aihealthcare.domain.service.RoiEvidenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Admin controller for the curated ROI Evidence Store.
 *
 * <p>Provides CRUD endpoints at {@code /admin/roi-evidence} for managing
 * {@link RoiSource} and {@link RoiClaim} records. Includes a pending-review
 * queue with approve/reject workflow and filterable claim listing by
 * confidence, segment, use case, and evidence type.
 *
 * <p>All routes are protected by the existing {@code /admin/**} ADMIN-role
 * rule in SecurityConfig — no additional security configuration is required.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-30
 */
@Slf4j
@Controller
@RequestMapping("/admin/roi-evidence")
public class RoiEvidenceAdminController {

    private final RoiEvidenceService roiEvidenceService;

    public RoiEvidenceAdminController(RoiEvidenceService roiEvidenceService) {
        log.debug("RoiEvidenceAdminController() | roiEvidenceService={}",
                  roiEvidenceService.getClass().getSimpleName());
        this.roiEvidenceService = roiEvidenceService;
    }

    /**
     * Main admin page: sources table, pending claims queue, and filterable claims list.
     */
    @GetMapping
    public String list(
            @RequestParam(required = false) String selectedConfidence,
            @RequestParam(required = false) String selectedSegment,
            @RequestParam(required = false) String selectedUseCase,
            @RequestParam(required = false) String selectedEvidenceType,
            @RequestParam(required = false) String selectedMeasurementType,
            Model model) {
        log.debug("list() | selectedConfidence={}, selectedSegment={}, selectedUseCase={}, selectedEvidenceType={}, selectedMeasurementType={}",
                  selectedConfidence, selectedSegment, selectedUseCase, selectedEvidenceType, selectedMeasurementType);

        List<RoiSource> sources = roiEvidenceService.getAllSources();
        List<RoiClaim> pendingClaims = roiEvidenceService.getPendingClaims();
        List<RoiClaim> allClaims = roiEvidenceService.getAllClaims();

        // Apply filters
        List<RoiClaim> filteredClaims = applyFilters(allClaims,
                selectedConfidence, selectedSegment, selectedUseCase, selectedEvidenceType, selectedMeasurementType);

        model.addAttribute("sources", sources);
        model.addAttribute("claims", filteredClaims);
        model.addAttribute("pendingClaims", pendingClaims);

        // Enum values for dropdowns
        model.addAttribute("sourceTypes", RoiSourceType.values());
        model.addAttribute("reliabilityTiers", ReliabilityTier.values());
        model.addAttribute("measurementTypes", RoiMeasurementType.values());
        model.addAttribute("evidenceTypes", EvidenceType.values());
        model.addAttribute("confidenceLevels", ConfidenceLevel.values());
        model.addAttribute("reviewStatuses", ReviewStatus.values());

        // Distinct values for filter dropdowns
        model.addAttribute("segments", roiEvidenceService.getDistinctSegments());
        model.addAttribute("useCases", roiEvidenceService.getDistinctUseCases());

        // Current filter selections
        model.addAttribute("selectedConfidence", selectedConfidence);
        model.addAttribute("selectedSegment", selectedSegment);
        model.addAttribute("selectedUseCase", selectedUseCase);
        model.addAttribute("selectedEvidenceType", selectedEvidenceType);
        model.addAttribute("selectedMeasurementType", selectedMeasurementType);

        model.addAttribute("activePage", "roi-evidence");

        log.debug("list() | return=roi-evidence-admin, sources={}, claims={}, pending={}",
                  sources.size(), filteredClaims.size(), pendingClaims.size());
        return "roi-evidence-admin";
    }

    /**
     * Add a new ROI source from the form.
     */
    @PostMapping("/sources/add")
    public String addSource(
            @RequestParam String name,
            @RequestParam String url,
            @RequestParam String sourceType,
            @RequestParam String reliabilityTier,
            @RequestParam String cadence,
            @RequestParam(required = false) Integer expectedPublishMonth,
            @RequestParam(required = false) String lastSeenVersion,
            RedirectAttributes redirectAttributes) {
        log.debug("addSource() | name={}, sourceType={}, reliabilityTier={}", name, sourceType, reliabilityTier);
        try {
            String id = "S-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            RoiSource source = new RoiSource(
                    id,
                    name.trim(),
                    url.trim(),
                    RoiSourceType.valueOf(sourceType),
                    ReliabilityTier.valueOf(reliabilityTier),
                    cadence.trim(),
                    expectedPublishMonth,
                    Instant.now(),
                    blankToNull(lastSeenVersion)
            );
            roiEvidenceService.saveSource(source);
            redirectAttributes.addFlashAttribute("successMsg", "Source added: " + name);
        } catch (Exception e) {
            log.error("addSource() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to add source: " + e.getMessage());
        }
        log.debug("addSource() | return=redirect:/admin/roi-evidence");
        return "redirect:/admin/roi-evidence";
    }

    /**
     * Delete a source by ID.
     */
    @PostMapping("/sources/{id}/delete")
    public String deleteSource(@PathVariable String id, RedirectAttributes redirectAttributes) {
        log.debug("deleteSource() | id={}", id);
        roiEvidenceService.deleteSource(id);
        redirectAttributes.addFlashAttribute("successMsg", "Source deleted: " + id);
        log.debug("deleteSource() | return=redirect:/admin/roi-evidence");
        return "redirect:/admin/roi-evidence";
    }

    /**
     * Add a new ROI claim from the form. Starts as PENDING review status.
     */
    @PostMapping("/claims/add")
    public String addClaim(
            @RequestParam String sourceId,
            @RequestParam String statement,
            @RequestParam(required = false) String metric,
            @RequestParam(required = false) BigDecimal value,
            @RequestParam(required = false) String unit,
            @RequestParam String measurementType,
            @RequestParam(required = false) String segment,
            @RequestParam(required = false) String useCase,
            @RequestParam(required = false) Integer sampleSize,
            @RequestParam(required = false) String period,
            @RequestParam(defaultValue = "false") boolean selfReported,
            @RequestParam String confidence,
            @RequestParam(required = false) String evidenceType,
            @RequestParam(required = false) BigDecimal ci95Lower,
            @RequestParam(required = false) BigDecimal ci95Upper,
            @RequestParam(required = false) BigDecimal pValue,
            RedirectAttributes redirectAttributes) {
        log.debug("addClaim() | sourceId={}, statement={}, measurementType={}, confidence={}",
                  sourceId, statement, measurementType, confidence);
        try {
            Instant now = Instant.now();
            String claimId = "C-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            RoiClaim claim = new RoiClaim(
                    claimId,
                    sourceId.trim(),
                    statement.trim(),
                    blankToNull(metric),
                    value,
                    blankToNull(unit),
                    RoiMeasurementType.valueOf(measurementType),
                    blankToNull(segment),
                    blankToNull(useCase),
                    sampleSize,
                    blankToNull(period),
                    selfReported,
                    ConfidenceLevel.valueOf(confidence),
                    evidenceType != null && !evidenceType.isBlank() ? EvidenceType.valueOf(evidenceType) : null,
                    ci95Lower,
                    ci95Upper,
                    pValue,
                    ReviewStatus.PENDING,
                    now,
                    now
            );
            roiEvidenceService.saveClaim(claim);
            redirectAttributes.addFlashAttribute("successMsg", "Claim added: " + claimId);
        } catch (Exception e) {
            log.error("addClaim() | failed: {}", e.getMessage(), e);
            redirectAttributes.addFlashAttribute("errorMsg", "Failed to add claim: " + e.getMessage());
        }
        log.debug("addClaim() | return=redirect:/admin/roi-evidence");
        return "redirect:/admin/roi-evidence";
    }

    /**
     * Delete a claim by ID.
     */
    @PostMapping("/claims/{claimId}/delete")
    public String deleteClaim(@PathVariable String claimId, RedirectAttributes redirectAttributes) {
        log.debug("deleteClaim() | claimId={}", claimId);
        roiEvidenceService.deleteClaim(claimId);
        redirectAttributes.addFlashAttribute("successMsg", "Claim deleted: " + claimId);
        log.debug("deleteClaim() | return=redirect:/admin/roi-evidence");
        return "redirect:/admin/roi-evidence";
    }

    /**
     * Approve a PENDING claim — changes status to APPROVED.
     */
    @PostMapping("/claims/{claimId}/approve")
    public String approveClaim(@PathVariable String claimId, RedirectAttributes redirectAttributes) {
        log.debug("approveClaim() | claimId={}", claimId);
        roiEvidenceService.approveClaim(claimId);
        redirectAttributes.addFlashAttribute("successMsg", "Claim approved: " + claimId);
        log.debug("approveClaim() | return=redirect:/admin/roi-evidence");
        return "redirect:/admin/roi-evidence";
    }

    /**
     * Reject a PENDING claim — changes status to REJECTED.
     */
    @PostMapping("/claims/{claimId}/reject")
    public String rejectClaim(@PathVariable String claimId, RedirectAttributes redirectAttributes) {
        log.debug("rejectClaim() | claimId={}", claimId);
        roiEvidenceService.rejectClaim(claimId);
        redirectAttributes.addFlashAttribute("successMsg", "Claim rejected: " + claimId);
        log.debug("rejectClaim() | return=redirect:/admin/roi-evidence");
        return "redirect:/admin/roi-evidence";
    }

    // -------------------------------------------------------------------------

    private List<RoiClaim> applyFilters(List<RoiClaim> claims,
                                        String confidence,
                                        String segment,
                                        String useCase,
                                        String evidenceType,
                                        String measurementType) {
        List<RoiClaim> result = new ArrayList<>(claims);
        if (confidence != null && !confidence.isBlank()) {
            result.removeIf(c -> c.confidence() != ConfidenceLevel.valueOf(confidence));
        }
        if (segment != null && !segment.isBlank()) {
            result.removeIf(c -> c.segment() == null || !segment.equals(c.segment()));
        }
        if (useCase != null && !useCase.isBlank()) {
            result.removeIf(c -> c.useCase() == null || !useCase.equals(c.useCase()));
        }
        if (evidenceType != null && !evidenceType.isBlank()) {
            result.removeIf(c -> c.evidenceType() == null
                    || c.evidenceType() != EvidenceType.valueOf(evidenceType));
        }
        if (measurementType != null && !measurementType.isBlank()) {
            result.removeIf(c -> c.measurementType() != RoiMeasurementType.valueOf(measurementType));
        }
        return result;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
