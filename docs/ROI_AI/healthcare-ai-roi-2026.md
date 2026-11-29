---
title: ROI of AI Investments in Healthcare (2026), including Revenue Cycle Management
compiled: 2026-11-29
purpose: Reference input for the AIHealthcare application (Java / Spring AI). Intended for Claude Code to digest, analyze, and use for product, content, and data-model decisions.
updated: 2026-11-29 (merged source tracking, source verification, and NEJM evidence; see sections 11 to 14)
reliability_note: Nearly all ROI figures are self-reported survey estimates or vendor claims, not audited. See the confidence tags and the "Corrections" section.
---

# ROI of AI Investments in Healthcare (2026)

## 0. How to use this document (for Claude Code)

- Every claim has a **confidence tag**: `[HIGH]` primary source read directly, `[MED]` reputable secondary reporting of a primary source, `[LOW]` vendor-authored or single-source claim.
- Claims carry an ID (`C01`, `C02`, ...) and the source ID (`S01`, ...) from Section 9. Use these IDs as stable references if you ingest the claims into a database.
- Section 8 is a proposed claim record shape and a list of analysis tasks. Sections 1 to 7 are the evidence.
- Sections 11 to 14 hold the source-tracking pipeline design, source verification results, and NEJM randomized-trial evidence (independent tier). Claim IDs C40 to C62 live there; source IDs use `P` (registry) and `N` (NEJM) prefixes.
- Do not present any figure to end users as audited fact. Always show the source and "self-reported" qualifier.

## 1. Executive summary

- Healthcare AI buyers report average realized returns of about 3x (Bain/Bessemer 3.5x; Vizient 3.2x mean, 2.5x median). `[HIGH]` (S01, S02)
- Revenue cycle management (RCM) leads at 4.0x realized ROI. `[HIGH]` (S01)
- Clinical AI lags (provider clinical 2.9x per Bain/Bessemer; clinical care 2.1x per Vizient). `[HIGH]` (S01, S02)
- Measurement is the weak point: only 4% of health systems have scaled AI with measurable outcomes, and 80% struggle to quantify returns. `[HIGH]` (S03)
- Independent evidence is more cautious than surveys: NEJM AI trials show ambient scribes reduce burnout, but time savings are small or vendor-specific and no financial return was measured (sections 13 and 14). `[HIGH]`
- Implication: the fastest-proving, most measurable use cases are administrative and financial (denials, prior authorization, coding, referral intake, documentation).

## 2. Headline benchmarks

| ID | Claim | Conf. | Source |
|---|---|---|---|
| C01 | Survey of 226 healthcare executives across 65 use cases (providers, payers, pharma) found average realized ROI of 3.5x. | HIGH | S01 |
| C02 | Typical time to realize ROI is about 12 months versus about 24 months buyers expected. | HIGH | S01 |
| C03 | About 40% of use cases exceeded expectations; 54% of organizations saw material ROI within the first year. | HIGH | S01 |
| C04 | Enterprise buyers typically require about 3x ROI before funding at scale. | HIGH | S01 |
| C05 | Vizient survey (416 senior leaders, 385 US health systems, fielded April to May 2026): mean ROI 3.2x, median 2.5x, nearly two-thirds of deployments at 2x or more. | HIGH | S02 |
| C06 | Vizient ROI figures are self-reported estimates of annual net return relative to annual AI investment, not audited or independently verified. | HIGH | S02 |
| C07 | Only 17% of Vizient ROI leaders reported AI-related layoffs; 59% redesigned roles, 56% redeployed staff, 53% reduced overtime, 21% reduced headcount through attrition. | HIGH | S02 |

Methodology notes for C01 to C04 (from S01): figures are realized, self-reported returns on money already spent, not projections. The page gives no respondent counts by segment, confidence intervals, or ROI formula. It treats recorded returns as a floor, because planned headcount reductions were largely not yet executed.

## 3. ROI by segment and use case

### 3.1 Bain/Bessemer realized ROI (S01) `[HIGH]`

| Segment | Use case | Realized ROI |
|---|---|---:|
| Provider | Revenue cycle | 4.0x |
| Provider | Front office | 3.1x |
| Provider | Clinical | 2.9x |
| Payer | Claims | 3.4x |
| Payer | Provider network | 3.3x |
| Payer | Member engagement | 3.2x |
| Pharma | Preclinical discovery | 3.4x |
| Pharma | Commercial | 2.6x |
| Pharma | Clinical development | 2.3x |

ROI drivers (S01): provider RCM is driven by speed to output and increased revenue, with reduced FTE cost close behind. Provider clinical AI returns come from better decisions and quality; cost and revenue effects barely register. Pharma value is hard to attribute in a one-year window.

### 3.2 Vizient median returns by area (S02, as previously reported; category figures not re-verified in this revision) `[MED]`

- Less widely adopted areas (pharmacy, supply chain, utilization management): median about 3.0x.
- Widely adopted areas: clinical care about 2.1x; patient access about 2.0x.
- Becker's Hospital Review confirms that some of the strongest returns come from less widely adopted applications (S04).

## 4. Revenue cycle management (RCM)

RCM is the business side of getting paid: registration and eligibility checks, prior authorization, coding, claim submission, denial management, appeals, and payment posting.

### 4.1 RCM benchmarks

