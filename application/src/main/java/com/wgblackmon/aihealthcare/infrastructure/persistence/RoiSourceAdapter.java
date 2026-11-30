package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.ReliabilityTier;
import com.wgblackmon.aihealthcare.domain.model.RoiSource;
import com.wgblackmon.aihealthcare.domain.model.RoiSourceType;
import com.wgblackmon.aihealthcare.domain.port.outbound.RoiSourcePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JPA adapter implementing {@link RoiSourcePort}.
 *
 * <p>Maps between {@link RoiSource} domain records and {@link RoiSourceEntity}
 * JPA entities. The {@code reliabilityTier} is stored as an integer and
 * loaded via {@link ReliabilityTier#fromValue(int)}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-11-29
 * @updated 2026-11-29
 */
@Slf4j
@Component
public class RoiSourceAdapter implements RoiSourcePort {

    private final RoiSourceRepository repository;

    public RoiSourceAdapter(RoiSourceRepository repository) {
        log.debug("RoiSourceAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(RoiSource source) {
        log.debug("save() | id={}", source.id());
        repository.save(toEntity(source));
        log.debug("save() | return=void");
    }

    @Override
    public List<RoiSource> findAll() {
        log.debug("findAll()");
        List<RoiSource> result = new ArrayList<>();
        for (RoiSourceEntity e : repository.findAllByOrderByReliabilityTierAscNameAsc()) {
            result.add(toDomain(e));
        }
        log.debug("findAll() | return={} sources", result.size());
        return result;
    }

    @Override
    public Optional<RoiSource> findById(String id) {
        log.debug("findById() | id={}", id);
        Optional<RoiSource> result = repository.findById(id).map(this::toDomain);
        log.debug("findById() | return={}", result.isPresent() ? result.get().id() : "empty");
        return result;
    }

    @Override
    public void deleteById(String id) {
        log.debug("deleteById() | id={}", id);
        repository.deleteById(id);
        log.debug("deleteById() | return=void");
    }

    @Override
    public List<RoiSource> findByReliabilityTier(int tier) {
        log.debug("findByReliabilityTier() | tier={}", tier);
        List<RoiSource> result = new ArrayList<>();
        for (RoiSourceEntity e : repository.findByReliabilityTier(tier)) {
            result.add(toDomain(e));
        }
        log.debug("findByReliabilityTier() | return={} sources", result.size());
        return result;
    }

    private RoiSourceEntity toEntity(RoiSource s) {
        RoiSourceEntity e = new RoiSourceEntity();
        e.setId(s.id());
        e.setName(s.name());
        e.setUrl(s.url());
        e.setSourceType(s.sourceType().name());
        e.setReliabilityTier(s.reliabilityTier().value());
        e.setCadence(s.cadence());
        e.setExpectedPublishMonth(s.expectedPublishMonth());
        e.setLastCheckedAt(s.lastCheckedAt());
        e.setLastSeenVersion(s.lastSeenVersion());
        return e;
    }

    private RoiSource toDomain(RoiSourceEntity e) {
        return new RoiSource(
                e.getId(),
                e.getName(),
                e.getUrl(),
                RoiSourceType.valueOf(e.getSourceType()),
                ReliabilityTier.fromValue(e.getReliabilityTier()),
                e.getCadence(),
                e.getExpectedPublishMonth(),
                e.getLastCheckedAt(),
                e.getLastSeenVersion()
        );
    }
}
