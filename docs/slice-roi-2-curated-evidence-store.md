# ROI-2: Curated ROI Evidence Store

> **Status:** In Progress
> **Created:** 2026-11-29
> **Prerequisite:** ROI-1 (Longitudinal ROI Claim Tracking) — complete
> **Goal:** Build a curated, source-weighted evidence database for healthcare AI ROI
> claims — the "what's actually proven" layer alongside ROI-1's "what vendors are saying" layer.

---

## Motivation

ROI-1 tracks vendor claim drift from news articles (mostly LOW confidence). But the
real value is curated primary research: Bain/Bessemer surveys, Vizient data, NEJM
randomized trials, HFMA revenue cycle reports. These carry HIGH/MED confidence,
sample sizes, confidence intervals, and evidence types (rct/observational/survey).

As enterprise AI vendors compete for healthcare market share over the next 1-2 years,
the gap between vendor claims and independent evidence will widen. This tool tracks
both sides and surfaces the disparity.

## Data Source

`docs/ROI_AI/healthcare-ai-roi-2026.md` — 62 curated claims (C01-C62) from ~28
primary sources (S01-S21, P01-P13, N01-N09), compiled via Perplexity research.

---

## Phase 1 (This Slice) — Domain + Persistence + Seed Data + Admin UI

### New Domain Types
- 6 enums: `RoiSourceType`, `ReliabilityTier`, `RoiMeasurementType`, `EvidenceType`, `ConfidenceLevel`, `ReviewStatus`
- 2 records: `RoiSource` (source registry), `RoiClaim` (evidence record)
- 2 ports: `RoiSourcePort`, `RoiClaimPort`
- 1 service: `RoiEvidenceService` (CRUD + approve/reject + filtering)

### Persistence
- 2 entities: `RoiSourceEntity`, `RoiClaimEntity`
- 2 repositories + 2 adapters
- Seed data: ~28 sources + ~62 claims in data.sql

### Admin UI
- `/admin/roi-evidence` — source table, pending claim queue, full claims list
- CRUD for sources and claims, approve/reject workflow

### Tests
- Domain record validation, service tests, adapter round-trip, controller MockMvc
- Target: ~25-30 new tests

---

## Phase 2 (Future) — Public UI + REST + Gap Analysis

- Public `/roi-evidence` page with source-weighted evidence display
- REST at `/api/v1/roi/sources` and `/api/v1/roi/claims`
- Gap analysis: vendor claims (Tier 4-5) vs independent evidence (Tier 1-2)
- The killer feature: side-by-side "vendor says X, trial shows Y"

---

## Phase 3 (Future) — Automated Source Monitoring

- Scheduled checks of primary sources around expected publish dates
- Monthly Perplexity broad discovery search for new surveys/case studies
- Review queue with human approval gate
- Staleness flagging for claims older than 18 months