| ID | Claim | Conf. | Source |
|---|---|---|---|
| C10 | Provider RCM AI realized ROI is 4.0x, the highest of all use cases; 67% of RCM solutions run as semi- or fully autonomous agents. | HIGH | S01 |
| C11 | 63% of organizations use AI in the revenue cycle and 15% report positive ROI (HFMA/FinThrive survey, fielded Oct to Nov 2024, 101 organizations). Older data; likely understates the 2026 position. | MED | S05, S06, S20 |
| C14 | 27% of healthcare finance professionals say their organizations are actively deploying AI at scale across multiple functions, and 53% are running pilots in select areas (HFMA Revenue Cycle of the Future survey, Feb 2026, 95 respondents). Separate survey from C11. | MED | S19 |
| C12 | McKinsey estimates full-scale AI can cut cost-to-collect by 30 to 60%. Black Book found multi-function adopters report a 27% drop in cost-to-collect and a 6% rise in net patient revenue. | LOW | S07 |
| C13 | Among organizations with formal ROI thresholds, the most common hurdle is 3.0x to 3.9x (Bain/KLAS). Likely originates from the KLAS and Bain report "Healthcare IT Investment: AI Moves from Pilot to Production" (Oct 2025); original not yet read. | MED | S08, S21 |

### 4.2 Reported impact by RCM function (vendor-reported ranges) `[LOW]`

| Function | Reported impact | Source |
|---|---|---|
| Denial prevention / claim scrubbing | 25 to 50% fewer denials within about 6 months; clean claim rates 98%+ | S09 |
| Prior authorization | 80 to 90% less staff time; first-pass approval 95%+ vs. 65 to 75% manual | S09, S10 |
| Eligibility verification | 40 to 60% fewer registration-caused denials | S10 |
| Computer-assisted coding | 30 to 40% fewer coding errors; 2 to 3x faster on simple cases | S10 |
| Accounts receivable | 15 to 30% fewer days in A/R; 20 to 40% lower cost-to-collect | S09 |
| Staff productivity | 2 to 3x more claims processed per FTE | S09 |

Treat these as upper-bound targets, not guarantees.

### 4.3 RCM case examples

| ID | Case | Result | Conf. | Source |
|---|---|---|---|---|
| C20 | Care New England (prior auth automation) | 83% clean submission rate, 80% faster turnaround, 2,841 staff hours saved, $644,000 avoided write-offs in one year; authorization-related denials down 55% | MED | S11, S12 |
| C21 | Regional multi-hospital system (prior auth, Claude on Amazon Bedrock, FHIR R4) | Packet assembly 9.2 min to 38 sec; 85% straight-through automation; initial denials 24.1% to 9.1%; $6.2M recurring annual savings; humans make every final decision | LOW (self-published case study) | S13 |
| C22 | Payback for prior-auth automation | About 12 to 18 months at typical enterprise pricing (derived from C20) | LOW | S07 |

### 4.4 RCM context and risks

- Prior authorization denials rose 31% year over year in 2026, and 75% of insurers already use AI for prior auth. `[LOW]` (S11, S12)
- Hospitals spent about $43B in 2025 collecting from insurers, $18B of it on denials. `[LOW]` (S12)
- Denial rates move with payer behavior, case mix, and policy changes, so RCM ROI is easy to overstate. Set a pre-go-live baseline from metrics finance already reports, and count recovered revenue net of licenses, compute, and reviewer time. `[LOW]` (S14)
- Pays back first where there is high volume, structured data, labeled history, a trusted baseline metric, and a short feedback loop: pre-submission denial prediction, denial work-queue prioritization, coding validation. `[LOW]` (S14)

### 4.5 RCM ROI formula

```
annual_value = revenue_protected_or_recovered
             + operating_cost_removed
             + financial_value_of_capacity_created
             - (technology + integration + implementation + governance + change_costs)

roi_multiple = annual_value_gross / fully_loaded_investment
```

A "3x case" means annualized measurable value is at least three times the fully loaded investment, using conservative assumptions and an agreed measurement window (S08).

## 5. Health system examples (non-RCM and mixed) `[MED]`

| Organization | Result | Source |
|---|---|---|
| CommonSpirit | More than $100M value in FY2025 across 242 live applications | S15 |
| Penn Medicine | Projects $105M in AI benefits by FY2028 | S15 |
| Mount Sinai | Projects $50M bottom-line impact this year, more than 3-to-1 ROI | S15 |
| Boston Children's | About 60,000 hours reclaimed, more than $7M in redeployed labor | S15 |
| UT Health San Antonio | Referral processing cut from 15 to 20 min to about 2 min | S15 |
| OhioHealth (Qventus, vendor-reported) | About 13,000 excess hospital days avoided, $5.1M savings | S16 |

