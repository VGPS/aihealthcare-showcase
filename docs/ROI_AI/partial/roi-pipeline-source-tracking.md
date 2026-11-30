---
title: Source Tracking and Pipeline Design for Healthcare AI ROI Data
compiled: 2026-11-29
companion_to: healthcare-ai-roi-2026.md
purpose: Proposed section for healthcare-ai-roi-2026.md. Claude Code should review it and merge it as a new section (suggested heading "11. Source tracking and pipeline design"), then reconcile source IDs with the existing registry.
status: proposal, not yet implemented
---

# Source Tracking and Pipeline Design

## Note for Claude Code

- This file is meant to be merged into `healthcare-ai-roi-2026.md` as a new section. It was written without access to the current local copy, which you may have already changed. Reconcile any overlap with your edits rather than overwriting them.
- Source IDs here use the `P` prefix (P01, P02, ...) to avoid collisions with S01 to S18 in the main doc. Where a source already has an S-ID, use the existing one.
- Items marked "unverified" were not checked at their source and need confirmation before being added to the registry.

## 1. Recommendation

Use both approaches, with different jobs:

1. **Scheduled checks of a small registry of primary sources.** This is the stable layer. Most ROI evidence comes from a handful of annual reports.
2. **Periodic broad searches.** These discover new sources and fill gaps. Results go to a review queue, never directly into the claim store.

Reason: nearly all ROI data is self-reported or vendor-written. Secondary web content repeats primary figures and often distorts them (for example, labeling realized ROI as projected). Reading the primary source each time avoids that drift.

## 2. Primary sources to track

No source publishes live ROI data. Most are annual or one-time reports.

| ID | Source | Gives you | Type | Cadence | URL |
|---|---|---|---|---|---|
| P01 | Bessemer Venture Partners with Bain & Company, Healthcare AI ROI Scorecard | Realized ROI by use case, 226 executives | Survey (self-reported) | Annual (about Sept/Oct) | https://www.bvp.com/atlas/the-2026-healthcare-ai-roi-scorecard |
| P02 | Vizient, State of AI in Healthcare | Mean and median ROI, 416 leaders at 385 systems | Survey (self-reported) | Annual (Nov) | https://www.vizient.com/insights/reports/state-of-ai-in-healthcare/adoption-roi-and-workforce |
| P03 | Menlo Ventures, State of AI in Healthcare | Spend by category ($3.7B in 2026, up 2.5x); 550-executive survey. Spend data, not ROI. | VC market analysis plus survey | Annual (Oct/Nov) | https://menlovc.com/perspective/2026-the-state-of-ai-in-healthcare/ |
| P04 | Qventus, CIO report (Beyond the Pilot) | Scaling and ROI-measurement gaps, 60+ leaders | Survey (publisher is a vendor) | Annual (April) | https://www.qventus.com/resources/blog/the-ai-pilot-to-payoff-gap-is-widening-heres-what-60-health-system-cios-told-us-about-closing-it/ |
| P05 | Peterson Health Technology Institute (PHTI), AI Taskforce | Independent evaluations; found ambient scribes reduce burnout but financial return is unclear | Independent | Irregular | https://www.phti.org/collaboration/ai-taskforce/ |
| P06 | ONC/ASTP Data Briefs (AHA IT supplement) | Government adoption data; 71% of hospitals used predictive AI in 2024 | Government | Annual | https://healthit.gov/data/data-briefs/hospital-trends-use-evaluation-and-governance-predictive-ai-2023-2024/ |

### Candidates to verify (unverified)

- SEC EDGAR filings and earnings calls of public vendors and providers (audited customer outcomes).
- PubMed (peer-reviewed outcomes) via NCBI E-utilities.
- KLAS Research and HFMA surveys (revenue cycle focus; may be paywalled).
- Rock Health funding reports (investment, not ROI).
- McKinsey and Black Book (currently only seen second-hand through P-level or S-level secondary sources; locate the originals).

## 3. Source weighting

Rank when sources conflict:

1. Independent evaluation (P05) and government data (P06)
2. Peer-reviewed and audited sources (PubMed, SEC filings, unverified)
3. Industry surveys (P01, P02, P04)
4. Journalism that cites a primary source
5. Vendor-authored content and self-published case studies

Never merge figures from different populations into one number. P01 (3.5x) and P02 (3.2x mean) are different surveys, not contradictory.

## 4. Proposed pipeline

1. **Registry table** with one row per source: id, name, url, source_type, cadence, expected_publish_month, last_checked_at, last_seen_version, reliability_tier.
2. **Scheduled check job.** Around each expected publish month, fetch the registry URL, or run a narrow search such as "[source name] [next year] report". Check every few weeks for annual reports, not daily. Record a content hash or published date to detect new versions.
3. **Extraction.** When a new version appears, extract claims into the claim record shape in Section 8 of the main doc. Keep source_id, sample_size, measurement_type (realized, projected, vendor_claim), self_reported, confidence, period.
4. **Broad discovery search, monthly.** Search for new surveys and case studies. Write candidates to a review queue with their source, date, and reason. A human or a separate validation step approves them before they enter the claim store.
5. **Conflict handling** per Section 3. Store conflicting claims side by side with their source tier.
6. **Staleness.** Every claim has a period. Flag claims older than about 18 months, and show the period wherever the number is displayed.
7. **Display rules.** Always show the source, sample size, and the "self-reported" qualifier. Do not present any figure as audited fact.

## 5. Suggested schema sketch (PostgreSQL)

```sql
CREATE TABLE roi_source (
  id                   TEXT PRIMARY KEY,           -- e.g. P01
  name                 TEXT NOT NULL,
  url                  TEXT NOT NULL,
  source_type          TEXT NOT NULL,              -- survey | independent | government | vendor | journalism
  reliability_tier     SMALLINT NOT NULL,          -- 1 (highest) to 5
  cadence              TEXT NOT NULL,              -- annual | irregular
  expected_publish_month SMALLINT,
  last_checked_at      TIMESTAMPTZ,
  last_seen_version    TEXT                        -- content hash or published date
);

CREATE TABLE roi_claim (
  claim_id         TEXT PRIMARY KEY,               -- e.g. C10
  source_id        TEXT NOT NULL REFERENCES roi_source(id),
  statement        TEXT NOT NULL,
  metric           TEXT NOT NULL,
  value            NUMERIC,
  unit             TEXT,
  measurement_type TEXT NOT NULL,                  -- realized | projected | vendor_claim
  segment          TEXT,
  use_case         TEXT,
  sample_size      INTEGER,
  period           TEXT,
  self_reported    BOOLEAN NOT NULL DEFAULT TRUE,
  confidence       TEXT NOT NULL,                  -- HIGH | MED | LOW
  review_status    TEXT NOT NULL DEFAULT 'pending' -- pending | approved | rejected
);
```

## 6. Open questions for review

- Where should the scheduled job live (Spring `@Scheduled`, or an external scheduler), and what is the fetch budget per run?
- Which LLM step extracts claims, and what validation checks (value found verbatim in the source text) gate approval?
- Should the review queue be a table, a file in `docs/ROI_AI`, or both?
