package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.ConfidenceLevel;
import com.wgblackmon.aihealthcare.domain.model.EvidenceType;
import com.wgblackmon.aihealthcare.domain.model.ReviewStatus;
import com.wgblackmon.aihealthcare.domain.model.RoiClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiSource;
import com.wgblackmon.aihealthcare.domain.port.outbound.RoiClaimPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.RoiSourcePort;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Domain service for the curated ROI Evidence Store.
 *
 * <p>Provides CRUD operations, filtering, and the approve/reject workflow
 * for curated ROI claims from primary research sources. This is the
 * "what's actually proven" layer — distinct from {@link RoiClaimService}
 * which tracks vendor claim drift from news articles.
 *
 * <p>No Spring or Lombok dependencies — wired through {@code AppConfig}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
public class RoiEvidenceService {

    private final RoiSourcePort sourcePort;
    private final RoiClaimPort claimPort;

    public RoiEvidenceService(RoiSourcePort sourcePort, RoiClaimPort claimPort) {
        this.sourcePort = sourcePort;
        this.claimPort = claimPort;
    }

    public List<RoiSource> getAllSources() {
        return sourcePort.findAll();
    }

    public Optional<RoiSource> getSourceById(String id) {
        return sourcePort.findById(id);
    }

    public void saveSource(RoiSource source) {
        sourcePort.save(source);
    }

    public void deleteSource(String id) {
        sourcePort.deleteById(id);
    }

    public List<RoiClaim> getAllClaims() {
        return claimPort.findAll();
    }

    public List<RoiClaim> getApprovedClaims() {
        return claimPort.findApproved();
    }

    public Optional<RoiClaim> getClaimById(String claimId) {
        return claimPort.findById(claimId);
    }

    public void saveClaim(RoiClaim claim) {
        claimPort.save(claim);
    }

    public void deleteClaim(String claimId) {
        claimPort.deleteById(claimId);
    }

    public List<RoiClaim> getClaimsBySourceId(String sourceId) {
        return claimPort.findBySourceId(sourceId);
    }

    public List<RoiClaim> getClaimsByConfidence(ConfidenceLevel confidence) {
        return claimPort.findByConfidence(confidence.name());
    }

    public List<RoiClaim> getClaimsBySegment(String segment) {
        return claimPort.findBySegment(segment);
    }

    public List<RoiClaim> getClaimsByUseCase(String useCase) {
        return claimPort.findByUseCase(useCase);
    }

    public List<RoiClaim> getClaimsByEvidenceType(EvidenceType evidenceType) {
        return claimPort.findByEvidenceType(evidenceType.name());
    }

    public List<RoiClaim> getPendingClaims() {
        return claimPort.findByReviewStatus(ReviewStatus.PENDING.name());
    }

    public void approveClaim(String claimId) {
        Optional<RoiClaim> existing = claimPort.findById(claimId);
        if (existing.isEmpty()) {
            return;
        }
        RoiClaim old = existing.get();
        RoiClaim updated = new RoiClaim(
                old.claimId(), old.sourceId(), old.statement(), old.metric(),
                old.value(), old.unit(), old.measurementType(), old.segment(),
                old.useCase(), old.sampleSize(), old.period(), old.selfReported(),
                old.confidence(), old.evidenceType(), old.ci95Lower(), old.ci95Upper(),
                old.pValue(), ReviewStatus.APPROVED, old.createdAt(), Instant.now()
        );
        claimPort.save(updated);
    }

    public void rejectClaim(String claimId) {
        Optional<RoiClaim> existing = claimPort.findById(claimId);
        if (existing.isEmpty()) {
            return;
        }
        RoiClaim old = existing.get();
        RoiClaim updated = new RoiClaim(
                old.claimId(), old.sourceId(), old.statement(), old.metric(),
                old.value(), old.unit(), old.measurementType(), old.segment(),
                old.useCase(), old.sampleSize(), old.period(), old.selfReported(),
                old.confidence(), old.evidenceType(), old.ci95Lower(), old.ci95Upper(),
                old.pValue(), ReviewStatus.REJECTED, old.createdAt(), Instant.now()
        );
        claimPort.save(updated);
    }

    public List<String> getDistinctSegments() {
        Set<String> segments = new LinkedHashSet<>();
        for (RoiClaim c : claimPort.findAll()) {
            if (c.segment() != null && !c.segment().isBlank()) {
                segments.add(c.segment());
            }
        }
        return new ArrayList<>(segments);
    }

    public List<String> getDistinctUseCases() {
        Set<String> useCases = new LinkedHashSet<>();
        for (RoiClaim c : claimPort.findAll()) {
            if (c.useCase() != null && !c.useCase().isBlank()) {
                useCases.add(c.useCase());
            }
        }
        return new ArrayList<>(useCases);
    }
}
