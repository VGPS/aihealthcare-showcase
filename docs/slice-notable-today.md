# Slice — "Notable Today" Admin Panel

**Project:** AIHealthcare (Spring AI)
**Owner:** Bill Blackmon
**Status:** Shipped 2026-12-19
**Created:** 2026-12-19

---

## 1. Problem / Motivation

The app ingests ~30-40 articles/day in production (measured directly against the live RDS
database over the trailing 28 days, Nov 21 – Dec 18 2026: avg ~36/day, range 10–84). No
reasonable amount of manual review time can skim every article for the ones that would
actually draw a layman's attention — outrageous marketing hype, a lawsuit alleging an
AI-induced death, a device malfunction, a privacy breach, or a freshly surfaced payer-
litigation or workforce-displacement event.

The key realization: the app already classifies for exactly these signals, just scattered
across four independent trackers that each run on their own schedule and queue their own
`PENDING_REVIEW` rows for manual approval:

- **Frontier Claim Tracker** (CT-1/CT-2) — `FrontierClaim.hypeSeverity()`, SEVERE tier
  specifically defined as "a clinician or patient could be misled into a care decision."
- **Liability Registry** (LT-1/2/3) — `LiabilityIncident.incidentType() == WRONGFUL_DEATH`,
  and `harmType()` in `DEVICE_MALFUNCTION` / `PRIVACY_BREACH`.
- **Payer Litigation** (PAY-1) — any newly proposed `PayerLitigationEvent`.
- **Workforce Displacement** (WF-1) — any newly proposed `WorkforceDisplacementEvent`.

So "which article from today's harvest deserves a second look" doesn't need a fifth
classifier — it's a merge-and-filter query over data the other four pipelines already
produced, at zero additional LLM cost.

---

## 2. Goals

- A **Notable Today** card on the existing `/admin/pipelines` page (not a new route) —
  this is a review aid for the admin, not a new public-facing feature.
- Surfaces, for a rolling 24-hour window from page load:
  - `FrontierClaim` rows with `hypeSeverity == SEVERE`
  - `LiabilityIncident` rows with `incidentType == WRONGFUL_DEATH`
  - `LiabilityIncident` rows with `harmType == DEVICE_MALFUNCTION`
  - `LiabilityIncident` rows with `harmType == PRIVACY_BREACH`
  - Newly proposed (`PENDING_REVIEW`) `PayerLitigationEvent` rows
  - Newly proposed (`PENDING_REVIEW`) `WorkforceDisplacementEvent` rows
- Grouped by reason, each item links back to its source tracker's admin page for review.
- Items still sitting in `PENDING_REVIEW` are visibly labeled as such, with the card's own
  description explaining what that status means — these are unverified LLM proposals, not
  confirmed facts, and the admin decided (2026-12-19) that showing them same-day matters more
  than waiting for the next manual review pass, as long as the pending status is unambiguous.
- Zero new LLM calls, zero new scheduler, zero new table — purely a read-time merge of
  data the other four pipelines' existing classifiers already wrote.

## 3. Out of Scope

- **Deal-signal / sentiment-extreme triggers.** Discussed as optional extensions but not
  built — the four existing trigger conditions already cover the motivating cases (hype,
  death, device harm, privacy breach, new litigation/displacement). Add later if a real gap
  shows up.
- **Deep links to the exact row.** `admin-liability.html`, `admin-payer-litigation.html`, and
  `admin-workforce-displacement.html` have no per-row anchor or query-string filter today, so
  the liability/payer/workforce links land on the general admin list page, not a highlighted
  row. The Frontier Claim Tracker is the one exception — `/dashboard/claims` already supports
  `?company=` filtering, so that link is scoped to the claim's company. Adding row anchors to
  the other three pages is a small, separate follow-up if the unscoped links prove annoying
  in practice.
- **Public visibility.** This lives on `/admin/pipelines`, which is ADMIN-role-gated by
  `SecurityConfig`. Showing unreviewed "AI caused a death" proposals to the public is exactly
  the risk the LT-1/LT-2 disclaimers on `/liability` already warn against — this panel is a
  review queue, not a publication.
- **Caching.** Article/claim/incident volume (~36 articles/day, correspondingly small claim
  and incident counts) is cheap enough to merge fresh on every page load. Add a Caffeine
  cache only if `/admin/pipelines` load time becomes a real complaint.

---

