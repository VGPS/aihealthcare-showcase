package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.CommitmentEnforcement;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitment;
import com.wgblackmon.aihealthcare.domain.model.SafetyCommitmentType;
import com.wgblackmon.aihealthcare.domain.model.SafetyVerification;
import com.wgblackmon.aihealthcare.domain.port.outbound.SafetyCommitmentPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * JPA-backed implementation of {@link SafetyCommitmentPort}.
 *
 * <p>Enum fields are stored as VARCHAR strings using {@code name()} on save and
 * {@code valueOf()} on load, with no {@code @Enumerated} annotation, per project convention.
 * Over-long text is truncated to the column length with a WARN log rather than failing the save.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Slf4j
@Component
public class SafetyCommitmentAdapter implements SafetyCommitmentPort {

    private static final int TITLE_MAX            = 500;
    private static final int ORGANIZATION_MAX     = 500;
    private static final int REVIEWER_MAX         = 500;
    private static final int PUBLICATION_TERMS_MAX = 1000;
    private static final int SOURCE_URL_MAX       = 2000;

    private final SafetyCommitmentRepository repository;

    public SafetyCommitmentAdapter(SafetyCommitmentRepository repository) {
        log.debug("SafetyCommitmentAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(SafetyCommitment commitment) {
        log.debug("save() | commitmentId={}", commitment.commitmentId());
        repository.save(toEntity(commitment));
        log.debug("save() | return=void");
    }

    @Override
    public List<SafetyCommitment> findAll() {
        log.debug("findAll()");
        List<SafetyCommitment> result = repository
                .findAllByOrderByCommitmentDateDescCreatedAtDesc()
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        log.debug("findAll() | return={}", result.size());
        return result;
    }

    @Override
    public SafetyCommitment findById(String commitmentId) {
        log.debug("findById() | commitmentId={}", commitmentId);
        SafetyCommitment result = repository.findById(commitmentId)
                .map(this::toDomain)
                .orElse(null);
        log.debug("findById() | return={}", result);
        return result;
    }

    @Override
    public void deleteById(String commitmentId) {
        log.debug("deleteById() | commitmentId={}", commitmentId);
        repository.deleteById(commitmentId);
        log.debug("deleteById() | return=void");
    }

    @Override
    public List<SafetyCommitment> findByVerification(SafetyVerification verification) {
        log.debug("findByVerification() | verification={}", verification);
        List<SafetyCommitment> result = repository
                .findAllByVerificationOrderByCreatedAtDesc(verification.name())
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
        log.debug("findByVerification() | return={}", result.size());
        return result;
    }

    // -------------------------------------------------------------------------
    // Mapping helpers
    // -------------------------------------------------------------------------

    private SafetyCommitmentEntity toEntity(SafetyCommitment c) {
        SafetyCommitmentEntity entity = new SafetyCommitmentEntity();
        entity.setCommitmentId(c.commitmentId());
        entity.setCommitmentType(c.commitmentType().name());
        entity.setVerification(c.verification().name());
        entity.setEnforcement(c.enforcement().name());
        entity.setTitle(truncate(c.title(), TITLE_MAX));
        entity.setOrganization(truncate(c.organization(), ORGANIZATION_MAX));
        entity.setCommitmentDate(c.commitmentDate());
        entity.setIndependentReviewer(truncate(c.independentReviewer(), REVIEWER_MAX));
        entity.setPublicationTerms(truncate(c.publicationTerms(), PUBLICATION_TERMS_MAX));
        entity.setSourceUrl(truncate(c.sourceUrl(), SOURCE_URL_MAX));
        entity.setNotes(c.notes());
        entity.setCreatedAt(c.createdAt());
        entity.setUpdatedAt(c.updatedAt());
        return entity;
    }

    private SafetyCommitment toDomain(SafetyCommitmentEntity e) {
        return new SafetyCommitment(
                e.getCommitmentId(),
                SafetyCommitmentType.valueOf(e.getCommitmentType()),
                SafetyVerification.valueOf(e.getVerification()),
                CommitmentEnforcement.valueOf(e.getEnforcement()),
                e.getTitle(),
                e.getOrganization(),
                e.getCommitmentDate(),
                e.getIndependentReviewer(),
                e.getPublicationTerms(),
                e.getSourceUrl(),
                e.getNotes(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        if (value.length() > maxLength) {
            log.warn("truncate() | value truncated to {} chars", maxLength);
            return value.substring(0, maxLength);
        }
        return value;
    }
}
