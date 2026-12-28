package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * JPA entity for a row in {@code fda_510k_detail}: the FDA AI Device Tracker's (FDA-1) copy of
 * the FDA's public 510(k) record for one device. One row per K number; upserted, never deleted.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
@Entity
@Table(name = "fda_510k_detail")
public class Fda510kDetailEntity {

    @Id
    @Column(name = "k_number", length = 30)
    private String kNumber;

    @Column(name = "applicant_name", length = 500)
    private String applicantName;

    @Column(name = "city", length = 200)
    private String city;

    @Column(name = "state", length = 50)
    private String state;

    @Column(name = "country_code", length = 10)
    private String countryCode;

    @Column(name = "date_received")
    private LocalDate dateReceived;

    @Column(name = "decision_date")
    private LocalDate decisionDate;

    @Column(name = "decision_code", length = 20)
    private String decisionCode;

    @Column(name = "decision_description", length = 200)
    private String decisionDescription;

    @Column(name = "clearance_type", length = 100)
    private String clearanceType;

    @Column(name = "third_party_review")
    private boolean thirdPartyReview;

    @Column(name = "summary_type", length = 50)
    private String summaryType;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    public Fda510kDetailEntity() {}

    public String    getKNumber()                    { return kNumber; }
    public void      setKNumber(String v)            { this.kNumber = v; }

    public String    getApplicantName()              { return applicantName; }
    public void      setApplicantName(String v)      { this.applicantName = v; }

    public String    getCity()                       { return city; }
    public void      setCity(String v)               { this.city = v; }

    public String    getState()                      { return state; }
    public void      setState(String v)              { this.state = v; }

    public String    getCountryCode()                { return countryCode; }
    public void      setCountryCode(String v)        { this.countryCode = v; }

    public LocalDate getDateReceived()               { return dateReceived; }
    public void      setDateReceived(LocalDate v)    { this.dateReceived = v; }

    public LocalDate getDecisionDate()               { return decisionDate; }
    public void      setDecisionDate(LocalDate v)    { this.decisionDate = v; }

    public String    getDecisionCode()               { return decisionCode; }
    public void      setDecisionCode(String v)       { this.decisionCode = v; }

    public String    getDecisionDescription()        { return decisionDescription; }
    public void      setDecisionDescription(String v){ this.decisionDescription = v; }

    public String    getClearanceType()              { return clearanceType; }
    public void      setClearanceType(String v)      { this.clearanceType = v; }

    public boolean   isThirdPartyReview()            { return thirdPartyReview; }
    public void      setThirdPartyReview(boolean v)  { this.thirdPartyReview = v; }

    public String    getSummaryType()                { return summaryType; }
    public void      setSummaryType(String v)        { this.summaryType = v; }

    public Instant   getFetchedAt()                  { return fetchedAt; }
    public void      setFetchedAt(Instant v)         { this.fetchedAt = v; }
}
