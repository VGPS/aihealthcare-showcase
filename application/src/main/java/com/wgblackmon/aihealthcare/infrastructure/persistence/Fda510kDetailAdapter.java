package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
import com.wgblackmon.aihealthcare.domain.port.outbound.Fda510kDetailPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * JPA-backed implementation of {@link Fda510kDetailPort} (FDA-1). Upserts by K number in one
 * batch and never deletes.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class Fda510kDetailAdapter implements Fda510kDetailPort {

    private final Fda510kDetailRepository repository;

    public Fda510kDetailAdapter(Fda510kDetailRepository repository) {
        log.debug("Fda510kDetailAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    @Transactional
    public void saveAll(Collection<Fda510kDetail> details) {
        log.debug("saveAll() | count={}", details.size());
        List<String> keys = details.stream().map(Fda510kDetail::kNumber).toList();
        Map<String, Fda510kDetailEntity> existing = repository.findAllById(keys).stream()
                .collect(Collectors.toMap(Fda510kDetailEntity::getKNumber, Function.identity()));
        List<Fda510kDetailEntity> toSave = details.stream().map(d -> {
            Fda510kDetailEntity e = existing.getOrDefault(d.kNumber(), new Fda510kDetailEntity());
            e.setKNumber(d.kNumber());
            e.setApplicantName(truncate(d.applicantName(), 500));
            e.setCity(truncate(d.city(), 200));
            e.setState(truncate(d.state(), 50));
            e.setCountryCode(truncate(d.countryCode(), 10));
            e.setDateReceived(d.dateReceived());
            e.setDecisionDate(d.decisionDate());
            e.setDecisionCode(truncate(d.decisionCode(), 20));
            e.setDecisionDescription(truncate(d.decisionDescription(), 200));
            e.setClearanceType(truncate(d.clearanceType(), 100));
            e.setThirdPartyReview(d.thirdPartyReview());
            e.setSummaryType(truncate(d.summaryType(), 50));
            e.setFetchedAt(d.fetchedAt());
            return e;
        }).toList();
        repository.saveAll(toSave);
        log.debug("saveAll() | return=void");
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Fda510kDetail> findByKNumber(String kNumber) {
        log.debug("findByKNumber() | kNumber={}", kNumber);
        Optional<Fda510kDetail> result = kNumber == null
                ? Optional.empty()
                : repository.findById(kNumber.trim().toUpperCase(Locale.ROOT)).map(this::toDomain);
        log.debug("findByKNumber() | return={}", result.isPresent());
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> allKNumbers() {
        log.debug("allKNumbers()");
        Set<String> result = new HashSet<>(repository.findAllKNumbers());
        log.debug("allKNumbers() | return={}", result.size());
        return result;
    }

    private Fda510kDetail toDomain(Fda510kDetailEntity e) {
        return new Fda510kDetail(e.getKNumber(), e.getApplicantName(), e.getCity(), e.getState(),
                e.getCountryCode(), e.getDateReceived(), e.getDecisionDate(), e.getDecisionCode(),
                e.getDecisionDescription(), e.getClearanceType(), e.isThirdPartyReview(),
                e.getSummaryType(), e.getFetchedAt());
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
