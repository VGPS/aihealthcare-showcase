package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.ConfidenceLevel;
import com.wgblackmon.aihealthcare.domain.model.EvidenceType;
import com.wgblackmon.aihealthcare.domain.model.ReviewStatus;
import com.wgblackmon.aihealthcare.domain.model.RoiClaim;
import com.wgblackmon.aihealthcare.domain.model.RoiMeasurementType;
import com.wgblackmon.aihealthcare.domain.port.outbound.RoiClaimPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JPA adapter implementing {@link RoiClaimPort}.
 *
 * <p>Maps between {@link RoiClaim} domain records and {@link RoiClaimEntity}
 * JPA entities. All enum fields are stored/loaded as strings via
 * {@code name()}/{@code valueOf()}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
@Slf4j
@Component
public class RoiClaimAdapter implements RoiClaimPort {

    private final RoiClaimRepository repository;

    public RoiClaimAdapter(RoiClaimRepository repository) {
        log.debug("RoiClaimAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(RoiClaim claim) {
        log.debug("save() | claimId={}", claim.claimId());
        repository.save(toEntity(claim));
        log.debug("save() | return=void");
    }

    @Override
    public void saveAll(List<RoiClaim> claims) {
        log.debug("saveAll() | count={}", claims.size());
        List<RoiClaimEntity> entities = new ArrayList<>();
        for (RoiClaim c : claims) {
            entities.add(toEntity(c));
        }
        repository.saveAll(entities);
        log.debug("saveAll() | return=void");
    }

    @Override
    public List<RoiClaim> findAll() {
        log.debug("findAll()");
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findAllByOrderByClaimIdAsc()) {
            result.add(toDomain(e));
        }
        log.debug("findAll() | return={} claims", result.size());
        return result;
    }

    @Override
    public Optional<RoiClaim> findById(String claimId) {
        log.debug("findById() | claimId={}", claimId);
        Optional<RoiClaim> result = repository.findById(claimId).map(this::toDomain);
        log.debug("findById() | return={}", result.isPresent() ? result.get().claimId() : "empty");
        return result;
    }

    @Override
    public void deleteById(String claimId) {
        log.debug("deleteById() | claimId={}", claimId);
        repository.deleteById(claimId);
        log.debug("deleteById() | return=void");
    }

    @Override
    public List<RoiClaim> findBySourceId(String sourceId) {
        log.debug("findBySourceId() | sourceId={}", sourceId);
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findBySourceIdOrderByClaimIdAsc(sourceId)) {
            result.add(toDomain(e));
        }
        log.debug("findBySourceId() | return={} claims", result.size());
        return result;
    }

    @Override
    public List<RoiClaim> findByConfidence(String confidence) {
        log.debug("findByConfidence() | confidence={}", confidence);
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findByConfidenceOrderByClaimIdAsc(confidence)) {
            result.add(toDomain(e));
        }
        log.debug("findByConfidence() | return={} claims", result.size());
        return result;
    }

    @Override
    public List<RoiClaim> findByReviewStatus(String reviewStatus) {
        log.debug("findByReviewStatus() | reviewStatus={}", reviewStatus);
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findByReviewStatusOrderByClaimIdAsc(reviewStatus)) {
            result.add(toDomain(e));
        }
        log.debug("findByReviewStatus() | return={} claims", result.size());
        return result;
    }

    @Override
    public List<RoiClaim> findBySegment(String segment) {
        log.debug("findBySegment() | segment={}", segment);
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findBySegmentOrderByClaimIdAsc(segment)) {
            result.add(toDomain(e));
        }
        log.debug("findBySegment() | return={} claims", result.size());
        return result;
    }

    @Override
    public List<RoiClaim> findByUseCase(String useCase) {
        log.debug("findByUseCase() | useCase={}", useCase);
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findByUseCaseOrderByClaimIdAsc(useCase)) {
            result.add(toDomain(e));
        }
        log.debug("findByUseCase() | return={} claims", result.size());
        return result;
    }

    @Override
    public List<RoiClaim> findByEvidenceType(String evidenceType) {
        log.debug("findByEvidenceType() | evidenceType={}", evidenceType);
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findByEvidenceTypeOrderByClaimIdAsc(evidenceType)) {
            result.add(toDomain(e));
        }
        log.debug("findByEvidenceType() | return={} claims", result.size());
        return result;
    }

    @Override
    public List<RoiClaim> findApproved() {
        log.debug("findApproved()");
        List<RoiClaim> result = new ArrayList<>();
        for (RoiClaimEntity e : repository.findByReviewStatusOrderBySourceIdAscClaimIdAsc("APPROVED")) {
            result.add(toDomain(e));
        }
        log.debug("findApproved() | return={} claims", result.size());
        return result;
    }

    private RoiClaimEntity toEntity(RoiClaim c) {
        RoiClaimEntity e = new RoiClaimEntity();
        e.setClaimId(c.claimId());
        e.setSourceId(c.sourceId());
        e.setStatement(c.statement());
        e.setMetric(c.metric());
        e.setValue(c.value());
        e.setUnit(c.unit());
        e.setMeasurementType(c.measurementType().name());
        e.setSegment(c.segment());
        e.setUseCase(c.useCase());
        e.setSampleSize(c.sampleSize());
        e.setPeriod(c.period());
        e.setSelfReported(c.selfReported());
        e.setConfidence(c.confidence().name());
        e.setEvidenceType(c.evidenceType() != null ? c.evidenceType().name() : null);
        e.setCi95Lower(c.ci95Lower());
        e.setCi95Upper(c.ci95Upper());
        e.setPValue(c.pValue());
        e.setReviewStatus(c.reviewStatus().name());
        e.setCreatedAt(c.createdAt());
        e.setUpdatedAt(c.updatedAt());
        return e;
    }

    private RoiClaim toDomain(RoiClaimEntity e) {
        return new RoiClaim(
                e.getClaimId(),
                e.getSourceId(),
                e.getStatement(),
                e.getMetric(),
                e.getValue(),
                e.getUnit(),
                RoiMeasurementType.valueOf(e.getMeasurementType()),
                e.getSegment(),
                e.getUseCase(),
                e.getSampleSize(),
                e.getPeriod(),
                e.isSelfReported(),
                ConfidenceLevel.valueOf(e.getConfidence()),
                e.getEvidenceType() != null ? EvidenceType.valueOf(e.getEvidenceType()) : null,
                e.getCi95Lower(),
                e.getCi95Upper(),
                e.getPValue(),
                ReviewStatus.valueOf(e.getReviewStatus()),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
