# ROI Architecture — Two Complementary Systems

> **Last updated:** 2026-11-30
> **Commits:** `9c5442f1` (ROI-1) + `6cf1fd8a` (ROI-2)
> **Total new tests:** 77 (20 + 57)

---

## Overview

The ROI layer is two complementary systems tracking healthcare AI return-on-investment
claims from opposite ends of the confidence spectrum:

| System | Confidence | Data Source | Update Method | URL |
|--------|-----------|-------------|---------------|-----|
| **ROI Watch** (ROI-1) | LOW — vendor assertions from news | LLM claim classifier pipeline | Automated via `ClaimClassifierAdapter` | `/dashboard/roi` |
| **ROI Evidence Store** (ROI-2) | HIGH/MED — primary research | Curated seed data + admin CRUD | Manual with approve/reject workflow | `/admin/roi-evidence` |

Together they answer: *"What do vendors claim, and what does the evidence actually show?"*

---

## ROI-1: Longitudinal ROI Claim Tracking

**Purpose:** Track how healthcare AI vendors' ROI claims evolve over time — detect
escalations, contradictions, and marketing hype drift.

### How It Works

1. The existing `ClaimClassifierAdapter` extracts `COST_CLAIM` and `OUTCOME_CLAIM`
   types from harvested news articles via the `claim-classifier.txt` prompt.
2. ROI-1 added 3 structured fields to `FrontierClaim`: `claimedMetric`, `claimedValue`,
   `claimedUnit` — parsed from pipe positions 7/8/9 in the LLM output.
3. `RoiClaimService` groups these claims by company, sorts chronologically, computes
   verdict ratios, and detects numeric escalation (first vs last `claimedValue`).
4. The dashboard renders per-company timelines with Chart.js grouped bar charts.

### Domain Records

- `RoiCompanyTimeline` — company name, chronological claims list, verdict counts
  (`evidenceBackedCount`, `marketingHypeCount`), `hasEscalation` flag, computed
  `evidenceRatio()` and `hypeRatio()` methods

### Key Files

| Layer | File | Purpose |
|-------|------|---------|
| Domain | `FrontierClaim.java` | +3 nullable trailing fields (metric/value/unit) |
| Domain | `RoiCompanyTimeline.java` | Per-company claim aggregation record |
| Domain | `RoiClaimService.java` | Grouping, chronological sort, escalation detection |
| Port | `FrontierClaimPort.java` | +`findByTypeIn()` for COST_CLAIM + OUTCOME_CLAIM |
| Adapter | `ClaimClassifierAdapter.java` | METRIC/VALUE/UNIT parsing from LLM output |
| Prompt | `claim-classifier.txt` | ROI extraction section for COST/OUTCOME claims |
| Web | `RoiWatchController.java` | `/dashboard/roi` + `/dashboard/roi/{company}` |
| Template | `roi-watch.html` | Chart.js bar chart, company cards, verdict distribution |
| Template | `roi-company-detail.html` | Chronological claim cards with ROI pills |

### Tier Gating

- FREE: top 5 companies visible
- SUBSCRIBER: all companies visible

### Tests (20)

- `RoiCompanyTimelineTest` — 6 tests (validation, ratios, defensive copy)
- `RoiClaimServiceTest` — 9 tests (delegation, case-insensitive filter, escalation)
- `RoiWatchControllerTest` — 5 MockMvc tests

---

## ROI-2: Curated ROI Evidence Store

**Purpose:** Maintain a source-weighted database of verified ROI claims from primary
research — surveys (Bain, Bessemer), randomized trials (NEJM), government data (CMS),
revenue cycle reports (HFMA), and SEC filings.

### How It Works

1. Claims are seeded from `docs/ROI_AI/healthcare-ai-roi-2026.md` — a 542-line
   Perplexity-compiled research document with 62 curated claims from 28+ sources.
2. Each source has a `ReliabilityTier` (1-5): Tier 1 = peer-reviewed RCTs,
   Tier 5 = vendor self-reports.
3. Claims carry rich metadata: `BigDecimal` value with precision, CI intervals
   (`ci95Lower`/`ci95Upper`), p-values, sample sizes, evidence types, and a
   `selfReported` flag.
4. New claims enter as `PENDING` and require admin approval before surfacing.

### Domain Enums (6)

| Enum | Values | Purpose |
|------|--------|---------|
| `RoiSourceType` | SURVEY, INDEPENDENT, GOVERNMENT, VENDOR, JOURNALISM, PEER_REVIEWED, VC_RESEARCH, INDUSTRY_RESEARCH | Classifies the publishing organization |
| `ReliabilityTier` | TIER_1 through TIER_5 | Stored as int (1-5); Tier 1 = highest confidence |
| `RoiMeasurementType` | REALIZED, PROJECTED, VENDOR_CLAIM | Whether the ROI was actually measured or just claimed |
| `EvidenceType` | RCT, OBSERVATIONAL, MODELING, PERSPECTIVE, EDITORIAL, SURVEY, VENDOR_CLAIM | Study methodology |
| `ConfidenceLevel` | HIGH, MED, LOW | Overall claim confidence assessment |
| `ReviewStatus` | PENDING, APPROVED, REJECTED | Admin review workflow state |

