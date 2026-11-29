# ROI-1: Longitudinal ROI Claim Tracking

> **Status:** In Progress
> **Created:** 2026-11-29
> **Prerequisite:** CT-1/CT-2 (Frontier Claim Tracker) — complete
> **Goal:** Track how healthcare AI vendors' ROI claims evolve over time, detect
> escalations and contradictions, and surface them in a dedicated dashboard.

---

## Motivation

Healthcare AI vendors routinely make quantitative ROI assertions ("40% reduction
in documentation time", "$2M annual savings per health system") that escalate over
time without new evidence. Nobody is systematically tracking this longitudinal
drift. The existing Frontier Claim Tracker already classifies `COST_CLAIM` and
`OUTCOME_CLAIM` types with verdicts, but quantitative values are trapped in free
text — no programmatic comparison is possible.

This slice adds structured numeric extraction to the existing claim pipeline and
builds a dedicated ROI Watch dashboard that shows per-company claim evolution
over time.

---

## Phase 1 (This Slice) — Structured ROI Extraction + Dashboard

### Domain Changes

**Add 3 nullable fields to `FrontierClaim` domain record:**
- `claimedMetric` (String) — what's being measured: "documentation time",
  "cost savings", "readmission rate", "diagnostic accuracy"
- `claimedValue` (String) — the quantitative assertion: "40%", "$2M",
  "6 hours earlier" (kept as String for flexibility — values like "2-3x" or
  "up to 50%" don't parse cleanly to BigDecimal)
- `claimedUnit` (String) — "percent", "USD", "hours", "rate"

These fields are nullable — existing claims and non-quantitative claims will
have null values. Only `COST_CLAIM` and `OUTCOME_CLAIM` types are expected to
populate them consistently.

### Persistence Changes

**Add 3 columns to `frontier_claims` table:**
- `claimed_metric` VARCHAR(255) nullable
- `claimed_value` VARCHAR(255) nullable
- `claimed_unit` VARCHAR(100) nullable

Add corresponding fields to `FrontierClaimEntity` + mapper methods in
`FrontierClaimAdapter`.

### Prompt Template Changes

**Enhance `claim-classifier.txt`:**
- Add `METRIC`, `VALUE`, `UNIT` extraction fields to the output format for
  COST_CLAIM and OUTCOME_CLAIM types
- Add worked examples showing extraction:
  - "reduces documentation time by 40%" -> METRIC: documentation time |
    VALUE: 40% | UNIT: percent
  - "$2M annual savings per health system" -> METRIC: cost savings |
    VALUE: $2M | UNIT: USD
  - "detects sepsis 6 hours earlier" -> METRIC: sepsis detection lead time |
    VALUE: 6 | UNIT: hours

### Adapter Changes

**Enhance `ClaimClassifierAdapter.parseResponse()`:**
- Parse new `METRIC:`, `VALUE:`, `UNIT:` fields from pipe-delimited output
- Pass through to `FrontierClaim` constructor

### Port Changes

**Add to `FrontierClaimPort`:**
- `findByTypeIn(List<ClaimType> types)` — query COST_CLAIM + OUTCOME_CLAIM
  together

**Add to `FrontierClaimRepository`:**
- `findByClaimTypeInOrderByDetectedAtDesc(List<String> types)`

### Service Changes

**Add `RoiClaimService` (domain service):**
- `getRoiClaims()` — returns all COST_CLAIM + OUTCOME_CLAIM sorted by
  detectedAt desc
- `getRoiClaimsByCompany(String company)` — per-company filtered
- `getRoiEvolution()` — groups claims by company, sorts chronologically,
  returns a `List<RoiCompanyTimeline>` for the UI

**New domain record `RoiCompanyTimeline`:**
- `company` (String)
- `claims` (List<FrontierClaim>) — chronological
- `claimCount` (int)
- `evidenceBackedCount` (int)
- `marketingHypeCount` (int)
- `latestClaim` (FrontierClaim)
- `hasEscalation` (boolean) — true if quantitative values increased over time

### Web Changes

**New `RoiWatchController`:**
- `GET /dashboard/roi` — main ROI Watch dashboard
  - Tier-gated: FREE sees top 5 companies, SUBSCRIBER sees all
  - Model attributes: roiTimelines, companyCounts, chartData
- `GET /dashboard/roi/{company}` — per-company detail page

**New Thymeleaf templates:**
- `roi-watch.html` — company cards showing claim count, evidence ratio,
  latest claim, verdict distribution badge. Filter by company dropdown.
  Chart.js timeline showing claim volume per company over time.
- `roi-company-detail.html` — chronological claim list for a single company,
  with escalation/contradiction highlights. Prior vs current claim
  comparison cards (Reversal Watch pattern).

### Navigation

Add "ROI Watch" to the dashboard nav menu under the Intelligence section.

### Tests

- `FrontierClaimTest` — verify new fields accepted, nullable behavior
- `FrontierClaimAdapterTest` — round-trip persistence of new fields
- `ClaimClassifierAdapterTest` — parsing METRIC/VALUE/UNIT from LLM output
- `RoiClaimServiceTest` — timeline grouping, escalation detection
- `RoiWatchControllerTest` — MockMvc for both endpoints, tier gating
- Target: ~15-20 new tests

---

## Phase 2 (Future) — ROI Claim Snapshots

Periodic `RoiClaimSnapshot` (modeled on `TrendSnapshot`) capturing per-company
ROI claim state weekly. Enables momentum tracking: which companies are ramping
up claims, which are getting more evidence-backed, which are escalating numbers.

## Phase 3 (Future) — ROI Intelligence Layer

`ClaimEvolution` records linking prior-to-new claims. ROI Scorecard per company.
"ROI Reality Check" newsletter section. Public `/roi` page as a destination for
analysts and procurement teams.

---

## Files to Create/Modify

### Create
- `domain/model/RoiCompanyTimeline.java` — domain record
- `domain/service/RoiClaimService.java` — domain service
- `web/controller/RoiWatchController.java` — Thymeleaf controller
- `templates/roi-watch.html` — main dashboard
- `templates/roi-company-detail.html` — per-company detail

### Modify
- `domain/model/FrontierClaim.java` — add 3 fields
- `infrastructure/persistence/FrontierClaimEntity.java` — add 3 columns
- `infrastructure/persistence/FrontierClaimAdapter.java` — mapper updates
- `infrastructure/persistence/FrontierClaimRepository.java` — new query
- `domain/port/outbound/FrontierClaimPort.java` — new method
- `infrastructure/ai/ClaimClassifierAdapter.java` — parse new fields
- `resources/prompts/claim-classifier.txt` — extraction instructions
- Navigation template (shared nav fragment) — add menu item
