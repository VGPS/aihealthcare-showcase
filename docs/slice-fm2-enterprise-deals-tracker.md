# FM-2: Frontier Model Enterprise Deal Tracker

> **Status:** Proposed — not started
> **Created:** 2026-12-11
> **Prerequisite:** FM-1 (complete — Microsoft/Oracle/NVIDIA added to company tracking),
> existing `DealSignal` vertical (deal_signals table, `DealClassificationAdapter`,
> `DealSignalScheduler`, `/dashboard/deals`)
> **Goal:** Track the business arrangements between frontier AI labs
> (Anthropic/OpenAI/Google/Microsoft) and healthcare providers/EHR vendors —
> BAAs, zero-data-retention terms, EHR-embedded partnerships, compute
> commitments — as a distinct, filterable lane inside the existing Deal Signal
> vertical. Complements the Frontier Claim Tracker (marketing claims) and
> Payer Litigation (legal consequences) with the commercial-arrangement layer.

---

## Motivation

The app already tracks three angles on frontier-lab/healthcare interaction:
company sentiment (FM-1), unverified ROI/marketing claims (CT-1/CT-2/ROI-1/2),
and litigation consequences (LT-1/2/3, PAY-1). It has never tracked the
**commercial arrangement itself** — who signed what with whom, under what
terms. This was an original app goal (per user) that got sidelined ~6 months
ago. The arrangement layer is the part outsiders (independent developers,
smaller health systems, buyers of this app) have the hardest time piecing
together, because press coverage of these deals is fragmented across labs'
own newsroom posts, Epic UGM announcements, and trade press — exactly the
kind of longitudinal aggregation this app already does well elsewhere.

Four recurring deal shapes, confirmed against current public arrangements:
- **BAA (Business Associate Agreement)** — HIPAA gate for PHI; enterprise/business
  tier only, never consumer accounts.
- **Zero-Data-Retention (ZDR) agreement** — enterprise rider ensuring inputs/outputs
  aren't retained/trained on; often the real gating term, separate from the BAA.
- **Compute/consumption commitment** — health system or EHR vendor commits $ volume
  over 1-3 years for discounted rates (Epic+Microsoft/OpenAI via Azure, Epic+Anthropic
  via Azure, Oracle Health+Cohere/OpenAI).
- **EHR-embedded/OEM partnership** — the lab's model ships *inside* an EHR vendor's
  product (Epic Comprehensive AI suite, Oracle Health Clinical AI Agent) rather than
  the hospital calling the API directly — now the dominant distribution path into
  clinical workflows.
- *(Secondary, lower priority)* **On-prem/VPC/sovereign deployment** — model deployed
  inside the customer's own cloud tenant rather than the lab's infrastructure.

---

## Design Decision: Extend `DealSignal`, Don't Build a New Entity

Following the PAY-1 precedent (extended `ClaimType` + reused `DefendantType`
rather than new enums/entities where the existing shape fit), this slice
extends the existing `DealSignal` vertical rather than cloning the
`LiabilityIncident`/`PayerLitigationEvent` 1:1-mirror pattern. Rationale:
these arrangements are economically "deals" in the same sense `DealSignal`
already models (funding rounds, M&A) — same lifecycle (announced → classified
→ displayed with company/amount/analysis), same consumers (dashboard, tier
gating). A new entity would duplicate `DealClassificationAdapter`,
`DealSignalScheduler`, and the `/dashboard/deals` UI for no structural gain.

### Domain Changes

**Extend `DealType` enum** (wherever `DealSignal`'s existing type enum lives —
confirm exact name/location before coding) with:
- `BAA_EXECUTED` — BAA signed/announced between a lab and a health system/EHR vendor
- `ZERO_DATA_RETENTION_AGREEMENT` — ZDR terms announced or confirmed
- `EHR_EMBEDDED_PARTNERSHIP` — model embedded inside an EHR vendor's product
- `COMPUTE_COMMITMENT` — $ volume commitment / consumption agreement

Do **not** reuse `DEAL_FUNDING`/`DEAL_ACQUISITION` — these are a different
economic shape (counterparty is a health system or EHR vendor, not an investor
or acquirer) and conflating them would break any existing amount-based sort/
filter logic that assumes funding semantics.

### Persistence Changes

No new table. `deal_signals.signal_type` already stores the enum as a string —
new enum values slot in with zero migration. Confirm `DealSignalEntity`'s
column doesn't have a DB-level CHECK constraint on allowed values (if it does,
add a migration to widen it — see `feedback_notnull_column_prod_migration`
memory: do not assume a nullable/open VARCHAR column accepts new enum
strings without checking).

