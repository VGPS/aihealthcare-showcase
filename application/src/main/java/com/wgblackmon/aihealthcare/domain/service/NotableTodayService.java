package com.wgblackmon.aihealthcare.domain.service;

import com.wgblackmon.aihealthcare.domain.model.FrontierClaim;
import com.wgblackmon.aihealthcare.domain.model.HarmType;
import com.wgblackmon.aihealthcare.domain.model.HypeSeverity;
import com.wgblackmon.aihealthcare.domain.model.IncidentStatus;
import com.wgblackmon.aihealthcare.domain.model.IncidentType;
import com.wgblackmon.aihealthcare.domain.model.LiabilityIncident;
import com.wgblackmon.aihealthcare.domain.model.NotableItem;
import com.wgblackmon.aihealthcare.domain.model.NotableReason;
import com.wgblackmon.aihealthcare.domain.model.PayerCaseStatus;
import com.wgblackmon.aihealthcare.domain.model.PayerLitigationEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceDisplacementEvent;
import com.wgblackmon.aihealthcare.domain.model.WorkforceEventStatus;
import com.wgblackmon.aihealthcare.domain.port.outbound.FrontierClaimPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.LiabilityIncidentPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.PayerLitigationPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.WorkforceDisplacementPort;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Domain service backing the "Notable Today" admin panel.
 *
 * <p>Surfaces items from the already-running Frontier Claim Tracker, Liability Registry,
 * Payer Litigation, and Workforce Displacement trackers that would likely draw a layman's
 * attention — severe marketing hype, a wrongful-death lawsuit, a device malfunction or
 * privacy-breach harm claim, or a freshly proposed payer-litigation/workforce-displacement
 * event — within a trailing time window. Every trigger condition reads a field those
 * trackers' own LLM classifiers already populated; this service performs no classification
 * of its own and makes no LLM calls.
 *
 * <p>No Spring or Lombok dependencies — wired through {@code AppConfig}.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-19
 * @updated 2026-12-19
 */
public class NotableTodayService {

    private final FrontierClaimPort claimPort;
    private final LiabilityIncidentPort liabilityPort;
    private final PayerLitigationPort payerLitigationPort;
    private final WorkforceDisplacementPort workforceDisplacementPort;

    public NotableTodayService(FrontierClaimPort claimPort,
                                LiabilityIncidentPort liabilityPort,
                                PayerLitigationPort payerLitigationPort,
                                WorkforceDisplacementPort workforceDisplacementPort) {
        this.claimPort = claimPort;
        this.liabilityPort = liabilityPort;
        this.payerLitigationPort = payerLitigationPort;
        this.workforceDisplacementPort = workforceDisplacementPort;
    }

    /**
     * Finds every notable item detected since the given instant, most recent first.
     *
     * @param since the start of the lookback window (e.g. {@code Instant.now().minus(24h)})
     * @return notable items across all four trackers, sorted by occurrence time descending
     */
    public List<NotableItem> findNotableSince(Instant since) {
        List<NotableItem> items = new ArrayList<>();
        items.addAll(findSevereHypeClaims(since));
        items.addAll(findLiabilityItems(since));
        items.addAll(findPendingPayerLitigation(since));
        items.addAll(findPendingWorkforceDisplacement(since));
        items.sort(Comparator.comparing(NotableItem::occurredAt).reversed());
        return items;
    }

    private List<NotableItem> findSevereHypeClaims(Instant since) {
        List<NotableItem> items = new ArrayList<>();
        for (FrontierClaim claim : claimPort.findAll()) {
            if (claim.hypeSeverity() != HypeSeverity.SEVERE) {
                continue;
            }
            if (claim.detectedAt() == null || claim.detectedAt().isBefore(since)) {
                continue;
            }
            String headline = claim.company() + " — " + claim.claimType().name();
            String detailPath = "/dashboard/claims?company=" + claim.company();
            items.add(new NotableItem(claim.claimId(), NotableReason.SEVERE_HYPE, headline,
                    detailPath, false, claim.detectedAt()));
        }
        return items;
    }

    private List<NotableItem> findLiabilityItems(Instant since) {
        List<NotableItem> items = new ArrayList<>();
        for (LiabilityIncident incident : liabilityPort.findAll()) {
            if (incident.createdAt() == null || incident.createdAt().isBefore(since)) {
                continue;
            }
            NotableReason reason = liabilityReasonFor(incident);
            if (reason == null) {
                continue;
            }
            boolean pendingReview = incident.status() == IncidentStatus.PENDING_REVIEW;
            items.add(new NotableItem(incident.incidentId(), reason, incident.title(),
                    "/admin/liability", pendingReview, incident.createdAt()));
        }
        return items;
    }

    private NotableReason liabilityReasonFor(LiabilityIncident incident) {
        if (incident.incidentType() == IncidentType.WRONGFUL_DEATH) {
            return NotableReason.WRONGFUL_DEATH;
        }
        if (incident.harmType() == HarmType.DEVICE_MALFUNCTION) {
            return NotableReason.DEVICE_MALFUNCTION;
        }
        if (incident.harmType() == HarmType.PRIVACY_BREACH) {
            return NotableReason.PRIVACY_BREACH;
        }
        return null;
    }

    private List<NotableItem> findPendingPayerLitigation(Instant since) {
        List<NotableItem> items = new ArrayList<>();
        for (PayerLitigationEvent event : payerLitigationPort.findByStatus(PayerCaseStatus.PENDING_REVIEW)) {
            if (event.createdAt() == null || event.createdAt().isBefore(since)) {
                continue;
            }
            items.add(new NotableItem(event.caseId(), NotableReason.NEW_PAYER_LITIGATION,
                    event.caseCaption(), "/admin/payer-litigation", true, event.createdAt()));
        }
        return items;
    }

    private List<NotableItem> findPendingWorkforceDisplacement(Instant since) {
        List<NotableItem> items = new ArrayList<>();
        for (WorkforceDisplacementEvent event :
                workforceDisplacementPort.findByStatus(WorkforceEventStatus.PENDING_REVIEW)) {
            if (event.createdAt() == null || event.createdAt().isBefore(since)) {
                continue;
            }
            items.add(new NotableItem(event.eventId(), NotableReason.NEW_WORKFORCE_DISPLACEMENT,
                    event.title(), "/admin/workforce-displacement", true, event.createdAt()));
        }
        return items;
    }
}
