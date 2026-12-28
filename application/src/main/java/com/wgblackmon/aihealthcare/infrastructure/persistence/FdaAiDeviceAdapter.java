package com.wgblackmon.aihealthcare.infrastructure.persistence;

import com.wgblackmon.aihealthcare.domain.model.FdaAiDevice;
import com.wgblackmon.aihealthcare.domain.port.outbound.FdaAiDevicePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * JPA-backed implementation of {@link FdaAiDevicePort} (FDA-1).
 *
 * <p>{@link #saveAll} upserts by submission number in one batch: existing rows have every
 * field refreshed (FDA corrects names and dates), new numbers are inserted, and a number
 * missing from a later CSV keeps its old row and old last-seen timestamp. Nothing is deleted.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Slf4j
@Component
public class FdaAiDeviceAdapter implements FdaAiDevicePort {

    private static final int COMPANY_MAX = 500;
    private static final int PANEL_MAX = 100;
    private static final int PRODUCT_CODE_MAX = 20;

    private final FdaAiDeviceRepository repository;

    public FdaAiDeviceAdapter(FdaAiDeviceRepository repository) {
        log.debug("FdaAiDeviceAdapter() | repository={}", repository.getClass().getSimpleName());
        this.repository = repository;
    }

    @Override
    @Transactional
    public void saveAll(List<FdaAiDevice> devices) {
        log.debug("saveAll() | count={}", devices.size());
        List<String> numbers = devices.stream().map(FdaAiDevice::submissionNumber).toList();
        Map<String, FdaAiDeviceEntity> existing = repository.findAllById(numbers).stream()
                .collect(Collectors.toMap(FdaAiDeviceEntity::getSubmissionNumber, Function.identity()));
        List<FdaAiDeviceEntity> toSave = new ArrayList<>(devices.size());
        for (FdaAiDevice device : devices) {
            FdaAiDeviceEntity entity = existing.getOrDefault(device.submissionNumber(), new FdaAiDeviceEntity());
            entity.setSubmissionNumber(device.submissionNumber());
            entity.setDeviceName(device.deviceName());
            entity.setCompanyName(truncate(device.companyName(), COMPANY_MAX));
            entity.setDecisionDate(device.decisionDate());
            entity.setPanel(truncate(device.panel(), PANEL_MAX));
            entity.setProductCode(truncate(device.productCode(), PRODUCT_CODE_MAX));
            entity.setLastSeenOnFdaList(device.lastSeenOnFdaList());
            toSave.add(entity);
        }
        repository.saveAll(toSave);
        log.debug("saveAll() | return=void");
    }

    @Override
    @Transactional(readOnly = true)
    public List<FdaAiDevice> findAll() {
        log.debug("findAll()");
        List<FdaAiDevice> result = repository.findAll().stream().map(this::toDomain).toList();
        log.debug("findAll() | return={}", result.size());
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FdaAiDevice> findBySubmissionNumber(String submissionNumber) {
        log.debug("findBySubmissionNumber() | submissionNumber={}", submissionNumber);
        Optional<FdaAiDevice> result = submissionNumber == null
                ? Optional.empty()
                : repository.findById(submissionNumber.trim().toUpperCase(Locale.ROOT)).map(this::toDomain);
        log.debug("findBySubmissionNumber() | return={}", result);
        return result;
    }

    private FdaAiDevice toDomain(FdaAiDeviceEntity e) {
        return new FdaAiDevice(e.getSubmissionNumber(), e.getDeviceName(), e.getCompanyName(),
                e.getDecisionDate(), e.getPanel(), e.getProductCode(), e.getLastSeenOnFdaList());
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