## 4. Domain Model (`domain.model`)

### `NotableReason`
```java
public enum NotableReason {
    SEVERE_HYPE,                  // FrontierClaim.hypeSeverity() == SEVERE
    WRONGFUL_DEATH,                // LiabilityIncident.incidentType() == WRONGFUL_DEATH
    DEVICE_MALFUNCTION,            // LiabilityIncident.harmType() == DEVICE_MALFUNCTION
    PRIVACY_BREACH,                // LiabilityIncident.harmType() == PRIVACY_BREACH
    NEW_PAYER_LITIGATION,          // PayerLitigationEvent, status == PENDING_REVIEW
    NEW_WORKFORCE_DISPLACEMENT     // WorkforceDisplacementEvent, status == PENDING_REVIEW
}
```

### `NotableItem`
```java
public record NotableItem(
        String sourceId,       // claimId / incidentId / caseId / eventId from the source tracker
        NotableReason reason,
        String headline,       // short display label built from the source record
        String detailPath,     // link back to the source tracker's admin/public page
        boolean pendingReview, // true if the underlying record's status is PENDING_REVIEW
        Instant occurredAt     // detectedAt / createdAt from the source record, for sort/filter
) {}
```

Both are pure Java records/enums in `domain.model` — no Spring, no Lombok, matching domain
package purity rules.

---

## 5. Domain Service (`domain.service.NotableTodayService`)

Pure Java, constructor-injected with the four outbound ports the other trackers already use
(`FrontierClaimPort`, `LiabilityIncidentPort`, `PayerLitigationPort`,
`WorkforceDisplacementPort`) — no new port methods were needed. One public method:

```java
List<NotableItem> findNotableSince(Instant since)
```

Internally: four private `findX(since)` helpers, each filtering the matching port's existing
`findAll()`/`findByStatus()` result set by the relevant enum field and a timestamp cutoff,
building a `NotableItem` per hit. Results are merged and sorted by `occurredAt` descending.
Mirrors the existing `RoiClaimService` pattern (domain service calling ports directly, wired
as a `@Bean` in `AppConfig`, no logging per the domain-package convention — pure records and
services in `domain.*` omit per-method log statements since `@Slf4j` isn't available there).

---

## 6. Wiring

- New `@Bean notableTodayService(...)` in `AppConfig`, constructing
  `NotableTodayService` from the four existing ports — same pattern as
  `roiClaimService`/`frontierClaimService`.
- `AdminPipelineController` gained one more constructor dependency
  (`NotableTodayService`) and, in the existing `pipelines()` handler, calls
  `findNotableSince(Instant.now().minus(Duration.ofHours(24)))`, groups the result into a
  `Map<NotableReason, List<NotableItem>>`, and adds it plus a per-item formatted-timestamp
  map to the model — same shape as the existing `preFlightWarnings`/`noisySources` model
  attributes on that controller.
- `admin-pipelines.html` gained one new card ("Notable Today"), placed between the existing
  "Competitor Source Health" and "Pipeline Run History" cards, reusing that page's card
  markup (`bg-white rounded-lg shadow-sm p-6 mt-6` wrapper, `th:each` grouped rows,
  alternating-row striping). Empty state ("Nothing notable in the last 24 hours.") matches
  the page's existing empty-state pattern. The card's own description text explains what
  "Pending Review" means inline, per the review-status decision above.

---

## 7. Testing

`NotableTodayServiceTest` — 9 cases covering: severe-hype inclusion, mild-hype exclusion,
window-boundary exclusion, wrongful-death inclusion, device-malfunction inclusion regardless
of review status, exclusion of a liability incident matching neither trigger condition,
pending payer-litigation inclusion, pending workforce-displacement inclusion, and merged-sort
ordering across trackers. All mock the four ports — no DB, no LLM.

Run: `mvn test -Dtest=NotableTodayServiceTest`

---

## 8. Possible Future Extensions (not built)

- Row-level deep links on the liability/payer/workforce admin pages (anchor IDs or query
  filters), closing the "general list page" gap noted in §3.
- Additional trigger conditions (large `DealSignal` amounts, extreme `CompanySentiment`)
  if the four current triggers prove to miss real cases in practice.
- A daily digest email of the Notable Today contents, if checking the admin page manually
  proves to miss time-sensitive items — would reuse the existing `AdminNotificationPort`
  (OPS-1) rather than building new delivery infrastructure.