### Prompt Template Changes

**Extend `deal-classification.txt`** with the four new type definitions and
worked examples:
- "Anthropic and Epic sign BAA enabling Claude use with PHI" → TYPE:
  BAA_EXECUTED | COMPANY: Anthropic | COUNTERPARTY: Epic
- "Oracle Health embeds Clinical AI Agent powered by Cohere" → TYPE:
  EHR_EMBEDDED_PARTNERSHIP | COMPANY: Cohere | COUNTERPARTY: Oracle Health
- "Health system commits $50M over 3 years to Azure OpenAI" → TYPE:
  COMPUTE_COMMITMENT | COMPANY: OpenAI | COUNTERPARTY: [health system] |
  AMOUNT: $50M

Reuses the existing `ClaimClassifierAdapter`-style batch pattern —
`DealClassificationAdapter` already extracts TYPE/AMOUNT/COMPANY/COUNTERPARTY/
CONFIDENCE/SUMMARY/ANALYSIS; no new adapter needed, same as PAY-1's reuse of
`ClaimClassifierAdapter`.

### Ingestion — New Sources Needed

Current `DealSignalScheduler` scans existing harvested articles; it does not
need a new harvester, but **source coverage is the real gap**. Add to
`application.yml` feed sources:
- Anthropic newsroom/blog (COMPETITOR tier, already partially covered by FM-1's
  anchors — confirm an RSS/page exists; if not, a static WebPageHarvester page)
- OpenAI healthcare announcements (same)
- Microsoft Healthcare blog (`blogs.microsoft.com/healthcare` or equivalent —
  verify live before adding, per PAY-1's curl-verification habit)
- Epic UGM / Epic newsroom (health-IT press tier — Epic is an EHR vendor, not
  currently in any feed tier)
- Oracle Health newsroom (COMPETITOR tier already partially covers Oracle per FM-1)
- Becker's Health IT (trade press, parallel to existing Becker's Payer Issues
  added in PAY-1)

**Do not** build a new harvester class — reuse `RomeFeedHarvester` for RSS
sources and `WebPageHarvester` for static pages, exactly as all prior tiers do.

### Web Changes

**Extend `/dashboard/deals` filter pills** with the four new types (mirrors
how `/liability` and `/payer-litigation` already use filter pills for their
enums — no new page needed).

**Optional, lower priority:** a dedicated `/dashboard/deals/enterprise` sub-view
pre-filtered to just these four types, if the general deals page gets noisy
mixing funding/M&A with arrangement tracking. Defer until the general page is
demonstrably cluttered — don't build speculatively (Slice Discipline, CONVENTIONS.md §7).

### Testing

Mirrors PAY-1's test additions: new enum values covered by
`DealClassificationAdapterTest` (parse cases for the 4 new worked examples),
`DealSignalRestControllerTest`/`DealSignalControllerTest` filter-pill coverage.
Estimate 10-15 new tests, selective (`mvn test -Dtest=...` per
`feedback_selective_testing`).

---

## Plan / Sequencing

1. Confirm exact `DealType` enum name/location and whether `deal_signals.signal_type`
   has a DB CHECK constraint (read before writing — do not assume).
2. Curl-verify each proposed new feed source is live and returns healthcare-AI-relevant
   content before adding to `application.yml` (PAY-1 precedent — Health Payer
   Intelligence's Cloudflare block was discovered this way, added anyway with
   documented risk).
3. Extend `DealType` enum + `deal-classification.txt` prompt with 4 new types
   and worked examples.
4. Add new feed sources to `application.yml`.
5. Extend `/dashboard/deals` filter pills.
6. Write/update tests; run selectively.
7. Manually trigger `/admin/pipelines` deal detection against the new sources
   to confirm real classification output before relying on the 6-hour cron
   (per `feedback_pipeline_cost_rule` — no pipeline run more than once/24h
   outside manual override).

**Effort estimate:** ~1.5-2 hrs (enum + prompt + feed config + filter pills +
tests), roughly in line with PAY-1's extension cost since it reuses the same
adapter/scheduler/UI pattern rather than building new ones.

**Open questions for user:**
- Should `COMPUTE_COMMITMENT` amounts (often reported as multi-year totals,
  e.g. "$50M over 3 years") be normalized to annualized figures, or stored
  as-reported? `DealSignal.dealAmount` currently stores as-reported for
  funding rounds — probably keep consistent, but confirm.
- Is Epic worth adding as a tracked "company" in its own right (it's not an
  AI lab, but it's the dominant counterparty in EHR-embedded deals), or should
  it only ever appear as a `counterpartyName` string?