Earlier-turn examples (CommonSpirit, Penn, Boston Children's, UT Health San Antonio) were originally drawn from a roundup of health systems reporting AI ROI (S15); Mount Sinai is directly confirmed there.

## 6. The measurement problem

| ID | Claim | Conf. | Source |
|---|---|---|---|
| C30 | 42% of health systems deploy AI across multiple use cases, but only 4% have scaled it with measurable outcomes. | HIGH | S03 |
| C31 | 80% of technology leaders struggle to quantify AI returns; 39% have no benchmarking process. | HIGH | S03, S17 |
| C32 | Top ROI priorities: revenue generation (62%), hard-dollar cost savings (59%), patient outcome improvement and staff productivity (49% each). | MED | S03, S18 |
| C33 | Nearly 40% of executives explicitly demand a 2x to 3x return. | MED | S03 |
| C34 | Broader frameworks: UT Health San Antonio counts burnout reduction (replacing a nurse about $60K, a physician more than $300K), risk reduction, and margin/revenue gains. Johns Hopkins rule of thumb: require positive returns in at least two of three categories (clinical, operational, financial). | LOW | S15 (prior-turn research) |

## 7. Implications for the AIHealthcare application

1. **Lead with administrative and financial use cases** in content, search, and scoring; they show the fastest, most measurable payback (about 12 months).
2. **Always carry provenance**: source, sample size, date, "self-reported" flag, and a confidence tag per claim.
3. **Separate realized from projected ROI.** S01 reports realized returns; do not label them projected.
4. **Normalize to a common definition**: ROI multiple, payback months, and ROI category (revenue, cost, capacity, quality, risk).
5. **Distinguish vendor-authored claims** (LOW) from survey research and journalism, and weight them accordingly.
6. **Support the 3x hurdle**: buyers commonly need about 3x; show how a claimed result compares to 2x, 3x, and 4x thresholds.
7. **Track total cost of ownership** (integration, data prep, clinical validation, training, monitoring) and a realization rate for time savings, which are often omitted.

## 8. Suggested data shape and analysis tasks

Proposed claim record (adapt to the existing PostgreSQL schema):

```json
{
  "claim_id": "C10",
  "statement": "Provider RCM AI realized ROI is 4.0x",
  "metric": "roi_multiple",
  "value": 4.0,
  "unit": "x",
  "measurement_type": "realized | projected | vendor_claim",
  "segment": "provider",
  "use_case": "revenue_cycle",
  "sample_size": 226,
  "period": "2026",
  "self_reported": true,
  "confidence": "HIGH | MED | LOW",
  "source_id": "S01",
  "source_url": "https://www.bvp.com/atlas/the-2026-healthcare-ai-roi-scorecard"
}
```

Suggested tasks for Claude Code:

- Ingest Sections 2 to 6 as claim records and validate that each has a source URL and confidence tag.
- Flag conflicting figures (for example S01 average 3.5x vs. S02 mean 3.2x are different surveys and populations, not contradictions).
- Identify gaps: independent (non-vendor) RCM outcome data, payer-side ROI, and Vizient category-level data to re-verify in Section 3.2.
- Propose how the app should display ROI evidence with qualifiers.

## 9. Corrections to earlier drafts

- Earlier text described Bain/Bessemer figures as "projected ROI". The primary source states these are **realized**, self-reported returns. Corrected above.
- Earlier text said a Qventus survey found "74% of health system technology leaders need ROI within about a year". That is not supported. The 74% in the Qventus research refers to reliance on EHR vendors as an obstacle (S18). Removed.
- The earlier mention of vendor ROI (Sword Health 3.2:1, Hello Heart) came from an unrated site and has been dropped here.

- The earlier claim combined the 63%, 27% and 15% figures as one survey. They come from two surveys (see C11 and C14). Corrected.
- Black Book (27% cost-to-collect drop, 6% revenue lift) and McKinsey (30 to 60%, "3 to 5x in 24 months") figures were only seen second-hand; originals not located. Kept at LOW confidence.

## 10. Source registry

| ID | Source | URL |
|---|---|---|
| S01 | Bessemer Venture Partners with Bain & Company, The 2026 Healthcare AI ROI Scorecard (2026-09-30) | https://www.bvp.com/atlas/the-2026-healthcare-ai-roi-scorecard |
| S02 | Vizient press release, AI deployments deliver average ROI of 3.2x (2026-11-12) | https://www.vizient.com/newsroom/news-releases/vizient-healthcare-ai-deployments-deliver-an-average-roi-of-3-2x |
| S02b | Vizient report, The state of AI in healthcare: adoption, ROI, and workforce | https://www.vizient.com/insights/reports/state-of-ai-in-healthcare/adoption-roi-and-workforce |
| S03 | Qventus, Beyond the Pilot: How CIOs Are Operationalizing AI (April 2026, 60+ health system leaders) | https://www.qventus.com/wp-content/uploads/2026/04/Qventus-Beyond-the-Pilot-How-CIOs-are-operationalizing-AI-across-health-systems-in-2026.pdf |
| S04 | Becker's Hospital Review, Health systems report 3.2x average return on AI investments | https://www.beckershospitalreview.com/healthcare-information-technology/ai/health-systems-report-3-2x-average-return-on-ai-investments/ |
| S05 | Human Medical Billing, AI RCM: 63% adopted, 15% paid off (cites 2024 HFMA/FinThrive survey) | https://humanmedicalbilling.com/blog/ai-revenue-cycle-management-63-percent-adopted-15-percent-paid-off/ |
| S06 | Assembly, State of AI in RCM 2026 benchmarks | https://aiassemblylines.com/resources/state-of-ai-revenue-cycle-management-2026-benchmarks |
| S07 | Stealth Agents, AI RCM automation statistics 2026 (cites McKinsey, Black Book) | https://stealthagents.com/research/ai-revenue-cycle-management-automation-statistics-2026 |
| S08 | Vee Healthtek, AI in RCM: A 3x ROI Framework (cites Bain/KLAS) | https://www.veehealthtek.com/why-us/points-of-view/ai-revenue-cycle-management-roi-framework |
| S09 | QuickIntell, State of AI in Healthcare RCM 2026 (vendor) | https://quickintell.com/ai-revenue-cycle-management/state-of-ai-rcm-2026 |
| S10 | EngineerBabu, AI RCM software in the USA 2026 (vendor) | https://engineerbabu.com/blog/ai-revenue-cycle-management-software-usa/ |
| S11 | ProMantra, AI-driven prior authorization guide (vendor) | https://promantra.us/blog/ai-driven-prior-authorization/ |
| S12 | Cureis, The Prior Authorization Bot War of 2026 | https://cureis.com/the-prior-authorization-bot-war-of-2026/ |
| S13 | Vatsal Shah, regional health system prior authorization case study (self-published) | https://shahvatsal.com/case-studies/healthcare-prior-authorization-ai-9days-38seconds-2026 |
| S14 | Intuceo, AI in RCM: where it pays back first | https://intuceo.com/2026/11/23/ |
| S15 | Becker's Hospital Review, 11 health systems reporting measurable AI ROI | https://www.beckershospitalreview.com/healthcare-information-technology/ai/11-health-systems-reporting-measurable-ai-roi/ |
| S16 | Qventus, OhioHealth announcement (vendor) | https://www.qventus.com/company/newsroom/ohiohealth-taps-qventus-to-automate-care-operations-across-the-enterprise/ |
| S17 | Qventus blog, The AI Pilot-to-Payoff Gap Is Widening | https://www.qventus.com/resources/blog/the-ai-pilot-to-payoff-gap-is-widening-heres-what-60-health-system-cios-told-us-about-closing-it/ |
| S18 | Fierce Healthcare, EHR dependence is a barrier to health system AI | https://www.fiercehealthcare.com/ai-and-machine-learning/ehr-dependence-acts-barrier-health-systems-implementing-ai-qventus |
| S19 | HFMA, The Revenue Cycle of the Future: AI boom and workflow redesigns (Feb 2026 survey, 95 respondents) | https://www.hfma.org/revenue-cycle/the-revenue-cycle-of-the-future-ai-boom-and-workflow-redesigns-accelerate-rev-cycle-transformation/ |
| S20 | FinThrive and HFMA, Untapped Opportunities to Transform RCM with AI and Automation (survey of 101 organizations, late 2024) | https://finthrive.com/hubfs/assets/docs/infographics/FinThrive_IG_Untapped-Opportunities-to-Transform-RCM-with-AI-Automation.pdf |
| S21 | Healthcare Dive, Healthcare AI investment focused on profit margins, ROI (KLAS and Bain report, Oct 2025) | https://www.healthcaredive.com/news/healthcare-ai-investment-focused-profit-margins-roi-bain-company-klas-research/802531/ |

## 11. Source tracking and pipeline design (proposal)

### 11.1 Recommendation

Use both approaches, with different jobs:

1. **Scheduled checks of a small registry of primary sources.** This is the stable layer. Most ROI evidence comes from a handful of annual reports.
2. **Periodic broad searches.** These discover new sources and fill gaps. Results go to a review queue, never directly into the claim store.

Reason: nearly all ROI data is self-reported or vendor-written. Secondary web content repeats primary figures and often distorts them (for example, labeling realized ROI as projected). Reading the primary source each time avoids that drift.

### 11.2 Primary sources to track

No source publishes live ROI data. Most are annual or one-time reports.

| ID | Source | Gives you | Type | Cadence | URL |
|---|---|---|---|---|---|
| P01 | Bessemer Venture Partners with Bain & Company, Healthcare AI ROI Scorecard | Realized ROI by use case, 226 executives | Survey (self-reported) | Annual (about Sept/Oct) | https://www.bvp.com/atlas/the-2026-healthcare-ai-roi-scorecard |
| P02 | Vizient, State of AI in Healthcare | Mean and median ROI, 416 leaders at 385 systems | Survey (self-reported) | Annual (Nov) | https://www.vizient.com/insights/reports/state-of-ai-in-healthcare/adoption-roi-and-workforce |
| P03 | Menlo Ventures, State of AI in Healthcare | Spend by category ($3.7B in 2026, up 2.5x); 550-executive survey. Spend data, not ROI. | VC market analysis plus survey | Annual (Oct/Nov) | https://menlovc.com/perspective/2026-the-state-of-ai-in-healthcare/ |
| P04 | Qventus, CIO report (Beyond the Pilot) | Scaling and ROI-measurement gaps, 60+ leaders | Survey (publisher is a vendor) | Annual (April) | https://www.qventus.com/resources/blog/the-ai-pilot-to-payoff-gap-is-widening-heres-what-60-health-system-cios-told-us-about-closing-it/ |
| P05 | Peterson Health Technology Institute (PHTI), AI Taskforce | Independent evaluations; found ambient scribes reduce burnout but financial return is unclear | Independent | Irregular | https://www.phti.org/collaboration/ai-taskforce/ |
| P06 | ONC/ASTP Data Briefs (AHA IT supplement) | Government adoption data; 71% of hospitals used predictive AI in 2024 | Government | Annual | https://healthit.gov/data/data-briefs/hospital-trends-use-evaluation-and-governance-predictive-ai-2023-2024/ |

#### Candidates to verify (unverified)

- SEC EDGAR filings and earnings calls of public vendors and providers (audited customer outcomes).
- PubMed (peer-reviewed outcomes) via NCBI E-utilities.
- KLAS Research and HFMA surveys (revenue cycle focus; may be paywalled).
- Rock Health funding reports (investment, not ROI).
- McKinsey and Black Book (currently only seen second-hand through P-level or S-level secondary sources; locate the originals).

### 11.3 Source weighting

Rank when sources conflict:

1. Independent evaluation (P05) and government data (P06)
2. Peer-reviewed and audited sources (PubMed, SEC filings, unverified)
3. Industry surveys (P01, P02, P04)
4. Journalism that cites a primary source
5. Vendor-authored content and self-published case studies

Never merge figures from different populations into one number. P01 (3.5x) and P02 (3.2x mean) are different surveys, not contradictory.

### 11.4 Proposed pipeline

1. **Registry table** with one row per source: id, name, url, source_type, cadence, expected_publish_month, last_checked_at, last_seen_version, reliability_tier.
2. **Scheduled check job.** Around each expected publish month, fetch the registry URL, or run a narrow search such as "[source name] [next year] report". Check every few weeks for annual reports, not daily. Record a content hash or published date to detect new versions.
3. **Extraction.** When a new version appears, extract claims into the claim record shape in Section 8 of the main doc. Keep source_id, sample_size, measurement_type (realized, projected, vendor_claim), self_reported, confidence, period.
4. **Broad discovery search, monthly.** Search for new surveys and case studies. Write candidates to a review queue with their source, date, and reason. A human or a separate validation step approves them before they enter the claim store.
5. **Conflict handling** per Section 3. Store conflicting claims side by side with their source tier.
6. **Staleness.** Every claim has a period. Flag claims older than about 18 months, and show the period wherever the number is displayed.
7. **Display rules.** Always show the source, sample size, and the "self-reported" qualifier. Do not present any figure as audited fact.

### 11.5 Suggested schema sketch (PostgreSQL)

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

### 11.6 Open questions for review

- Where should the scheduled job live (Spring `@Scheduled`, or an external scheduler), and what is the fetch budget per run?
- Which LLM step extracts claims, and what validation checks (value found verbatim in the source text) gate approval?
- Should the review queue be a table, a file in `docs/ROI_AI`, or both?

## 12. Verification of candidate sources

Verified means the source page or documentation was read on 2026-11-29. "Access" notes whether a pipeline can pull it automatically.

### 12.1 Summary

| ID | Source | Verified | Type | Machine access | Usable for ROI claims? |
|---|---|---|---|---|---|
| P07 | PubMed (NCBI E-utilities) | Yes | Peer-reviewed index | Free API | Yes, for peer-reviewed outcomes; ROI-specific studies are sparse |
| P08 | NEJM AI (via NEJM) | Yes | Peer-reviewed journal | Licensed connector; search returns excerpts | Yes, for rigorous trials and methodology; few direct ROI figures |
| P09 | SEC EDGAR | Yes | Government filings | Free API, 10 req/sec | Yes, for audited vendor and provider financials |
| P10 | KLAS Research | Yes | Industry research | Mostly paywalled; some free | Partly; headline findings via press and free reports |
| P11 | HFMA (with FinThrive, Solventum) | Yes | Industry surveys | Some free PDFs, some gated | Yes, for revenue cycle adoption and ROI |
| P12 | Rock Health | Yes | VC funding research | Public web pages | Funding only, not ROI |
| P13 | Black Book Research | Yes | Survey research | Press releases; reports paid | Low-medium; method is vendor-satisfaction ranking |
| P14 | McKinsey (30 to 60% cost-to-collect) | Not located | Consultancy | n/a | Original not found; treat as secondary only |
| n/a | RSC (Royal Society of Chemistry) | Checked, excluded | Chemistry journals | Connector available | No. Out of scope (chemistry and materials) |

### 12.2 Details per source

#### P07 PubMed (NCBI E-utilities)
- Base URL: `https://eutils.ncbi.nlm.nih.gov/entrez/eutils/`. Covers the Entrez system (38 databases).
- Limits: 3 requests per second without an API key, 10 per second with one. Run large jobs on weekends or 9 PM to 5 AM Eastern.
- Register a `tool` name and developer `email` with NCBI, and send both on every request. Unregistered heavy traffic may be blocked.
- Source: https://www.ncbi.nlm.nih.gov/books/NBK25497/
- Pipeline note: use a narrow query (for example "return on investment" AND "artificial intelligence" with date filters) and store PMIDs as the stable ID.

#### P08 NEJM AI (via the NEJM connector)
Search results from NEJM returned three relevant NEJM AI articles. Only search excerpts were read, not full texts, so treat these as pointers to read before extracting claims.
- Ambient AI Scribes in Clinical Practice: A Randomized Trial. Primary outcome was documentation time; compared two vendors against a control; study period Nov 4, 2024 to Jan 3, 2025. https://ai.nejm.org/doi/full/10.1056/AIoa2501000
- Artificial Intelligence as a Return on Investment Multiplier in Health Care. A perspective arguing risk-based targeting of therapies raises realized ROI; includes a worked example (remote patient monitoring cost offset about $60 per patient-year at average risk). It is a modeling argument, not a measured result. https://ai.nejm.org/doi/full/10.1056/AIpc2600139
- The Moment AI Arrived in the Clinic: SAIL 2025 Year in Review. Notes mixed efficiency evidence for AI scribes (one large longitudinal study found no significant documentation-time or revenue-per-visit gain) and calls for frameworks to assess economic impact. https://ai.nejm.org/doi/full/10.1056/AIp2500788
- Takeaway: NEJM supplies rigorous evidence on clinical AI and a useful check on vendor ROI claims. It rarely publishes headline ROI multiples.

#### P09 SEC EDGAR
- Free access; data APIs at data.sec.gov (JSON submissions and XBRL).
- Fair access: maximum 10 requests per second across all your machines, and a declared `User-Agent` header with company name and contact email (for example `Company admin@domain.com`). Missing or default user agents can get 403 errors.
- Sources: https://www.sec.gov/edgar/searchedgar/accessing-edgar-data.htm and https://www.sec.gov/about/developer-resources
- Pipeline note: use for audited statements by public vendors and providers (10-K, earnings releases). Customer ROI statements in earnings calls remain management claims.

#### P10 KLAS Research
- Report pages are public but data are gated. Provider-organization employees can create a free account; others need a paid plan. https://klasresearch.com/reports
- Relevant reports seen: Healthcare AI Update 2025 (3,370 respondents from 1,742 organizations; a perception report that cites ROI validation as a gating factor, reported by Becker's: https://www.beckershospitalreview.com/healthcare-information-technology/innovation/where-healthcare-is-really-using-ai-in-2025-klas/); ROI Validations series (vendor-focused, for example Suki 2026); and Healthcare IT Investment: AI Moves from Pilot to Production, with Bain & Company (Oct 2025; https://www.healthcaredive.com/news/healthcare-ai-investment-focused-profit-margins-roi-bain-company-klas-research/802531/).
- Caution: ROI Validations reports spotlight vendors chosen for high customer satisfaction, so they are not neutral samples.
- Pipeline note: use free summaries and press coverage; do not scrape gated data.

#### P11 HFMA (with FinThrive and Solventum)
Three distinct surveys exist and were being conflated:
1. HFMA and FinThrive, fielded Oct to Nov 2024, 101 organizations: 63% use AI or automation in the revenue cycle; 15% report positive ROI. https://finthrive.com/hubfs/assets/docs/infographics/FinThrive_IG_Untapped-Opportunities-to-Transform-RCM-with-AI-Automation.pdf
2. HFMA and Solventum, fielded May 16 to June 2, 2025, 272 executives. https://www.hfma.org/revenue-cycle/ai-and-automation-in-revenue-cycle-research/
3. HFMA Revenue Cycle of the Future survey, Feb 2026, 95 finance professionals: 27% actively deploying AI at scale across multiple functions, 53% running pilots. https://www.hfma.org/revenue-cycle/the-revenue-cycle-of-the-future-ai-boom-and-workflow-redesigns-accelerate-rev-cycle-transformation/
- HFMA also reproduces the McKinsey 30 to 60% cost-to-collect projection in item 3 (secondary).

#### P12 Rock Health
- Quarterly and annual funding reports, public. Examples: H1 2026 digital health funding $7.4B across 244 deals (https://rockhealth.com/insights/h1-2026-funding-and-market-overview-durable-roots-shifting-routes/); Q3 2026 $3.7B across 114 deals, $11.1B year to date (https://rockhealth.com/insights/q3-2026-market-update-crystallizing-fifteen-years-of-digital-health/); 2025 full year $14.2B (https://rockhealth.com/insights/2025-year-end-digital-health-funding-overview-a-tale-of-two-markets/).
- Use for market context only. It does not measure ROI.

#### P13 Black Book Research
- Surveyed 1,303 stakeholders (Aug 2024 to Feb 2025) for its "AI in Healthcare Finance: 2025 Market Review". https://blackbookmarketresearch.com/blog/black-book-research-releases-first-industry-wide-evaluation-of-ai-driven-revenue-cycle-management-solutions
- Publishes vendor ranking surveys (for example top AI-powered RCM platforms, survey of over 1,300 leaders, Feb 2026, per Becker's). Press releases are distributed via paid wire services.
- The 27% cost-to-collect reduction and 6% revenue lift attributed to Black Book in the main doc were seen only through a secondary summary. Not confirmed at the Black Book source.

#### P14 McKinsey
- The 30 to 60% cost-to-collect reduction and "3 to 5x returns within 24 months" claims appear only in secondary sources (a vendor blog and HFMA). The original McKinsey publication was not located.
- Action: keep as LOW confidence, mark "projection, not measured", and look for the original before reuse.

#### RSC (excluded)
The Royal Society of Chemistry connector was available but covers chemistry, materials, and pharmaceutical science, so it was not used for this ROI research. It could matter later only for drug-discovery chemistry.

### 12.3 Proposed registry rows

```csv
id,name,url,source_type,reliability_tier,cadence,machine_access
P07,PubMed (NCBI E-utilities),https://eutils.ncbi.nlm.nih.gov/entrez/eutils/,peer_reviewed_index,1,continuous,free API (3 rps; 10 with key)
P08,NEJM AI,https://ai.nejm.org/,peer_reviewed_journal,1,continuous,licensed connector
P09,SEC EDGAR,https://data.sec.gov/,government_filings,2,quarterly,free API (10 rps; declared User-Agent)
P10,KLAS Research,https://klasresearch.com/reports,industry_research,3,irregular,mostly gated
P11,HFMA,https://www.hfma.org/,industry_survey,3,irregular,partly free
P12,Rock Health,https://rockhealth.com/,vc_research,4,quarterly,public web (funding context only)
P13,Black Book Research,https://blackbookmarketresearch.com/,survey,4,annual,press releases
```

### 12.4 Corrections to earlier documents (applied in sections 4, 9 and 10 of this document)

1. In the main doc, claim C11 attributes "63% use AI, about 27% at scale, about 15% positive ROI" to the 2024 HFMA/FinThrive survey of 101 organizations. Only the 63% and 15% come from that survey. The 27% at-scale figure comes from the separate Feb 2026 HFMA survey of 95 professionals. Split C11 into two claims with different sources, sample sizes, and dates.
2. Do not describe the 15% positive-ROI figure as current. It is from late 2024 data.
3. Black Book (27% and 6%) and McKinsey claims remain secondary; keep them LOW until the originals are located.
4. Use the KLAS and Bain report ("AI Moves from Pilot to Production") as the origin for the "3.0x to 3.9x common hurdle" statement currently sourced through a vendor blog (S08), and locate the report to confirm the figure.

## 13. NEJM AI ambient scribe randomized trial (claims C40 to C47)

- Authors: Paul J Lukac, William Turner, Sitaram Vangala, Aaron T Chin, Joshua Khalili, Ya-Chen Tina Shih, Catherine Sarkisian, Eric M Cheng, John N Mafi
- Published: 2025-11-26 in NEJM AI (DOI 10.1056/AIoa2501000)
- URL: https://ai.nejm.org/doi/full/10.1056/AIoa2501000
- Source tier: peer-reviewed randomized trial (highest evidence tier in the registry)
- Read from the full text page (not paywalled). Figures below are from that page as extracted; verify against the PDF before quoting externally.

### 13.1 Why it matters for ROI

The trial measures time and wellbeing, not money. It reports **no cost, savings, or other financial findings**. It therefore does not support a dollar ROI claim for ambient scribes. It does give rigorous evidence on the operational benefit (documentation time) that vendor ROI claims rely on.

### 13.2 Study design

| Item | Value |
|---|---|
| Design | Parallel, three-group pragmatic randomized clinical trial |
| Period | Nov 4, 2024 to Jan 3, 2025 |
| Participants | 238 outpatient physicians, 14 specialties |
| Randomization | 1:1:1, covariate-constrained (time-in-note, baseline burnout, clinic days per week) |
| Arms | Microsoft DAX Copilot, Nabla, usual-care control |
| Visit use | DAX used in 33.5% of 24,696 visits; Nabla in 29.5% of 23,653 visits |

### 13.3 Claims (proposed claim records)

| ID | Claim | Value | Conf. | Notes |
|---|---|---|---|---|
| C40 | Nabla reduced physician writing time-in-note versus control | -9.5% (95% CI -17.2% to -1.8%, p=0.02) | HIGH | Primary outcome (log writing time-in-note) |
| C41 | DAX showed no significant change in time-in-note versus control | -1.7% (95% CI -9.4% to +5.9%, p=0.66) | HIGH | Primary outcome |
| C42 | Total Mini-Z 2.0 score (10 to 50 scale; higher is better) improved with both scribes | DAX +2.83 (+1.28 to +4.37); Nabla +2.69 (+1.14 to +4.23) | HIGH | Secondary; needs larger confirmation |
| C43 | Physician task load (0 to 400; lower is better) | DAX -39.9 (-71.9 to -7.9); Nabla -31.7 (-63.8 to +0.4, not significant) | HIGH | Secondary |
| C44 | Work exhaustion (PFI-WE, 0 to 4; lower is better) | DAX reported as 0.32 (CI -0.55 to -0.08); Nabla -0.23 (-0.46 to +0.01, not significant) | MED | See data-quality flag below |
| C45 | Clinically significant inaccuracies occur "occasionally" (5-point Likert) | DAX 2.7 (2.4 to 3.0); Nabla 2.8 (2.6 to 3.0) | HIGH | Authors: occasional inaccuracies require ongoing vigilance |
| C46 | One grade 1 (mild) adverse event reported | 1 | HIGH | |
| C47 | No cost, savings, or financial outcomes reported | n/a | HIGH | Do not cite this trial for dollar ROI |

Data-quality flag (C44): the page lists the DAX PFI-WE estimate as +0.32 while its confidence interval (-0.55 to -0.08) is entirely negative. This is most likely a sign error in the extracted text (the estimate is probably -0.32). Store as MED confidence and confirm against the PDF.

### 13.4 Limitations and interpretation

- Only one vendor (Nabla) showed a significant time-in-note reduction; the DAX result was not significant. Do not generalize "ambient scribes cut documentation time" to all vendors.
- The authors say the burnout, task load, and exhaustion findings need confirmation in larger, multicenter trials.
- Scribes were used in about 30 to 34% of visits, so effects reflect partial use.
- The page does not provide a full limitations section; check the PDF.
- Relevance to the ROI doc: this is independent evidence that supports the Peterson Health Technology Institute finding that scribes reduce burnout while financial return is unclear, and it is consistent with the NEJM AI SAIL 2025 review noting mixed efficiency evidence.

### 13.5 Suggested record shape

```json
{
  "claim_id": "C40",
  "statement": "Nabla ambient scribe reduced physician writing time-in-note vs control",
  "metric": "time_in_note_change_pct",
  "value": -9.5,
  "ci_95": [-17.2, -1.8],
  "p_value": 0.02,
  "unit": "percent",
  "measurement_type": "realized",
  "segment": "provider",
  "use_case": "clinical_documentation",
  "sample_size": 238,
  "period": "2024-11-04/2025-01-03",
  "self_reported": false,
  "confidence": "HIGH",
  "source_url": "https://ai.nejm.org/doi/full/10.1056/AIoa2501000"
}
```

Note: primary time-in-note is system-measured (EHR audit data); the secondary wellbeing outcomes are physician survey responses.

## 14. NEJM AI findings on healthcare AI returns (claims C50 to C62)

### 14.1 Summary

The NEJM evidence mostly does not support a clear financial return for AI documentation tools yet. It shows burnout benefits, modest or mixed time savings, and a cost risk from clinical LLMs. Use it as the independent tier against the 3x to 4x survey and vendor figures.

### 14.2 Claim records

Evidence types: `rct` randomized trial, `observational`, `modeling`, `perspective` (argument, not data), `editorial`.
All results are measured (not self-reported surveys of ROI), except where the outcome itself is a clinician survey scale, noted below.

| ID | Claim | Value | Type | Conf. | Source |
|---|---|---|---|---|---|
| C50 | Ambient AI reduced work exhaustion/interpersonal disengagement (stepped-wedge RCT, 66 practitioners, 24 weeks, two US states) | -0.44 points on a 5-point scale (95% CI -0.62 to -0.25; p<0.001). Outcome is a clinician survey scale. | rct | HIGH | N01 |
| C51 | Same trial: professional fulfillment change | +0.14 points (95% CI 0.004 to 0.28; p=0.04), reported by the authors as not a significant increase | rct | MED | N01 |
| C52 | Same trial: time on notes decreased | -0.36 hours per day (95% CI -0.55 to -0.17) | rct | HIGH | N01 |
| C53 | Same trial: documentation time fell without compromising diagnosis, billing compliance, or note quality (per authors) | qualitative | rct | HIGH | N01 |
| C54 | In the best case (high patient consent and physician uptake) AI scribing saved about 22 minutes per day, comparable to virtual human scribes (secondary analysis, per editorial) | ~22 min/day | rct (secondary) | MED | N02 |
| C55 | In the more typical case (Lukac trial) scribes saved less than one minute per visit, consistent with prior observational studies (per editorial) | <1 min/visit | rct | MED | N02 |
| C56 | A longitudinal study of DAX found no statistically significant change in primary electronic health record and financial metrics; exploratory results suggested small documentation-hour decreases with high usage (means ratio 0.93, 95% CI 0.88 to 0.98), with low-volume clinicians (0.91, 0.83 to 0.99), and with family medicine clinicians (0.91, 0.85 to 0.98). Authors conclude the tool did not make clinicians as a group more efficient. | MR 0.91 to 0.93 (exploratory) | observational | HIGH (abstract) | N03 |
| C57 | Across 24 AI systems and 200 deidentified outpatient and ED notes, AI-suggested care cost more than physicians' documented care: 20 general-purpose systems averaged $314 per visit vs $97 (difference $216, 95% CI $177 to $257; p<0.001; 3.2x), mainly from suggesting tests the physician had not ordered. Based on text notes, not live care. | $314 vs $97 per visit | modeling | HIGH (abstract) | N04 |
| C58 | NEJM AI perspective: near-term AI effects on total US health spending will be incremental and depend on policy and management choices | n/a | perspective | LOW (argument) | N05 |
| C59 | NEJM AI policy corner: predictive AI can multiply therapy value through risk-based targeting. Worked example: remote monitoring offset about $60 per patient-year at average ED risk, below breakeven for most programs. Modeling argument, not measured. | ~$60/patient-year | modeling | LOW | N06 |
| C60 | NEJM AI policy corner: payment barriers (procedure code adoption, integration overhead, pricing misaligned with AI cost structure) block deployment of workload-reducing AI | n/a | perspective | LOW (argument) | N07 |
| C61 | Jefferson Health enterprise ambient scribe rollout (NEJM Catalyst; 5,234 provisioned clinicians, 1,802 active, >283,000 ambulatory encounters): 84% mean effort reduction for history-of-present-illness and assessment-and-plan sections; after-hours documentation down 8.9% and 16.6% across two cohorts; time in notes per appointment down 10.5% and 17.3%; time to chart closure down 25.3% and 39.3%. Observational, single system. | see left | observational | MED | N08 |
| C62 | NEJM AI editorial: AI scribes "are not productivity tools (yet)"; implementing them is a large investment raising ROI questions | n/a | editorial | MED | N02 |

Data notes:
- C51: the source lists p=0.04 with a confidence interval whose lower bound is 0.004, yet calls the result nonsignificant. Treat as borderline and check the full article.
- C56 and C57 come from abstracts only.
- C61 is an NEJM Catalyst case report, a lower evidence tier than NEJM AI trials, and may involve organizational self-reporting.

### 14.3 Source registry additions

| ID | Source | URL |
|---|---|---|
| N01 | Afshar et al., A Pragmatic Randomized Controlled Trial of Ambient AI to Improve Health Practitioner Well-Being, NEJM AI 2025;2(12) | https://ai.nejm.org/doi/abs/10.1056/AIoa2500945 |
| N02 | Editorial, AI Scribes Are Not Productivity Tools (Yet), NEJM AI | https://ai.nejm.org/doi/full/10.1056/AIe2501051 |
| N03 | Does AI-Powered Clinical Documentation Enhance Clinician Efficiency? A Longitudinal Study, NEJM AI | https://ai.nejm.org/doi/full/10.1056/AIoa2400659 |
| N04 | Aran et al., Comparative Cost of Care Recommended by Large Language Models versus Treating Physicians, NEJM AI | https://ai.nejm.org/doi/full/10.1056/AIoa2600537 |
| N05 | Blumenthal and Rosenthal, How the Impact of AI on Health Care Costs Will Be Shaped by Policy and Management Choices, NEJM AI 2026;3(8) | https://ai.nejm.org/browse/ai-article-category/perspective |
| N06 | Ketcham, Artificial Intelligence as a Return on Investment Multiplier in Health Care, NEJM AI 2026;3(6) | https://ai.nejm.org/doi/full/10.1056/AIpc2600139 |
| N07 | Catalyzing Health AI by Fixing Payment Systems, NEJM AI 2025;2(12) | https://ai.nejm.org/doi/full/10.1056/AIpc2500871 |
| N08 | Ambient AI as a Tool for Returning Time to Care, NEJM Catalyst | https://catalyst.nejm.org/doi/full/10.1056/CAT.26.0269 |
| N09 | Lukac et al., Ambient AI Scribes in Clinical Practice: A Randomized Trial (see section 13, claims C40 to C47) | https://ai.nejm.org/doi/full/10.1056/AIoa2501000 |

### 14.4 Implications for the app

1. Show NEJM-sourced claims in an "independent evidence" tier, separate from self-reported survey ROI.
2. Display the gap explicitly: surveys report about 3x to 4x realized ROI, while randomized evidence shows burnout benefits and small or vendor-specific time savings with no financial effect measured.
3. Flag clinical LLM use cases with a cost-risk note (C57): added testing can raise cost rather than lower it.
4. When ingesting claims, store evidence_type so that perspective and modeling records are never displayed as measured results.
5. Search NEJM AI on a schedule (monthly) for new trials and economic evaluations; no source-tier claim should be added without reading the full abstract at minimum.

### 14.5 Proposed record shape additions

```json
{
  "claim_id": "C52",
  "evidence_type": "rct",
  "metric": "note_time_change_hours_per_day",
  "value": -0.36,
  "ci_95": [-0.55, -0.17],
  "sample_size": 66,
  "period": "24 weeks",
  "self_reported": false,
  "confidence": "HIGH",
  "source_id": "N01"
}
```
