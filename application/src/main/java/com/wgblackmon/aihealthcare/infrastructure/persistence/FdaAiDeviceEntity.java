package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * JPA entity for a row in the {@code fda_ai_device} table, the FDA AI Device Tracker's
 * (FDA-1) own copy of FDA's AI-enabled device list.
 *
 * <p>One row per FDA submission number. Rows are upserted on every refresh and never
 * deleted. Independent of {@code maude_ai_device_clearance} (the MD-1 allowlist), which
 * keeps its own rows for its own purpose.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Entity
@Table(name = "fda_ai_device")
public class FdaAiDeviceEntity {

    @Id
    @Column(name = "submission_number", length = 30)
    private String submissionNumber;

    @Column(name = "device_name", columnDefinition = "TEXT")
    private String deviceName;

    @Column(name = "company_name", length = 500)
    private String companyName;

    @Column(name = "decision_date")
    private LocalDate decisionDate;

    @Column(name = "panel", length = 100)
    private String panel;

    @Column(name = "product_code", length = 20)
    private String productCode;

    @Column(name = "last_seen_on_fda_list", nullable = false)
    private Instant lastSeenOnFdaList;

    public FdaAiDeviceEntity() {}

    public String    getSubmissionNumber()            { return submissionNumber; }
    public void      setSubmissionNumber(String v)    { this.submissionNumber = v; }

    public String    getDeviceName()                  { return deviceName; }
    public void      setDeviceName(String v)          { this.deviceName = v; }

    public String    getCompanyName()                 { return companyName; }
    public void      setCompanyName(String v)         { this.companyName = v; }

    public LocalDate getDecisionDate()                { return decisionDate; }
    public void      setDecisionDate(LocalDate v)     { this.decisionDate = v; }

    public String    getPanel()                       { return panel; }
    public void      setPanel(String v)               { this.panel = v; }

    public String    getProductCode()                 { return productCode; }
    public void      setProductCode(String v)         { this.productCode = v; }

    public Instant   getLastSeenOnFdaList()           { return lastSeenOnFdaList; }
    public void      setLastSeenOnFdaList(Instant v)  { this.lastSeenOnFdaList = v; }
}
