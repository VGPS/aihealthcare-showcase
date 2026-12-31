package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;
import com.wgblackmon.aihealthcare.domain.model.CampaignHitCount;
import com.wgblackmon.aihealthcare.domain.port.outbound.CampaignHitPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JPA-backed implementation of {@link CampaignHitPort}.
 *
 * <p>Saves one row per tagged page view. Counts are grouped in Java by UTC day, path, source and
 * campaign rather than in SQL, which keeps the query database-neutral; the table stays small
 * because only UTM-tagged views are ever written.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
@Slf4j
@Component
public class CampaignHitAdapter implements CampaignHitPort {

    private final CampaignHitRepository repository;

    public CampaignHitAdapter(CampaignHitRepository repository) {
        log.debug("CampaignHitAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void save(CampaignHit hit) {
        log.debug("save() | path={}, source={}, campaign={}", hit.path(), hit.source(), hit.campaign());
        CampaignHitEntity entity = new CampaignHitEntity();
        entity.setOccurredAt(hit.occurredAt());
        entity.setPath(hit.path());
        entity.setSource(hit.source());
        entity.setMedium(hit.medium());
        entity.setCampaign(hit.campaign());
        repository.save(entity);
        log.debug("save() | return=void");
    }

    @Override
    public List<CampaignHitCount> countsSince(Instant since) {
        log.debug("countsSince() | since={}", since);
        Map<String, long[]> grouped = new LinkedHashMap<>();
        Map<String, CampaignHitCount> keys = new LinkedHashMap<>();
        for (CampaignHitEntity e : repository.findByOccurredAtGreaterThanEqual(since)) {
            LocalDate day = e.getOccurredAt().atZone(ZoneOffset.UTC).toLocalDate();
            String key = day + "|" + e.getPath() + "|" + e.getSource() + "|" + e.getCampaign();
            grouped.computeIfAbsent(key, k -> new long[1])[0]++;
            keys.putIfAbsent(key, new CampaignHitCount(day, e.getPath(), e.getSource(), e.getCampaign(), 0));
        }
        List<CampaignHitCount> result = new ArrayList<>();
        for (Map.Entry<String, long[]> entry : grouped.entrySet()) {
            CampaignHitCount k = keys.get(entry.getKey());
            result.add(new CampaignHitCount(k.day(), k.path(), k.source(), k.campaign(), entry.getValue()[0]));
        }
        log.debug("countsSince() | return={}", result.size());
        return result;
    }
}
