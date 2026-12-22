package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.MaudeAiDeviceClearance;
import com.wgblackmon.aihealthcare.domain.port.outbound.MaudeAiDeviceClearancePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * JPA-backed implementation of {@link MaudeAiDeviceClearancePort}.
 *
 * <p>{@link #saveAll} upserts by {@code clearanceNumber}: an existing row has its
 * device name and last-seen timestamp refreshed, a new number is inserted. Rows
 * are never deleted — a clearance number missing from a later FDA scrape keeps
 * its old row (and its old {@code lastSeenOnFdaList}), per the MD-1 decision that
 * the allowlist only ever grows.
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-19
 * @updated 2026-12-22 — persists companyName; added allCompanyNames()
 */
@Slf4j
@Component
public class MaudeAiDeviceClearanceAdapter implements MaudeAiDeviceClearancePort {

    private static final int DEVICE_NAME_MAX = 500;
    private static final int COMPANY_NAME_MAX = 500;

    private final MaudeAiDeviceClearanceRepository repository;

    public MaudeAiDeviceClearanceAdapter(MaudeAiDeviceClearanceRepository repository) {
        log.debug("MaudeAiDeviceClearanceAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    public void saveAll(List<MaudeAiDeviceClearance> clearances) {
        log.debug("saveAll() | count={}", clearances.size());
        for (MaudeAiDeviceClearance clearance : clearances) {
            MaudeAiDeviceClearanceEntity entity = repository.findById(clearance.clearanceNumber())
                    .orElseGet(MaudeAiDeviceClearanceEntity::new);
            entity.setClearanceNumber(clearance.clearanceNumber());
            entity.setDeviceName(truncate(clearance.deviceName(), DEVICE_NAME_MAX));
            entity.setCompanyName(truncate(clearance.companyName(), COMPANY_NAME_MAX));
            entity.setLastSeenOnFdaList(clearance.lastSeenOnFdaList());
            repository.save(entity);
        }
        log.debug("saveAll() | return=void");
    }

    @Override
    public Set<String> allClearanceNumbers() {
        log.debug("allClearanceNumbers()");
        Set<String> result = new HashSet<>(repository.findAllClearanceNumbers());
        log.debug("allClearanceNumbers() | return={}", result.size());
        return result;
    }

    @Override
    public Set<String> allCompanyNames() {
        log.debug("allCompanyNames()");
        Set<String> result = new HashSet<>(repository.findDistinctCompanyNames());
        log.debug("allCompanyNames() | return={}", result.size());
        return result;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
