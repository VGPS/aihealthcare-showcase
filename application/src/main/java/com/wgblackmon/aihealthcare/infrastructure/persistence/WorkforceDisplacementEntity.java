package com.wgblackmon.aihealthcare.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * JPA entity representing a row in the {@code workforce_displacement_events} table.
 *
 * <p>Enums ({@code eventType}, {@code status}) are stored as VARCHAR strings via
 * {@code name()} / {@code valueOf()} in the adapter — no {@code @Enumerated}
 * annotation is used, matching the project convention. All nullable domain
 * fields map to nullable columns with no DB DEFAULT so that Hibernate
 * {@code ddl-auto: update} never attempts an ALTER on existing rows.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Entity
@Table(name = "workforce_displacement_events")
public class WorkforceDisplacementEntity {

    @Id
    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "title", nullable = false, length = 500)
    private String title;

    @Column(name = "company", nullable = false, length = 500)
    private String company;

    @Column(name = "headcount_affected")
    private Integer headcountAffected;

    @Column(name = "function_affected", length = 200)
    private String functionAffected;

    @Column(name = "destination_country", length = 100)
    private String destinationCountry;

    @Column(name = "vendor_involved", length = 500)
    private String vendorInvolved;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public WorkforceDisplacementEntity() {}

    public String getEventId()                      { return eventId; }
    public void   setEventId(String v)              { this.eventId = v; }

    public String getEventType()                    { return eventType; }
    public void   setEventType(String v)            { this.eventType = v; }

    public String getStatus()                       { return status; }
    public void   setStatus(String v)               { this.status = v; }

    public String getTitle()                        { return title; }
    public void   setTitle(String v)                { this.title = v; }

    public String getCompany()                      { return company; }
    public void   setCompany(String v)              { this.company = v; }

    public Integer getHeadcountAffected()            { return headcountAffected; }
    public void    setHeadcountAffected(Integer v)   { this.headcountAffected = v; }

    public String getFunctionAffected()              { return functionAffected; }
    public void   setFunctionAffected(String v)      { this.functionAffected = v; }

    public String getDestinationCountry()            { return destinationCountry; }
    public void   setDestinationCountry(String v)    { this.destinationCountry = v; }

    public String getVendorInvolved()                { return vendorInvolved; }
    public void   setVendorInvolved(String v)        { this.vendorInvolved = v; }

    public LocalDate getEventDate()                  { return eventDate; }
    public void      setEventDate(LocalDate v)       { this.eventDate = v; }

    public String getSourceUrl()                    { return sourceUrl; }
    public void   setSourceUrl(String v)            { this.sourceUrl = v; }

    public String getNotes()                        { return notes; }
    public void   setNotes(String v)                { this.notes = v; }

    public Instant getCreatedAt()                   { return createdAt; }
    public void    setCreatedAt(Instant v)          { this.createdAt = v; }

    public Instant getUpdatedAt()                   { return updatedAt; }
    public void    setUpdatedAt(Instant v)          { this.updatedAt = v; }
}
