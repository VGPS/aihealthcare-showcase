package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * JPA entity representing a row in the {@code maude_ai_device_clearance} table —
 * the FDA AI/ML-enabled device clearance-number allowlist backing
 * {@code MaudeAiDeviceClearancePort}.
 *
 * <p>One row per FDA authorization number scraped from FDA's public AI-Enabled
 * Medical Devices list page. Rows are upserted on every monthly scrape and never
 * deleted (the allowlist only grows — MD-1 decision).
 *
 * @author  Bill Blackmon
 * @version 1.1
 * @since   2026-12-19
 * @updated 2026-12-22 — added companyName (manufacturer) column for company-discovery wiring
 */
@Entity
@Table(name = "maude_ai_device_clearance")
public class MaudeAiDeviceClearanceEntity {

    @Id
    @Column(name = "clearance_number", length = 30)
    private String clearanceNumber;

    @Column(name = "device_name", length = 500)
    private String deviceName;

    @Column(name = "company_name", length = 500)
    private String companyName;

    @Column(name = "last_seen_on_fda_list", nullable = false)
    private Instant lastSeenOnFdaList;

    public MaudeAiDeviceClearanceEntity() {}

    public String  getClearanceNumber()                { return clearanceNumber; }
    public void    setClearanceNumber(String v)        { this.clearanceNumber = v; }

    public String  getDeviceName()                     { return deviceName; }
    public void    setDeviceName(String v)             { this.deviceName = v; }

    public String  getCompanyName()                    { return companyName; }
    public void    setCompanyName(String v)            { this.companyName = v; }

    public Instant getLastSeenOnFdaList()              { return lastSeenOnFdaList; }
    public void    setLastSeenOnFdaList(Instant v)     { this.lastSeenOnFdaList = v; }
}