### Domain Records (2)

**`RoiSource`** (9 fields):
- `id`, `name`, `url`, `sourceType`, `reliabilityTier`, `cadence`,
  `expectedPublishMonth`, `lastCheckedAt`, `lastSeenVersion`

**`RoiClaim`** (20 fields):
- `claimId`, `sourceId`, `statement`, `metric`, `value` (BigDecimal), `unit`,
  `measurementType`, `segment`, `useCase`, `sampleSize`, `period`, `selfReported`,
  `confidence`, `evidenceType`, `ci95Lower` (BigDecimal), `ci95Upper` (BigDecimal),
  `pValue` (BigDecimal), `reviewStatus`, `createdAt`, `updatedAt`

### Ports

**`RoiSourcePort`** (5 methods): save, findAll, findById, deleteById, findByReliabilityTier

**`RoiClaimPort`** (12 methods): save, saveAll, findAll, findById, deleteById,
findBySourceId, findByConfidence, findByReviewStatus, findBySegment, findByUseCase,
findByEvidenceType, findApproved

### Service

**`RoiEvidenceService`** — domain service (no Spring deps), wired via `AppConfig`:
- Full CRUD for sources and claims
- `approveClaim(id)` / `rejectClaim(id)` — creates new record with updated status + timestamp
- `getPendingClaims()` — pending review queue
- `getDistinctSegments()` / `getDistinctUseCases()` — dynamic filter population

### Persistence

| Table | Entity | Key Columns |
|-------|--------|-------------|
| `roi_source` | `RoiSourceEntity` | id VARCHAR PK, reliabilityTier INT (1-5) |
| `roi_claim` | `RoiClaimEntity` | claimId VARCHAR PK, sourceId FK, value DECIMAL(20,6), ci95Lower/Upper DECIMAL(20,6), pValue DECIMAL(10,6) |

### Admin UI

**`/admin/roi-evidence`** (`RoiEvidenceAdminController`):
- Source registry table with tier badges, add/delete
- Pending review queue (amber section) with approve/reject per claim
- Full claims table with filter bar (Confidence / Segment / Use Case / Evidence Type)
- Add Claim form with all 20 fields including CI bounds and p-value

### Seed Data (data.sql)

- **44 sources** (S01-S21, P01-P13, N01-N09): NEJM AI, Bain Healthcare, Bessemer,
  HFMA, Vizient, CMS, SEC EDGAR, McKinsey, Deloitte, etc.
- **41 claims** (C01-C41): BigDecimal precision, WHERE NOT EXISTS guards for idempotency

### Tests (57)

- `RoiSourceTest` — 7 tests (compact constructor validation)
- `RoiClaimTest` — 10 tests (validation, nullable fields, CI intervals)
- `RoiEvidenceServiceTest` — 15 tests (CRUD delegation, approve/reject, distinct values)
- `RoiSourceAdapterTest` — 6 tests (round-trip, tier sort, nullable Instant)
- `RoiClaimAdapterTest` — 11 tests (BigDecimal precision, all query methods)
- `RoiEvidenceAdminControllerTest` — 8 MockMvc tests (list, filters, CRUD, auth)

---

## How the Two Systems Relate

```
News Articles ──▶ ClaimClassifierAdapter ──▶ FrontierClaim (COST/OUTCOME types)
                                                   │
                                            ROI-1: RoiClaimService
                                                   │
                                            /dashboard/roi  (what vendors CLAIM)
                                                   ▼
                                        ┌─────── GAP VIEW ───────┐
                                        │  Vendor says X          │
                                        │  Trial shows Y          │
                                        └─────────────────────────┘
                                                   ▲
                                            /admin/roi-evidence  (what's PROVEN)
                                                   │
                                            ROI-2: RoiEvidenceService
                                                   │
Primary Research ──▶ Seed Data / Admin CRUD ──▶ RoiClaim (curated + reviewed)
```

**ROI-1** is the automated, high-volume, low-confidence layer — it catches every vendor
claim as it appears in the news cycle.

**ROI-2** is the curated, low-volume, high-confidence layer — it anchors reality with
peer-reviewed trials, independent surveys, and government data.

The gap between them is the product's core value proposition.

---

## Future Phases

### ROI-2 Phase 2 — Public UI + Gap Analysis
- Public `/roi-evidence` page with source-weighted evidence display
- REST at `/api/v1/roi/sources` and `/api/v1/roi/claims`
- Side-by-side "vendor says X, trial shows Y" gap view — the killer feature

### ROI-2 Phase 3 — Automated Source Monitoring
- Scheduled checks around expected publish dates (`expectedPublishMonth`)
- Monthly Perplexity discovery search for new surveys/case studies
- Staleness flagging for claims older than 18 months

### ROI-1 Phase 2 — Snapshots
- Weekly `RoiClaimSnapshot` capturing per-company claim state
- Momentum tracking: who's ramping claims, who's getting more evidence-backed

### ROI-1 Phase 3 — Intelligence Layer
- `ClaimEvolution` records linking prior-to-new claims
- ROI Scorecard per company
- "ROI Reality Check" newsletter section
- Public `/roi` destination page for analysts and procurement teams
