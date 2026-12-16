# Slice WF-1 — Workforce Displacement Tracker (Layoffs / Offshoring / AI Automation / H-1B)

**Project:** AIHealthcare (Spring AI)
**Owner:** Bill Blackmon
**Status:** Shipped 2026-12-16 — all 13 implementation steps complete, 27 new tests passing (`mvn test -Dtest=WorkforceClassificationAdapterTest,WorkforceDisplacementAdapterTest,WorkforceDisplacementControllerTest,WorkforceDisplacementPublicControllerTest`). See `docs/architecture.md` WF-1 row for the as-built summary; it supersedes a few assumptions below (see the "As-built deltas" note at the end of this file).
**Mirrors:** LT-1 (`LiabilityIncident`) and PAY-1 (`PayerLitigationEvent`) 1:1 — same
proven pattern: LLM auto-propose from harvested articles → `PENDING_REVIEW` queue →
admin approve/reject → public registry.
**Created:** 2026-12-16

---

## 1. Problem / Motivation

Ad hoc review of the existing article corpus (see 2026-12-16 labor-market review) surfaced
a real, recurring, *dated and attributable* pattern that the app currently has no durable
place to put:

- **Bronx hospital** — 12 nurses laid off, function replaced by an outsourced AI program
  (Truthout/Jacobin, Dec 2026)
- **Trinity Health** — 10.5% of revenue-cycle department eliminated, work moved to an
  "external partner" (Perplexity research digest, citing mlive.com, Aug 2026)
- **UnityPoint Health** — 207 IT roles cut via an IT-outsourcing deal (Becker's Hospital
  Review, via the same digest)
- **Intermountain Healthcare** — ~100 employees told their jobs were being eliminated and
  outsourced to India (FierceHealthcare, via the same digest)
- **WellPoint** (historical) — jobs moved overseas for cost reasons (healthcare-now.org)
- A **$5B+ AI health vendor** confirming its own layoffs (KRON4, Nov 2026)
- Industry research (Bessemer/Bain, via Outsource Accelerator) naming **billing and claims**
  as the first functions AI displaces

Right now this evidence exists only as scattered RSS-teaser rows in `news_articles` and one
one-off Perplexity research run — there's no structured entity, no longitudinal view, no
company attribution, and nothing a reader (or a future acquirer doing diligence) can browse.
The user's standing concern is that this is a **growing** trend (cost pressure from Payer
reimbursement/compliance overhead pushing providers toward cheaper offshore or AI-automated
back-office labor) and wants it tracked the way Liability Incidents and Payer Litigation
already are — longitudinally, with provenance, not as a one-time summary.

---

## 2. Goals

- A new `WorkforceDisplacementEvent` domain entity capturing: company, event type, headcount,
  function/department affected, destination (for offshoring), vendor involved, and provenance.
- LLM auto-propose events from already-harvested articles (`WorkforceDisplacementClassifier`
  mirrors `LiabilityClassificationAdapter`/`PayerLitigationClassificationAdapter` exactly) —
  **zero new harvester code needed for Phase 1**; the existing "Healthcare Outsourcing and
  Jobs Layoffs" topic and INDUSTRY/LEGAL/COMPETITOR-tier feeds already supply source material.
- Admin review queue at `/admin/workforce-displacement` (approve/reject, same as LT-1/PAY-1).
- Public registry at `/workforce-displacement` with type/function filter pills and date sort —
  same UX pattern as `/liability` and `/payer-litigation`, including the LT-2-style disclaimer
  (journalism/archive index of public reporting, not an economic determination; reflects a
  floor, not a ceiling, since many displacement events are never publicly disclosed).
- Seed the review queue immediately by running the classifier against the already-ingested
  articles found above — no waiting on new harvesting.

## 3. Out of Scope (Phase 1)

- **H-1B / visa-specific tracking.** The 2026-12-16 review found **zero** genuine H-1B
  coverage in the corpus — no DOL LCA disclosure harvester exists. The `H1B_SUBSTITUTION`
  enum value is added now (so the schema doesn't need a second migration later) but will sit
  empty until a dedicated harvester against the DOL's public H-1B LCA dataset is built —
  that's Phase 2, tracked separately, not blocking this slice.
- Itemized state WARN-Act notice parsing (current feeds only scrape the state DB homepage
  boilerplate, not individual filings) — Phase 2 harvester hardening, not this slice.
- Company Directory cross-reference / `defendantType`-style column on `HealthcareAiCompany` —
  consider after Phase 1 has enough approved rows to show a pattern per company.
- Watchlist integration, newsletter section, social-post generation — future slice once the
  registry has real content, same sequencing LT-1/CT-1 followed.

---

## 4. Domain Model (`domain.model`)

### `WorkforceEventType`
```java
public enum WorkforceEventType {
    LAYOFF,            // headcount reduction, cause not specifically offshoring/AI
    OFFSHORE,          // work moved to another country
    AI_AUTOMATION,      // function replaced/reduced by an AI tool, same country
    H1B_SUBSTITUTION   // domestic worker replaced by H-1B/visa labor (Phase 2 — see §3)
}
```

### `WorkforceReviewStatus` (mirrors `IncidentStatus` / `PayerCaseStatus` review gate)
```java
public enum WorkforceReviewStatus {
    PENDING_REVIEW,
    APPROVED,
    REJECTED
}
```

### `WorkforceDisplacementEvent`
```java
public record WorkforceDisplacementEvent(
        String eventId,
        String company,                 // canonicalized via CompanyAliasResolver — see §9
        WorkforceEventType eventType,
        Integer headcountAffected,       // nullable — not every article gives a number
        String functionAffected,         // nullable, free text: "Revenue Cycle", "Billing/Claims",
                                          // "IT", "Nursing", "Coding", etc.
        String destinationCountry,       // nullable — only meaningful for OFFSHORE
        String vendorInvolved,           // nullable — the AI/BPO vendor named, if any
        LocalDate eventDate,             // nullable — many articles only give a report date
        String sourceUrl,
        String sourceTitle,
        String articleId,
        WorkforceReviewStatus reviewStatus,
        String notes,                    // free text, admin-editable
        Instant detectedAt,
        Instant lastReviewedAt
) { ... }
```
Compact constructor validates `eventId`/`company`/`eventType`/`sourceUrl` non-blank, same
validation posture as `LiabilityIncident`. All other fields nullable by design — source
articles are frequently incomplete (e.g. KRON4's "$5B+ AI healthcare company confirms
layoffs" gives no headcount or function).

---

## 5. Ports (`domain.port.outbound`)

```java
public interface WorkforceDisplacementPort {
    WorkforceDisplacementEvent save(WorkforceDisplacementEvent event);
    Optional<WorkforceDisplacementEvent> findById(String eventId);
    List<WorkforceDisplacementEvent> findAll();
    List<WorkforceDisplacementEvent> findByReviewStatus(WorkforceReviewStatus status);
    List<WorkforceDisplacementEvent> findApproved(); // public registry read path — approved only
    boolean existsBySourceUrl(String sourceUrl);     // dedup, same pattern as PayerLitigationEvent
}

public interface WorkforceClassificationPort {
    List<WorkforceDisplacementEvent> classify(List<NewsArticle> articles);
}
```

---

## 6. Persistence

New table `workforce_displacement_events`:

| Column | Type | Notes |
|---|---|---|
| `event_id` | VARCHAR PK | |
| `company` | VARCHAR | canonicalized name |
| `event_type` | VARCHAR | enum name |
| `headcount_affected` | INTEGER, nullable | |
| `function_affected` | VARCHAR, nullable | |
| `destination_country` | VARCHAR, nullable | |
| `vendor_involved` | VARCHAR, nullable | |
| `event_date` | DATE, nullable | |
| `source_url` | VARCHAR(2048) | dedup key |
| `source_title` | VARCHAR(1024) | |
| `article_id` | VARCHAR, nullable FK | |
| `review_status` | VARCHAR | default PENDING_REVIEW |
| `notes` | TEXT, nullable | |
| `detected_at` | TIMESTAMPTZ | |
| `last_reviewed_at` | TIMESTAMPTZ, nullable | |

`WorkforceDisplacementEntity` + `WorkforceDisplacementAdapter` follow the exact
`LiabilityIncidentEntity`/`LiabilityIncidentAdapter` shape (enum-as-string columns, dedup by
`source_url` via `existsBySourceUrl`, same as `PayerLitigationEventAdapter`).

---

## 7. LLM Classification

**New adapter:** `WorkforceClassificationAdapter` (`infrastructure.ai`) — structurally
identical to `LiabilityClassificationAdapter`: batches harvested articles, calls `ChatClient`
with a new prompt template, parses structured output, builds `PENDING_REVIEW` events, dedupes
by `sourceUrl` before saving.

**New prompt:** `application/src/main/resources/prompts/workforce-displacement-classify.txt`
— extraction format per article:
```
COMPANY: <name or NONE>
EVENT_TYPE: LAYOFF | OFFSHORE | AI_AUTOMATION | NONE
HEADCOUNT: <integer or N/A>
FUNCTION: <free text or N/A>
DESTINATION: <country or N/A>
VENDOR: <name or N/A>
EVENT_DATE: <YYYY-MM-DD or N/A>
NOTES: <one-sentence rationale>
```
`EVENT_TYPE: NONE` → article skipped (same pattern as `ClaimType`'s implicit skip when no
claim is found). `H1B_SUBSTITUTION` is listed in the domain enum but **intentionally omitted
from the prompt's `EVENT_TYPE` options for Phase 1** — there's no source material to detect it
against yet (see §3); add it to the prompt only once a visa-filing harvester exists, so the
classifier never produces an H1B row from a false positive.

**Source material for Phase 1 (no new harvester):**
- Existing topic **"Healthcare Outsourcing and Jobs Layoffs"** (already being harvested — the
  WARN-Act feeds plus Google News searches under that topic)
- INDUSTRY/LEGAL/COMPETITOR-tier articles generally, same tier filter `PayerLitigationClassificationAdapter` uses
- A **one-time backfill run** against the Aug 13, 2026 Perplexity research-digest articles
  (24 sources, `source_name = 'PERPLEXITY'`) already sitting in `news_articles` — this alone
  should seed 5-8 real `PENDING_REVIEW` rows (Intermountain, UnityPoint, Trinity Health,
  WellPoint, plus the Bronx Hospital / KRON4 / Bessemer-Bain headline-only articles)

**New scheduler:** `WorkforceDisplacementClassificationScheduler`, daily, config key
`aihealthcare.workforce-displacement.classification-cron` — pick an unused slot (e.g. `07:10`,
between `WikiEmbeddingScheduler` at 08:15 and `PayerLitigationClassificationScheduler` at
06:50) so it doesn't contend with existing pipeline load.

---

## 8. Web

| URL | Controller | Template | Notes |
|---|---|---|---|
| `GET /workforce-displacement` | `WorkforceDisplacementPublicController` | `workforce-displacement-public.html` | Public registry — approved only; type/function filter pills; date sort; disclaimer block (reporting-based, not a ceiling) |
| `GET /admin/workforce-displacement` | `WorkforceDisplacementController` | `workforce-displacement-admin.html` | Admin CRUD + PENDING_REVIEW approve/reject queue — mirrors `/admin/liability` |
| `GET/GET/POST` `/api/v1/workforce-displacement`, `/{eventId}`, `/detect` | `WorkforceDisplacementRestController` | — | Mirrors `ClaimTrackerRestController` shape |

Filter pills on the public page: event type (LAYOFF/OFFSHORE/AI_AUTOMATION), function
(free-text facet, computed from distinct approved values — same pattern Company Directory
uses for sector pills).

---

## 9. Cross-Cutting Reuse (no new infra)

- **`CompanyAliasResolver`** — reuse as-is for the `company` field (already fixes
  Amazon/AWS-style duplication; applies identically here).
- **`AdminNotificationPort`** — classifier failures report via the existing OPS-1
  `pipeline:<id>` alert key, same as every other scheduled classifier.
- **Tier gating** — registry defaults to public (no login), matching `/liability` and
  `/payer-litigation` — this is a journalism/archive feature, not a paid one, consistent with
  the project's existing positioning for trust-building public pages.

---

## 10. Tests

| Test class | What to test |
|---|---|
| `WorkforceEventTypeTest` | All 4 values present (incl. `H1B_SUBSTITUTION` even though unused by the prompt yet) |
| `WorkforceDisplacementEventTest` | Constructor validation; nullable fields accepted; rejects blank company/sourceUrl |
| `WorkforceClassificationAdapterTest` | Parses full extraction block; `EVENT_TYPE: NONE` → no event produced; missing optional fields → null, not exception |
| `WorkforceDisplacementAdapterTest` | Round-trip toEntity/toDomain; dedup via `existsBySourceUrl` |
| `WorkforceDisplacementControllerTest` | Admin approve/reject transitions; public controller only returns APPROVED rows |
| `WorkforceDisplacementRestControllerTest` | REST list/detail/detect shape |

Target: ~18-22 new tests, consistent with LT-1 (13) and PAY-1 (34, because PAY-1 also touched
`DefendantType`/directory).

---

## 11. Implementation Order

1. `WorkforceEventType.java`, `WorkforceReviewStatus.java` — domain enums
2. `WorkforceDisplacementEvent.java` + its unit test
3. `WorkforceDisplacementPort.java`, `WorkforceClassificationPort.java` — domain ports
4. `WorkforceDisplacementEntity.java` + `WorkforceDisplacementRepository.java` + `WorkforceDisplacementAdapter.java` (+ adapter test)
5. `workforce-displacement-classify.txt` prompt
6. `WorkforceClassificationAdapter.java` (+ adapter test)
7. `WorkforceDisplacementClassificationScheduler.java` + `application.yml` cron key
8. **Manual backfill run** against the Aug 13 Perplexity digest + current headline articles — verify real `PENDING_REVIEW` rows land correctly before building UI on top of empty data
9. `WorkforceDisplacementController.java` (admin) + `workforce-displacement-admin.html` (+ controller test)
10. `WorkforceDisplacementPublicController.java` + `workforce-displacement-public.html`
11. `WorkforceDisplacementRestController.java` (+ test)
12. Update `docs/architecture.md` (new slice row + Thymeleaf/REST tables) and `docs/slice-history.md`
13. Compile + selective test run + manual review of seeded rows + deploy

## 12. What Does NOT Change

- No new RSS/API harvester in Phase 1 — reuses existing topic + article corpus entirely.
- No changes to `FrontierClaim`/`ClaimType` — this is a separate entity, not an extension of
  the claim tracker (see the two-options tradeoff discussed before this plan was written).
- No `HealthcareAiCompany` schema change in Phase 1 (deferred per §3).
- No tier gating — public from day one, same posture as Liability Registry and Payer Litigation.

## 13. Estimated Effort

Comparable to LT-1 (~1 day) rather than full PAY-1 (~2-3 days, which also touched the company
directory and added 3 new RSS feeds) — this slice has **no new harvester and no directory
schema change** in Phase 1. Estimate: **~1-1.5 days**, most of it in steps 4-8 (persistence +
classifier + backfill verification), same as every prior LLM-classifier vertical in this repo.

## 14. As-Built Deltas (2026-12-16)

Pre-implementation research against the actual LT-1 (`LiabilityIncident`) code (not just the
architecture.md prose) surfaced several corrections to this plan, applied before writing any
code:

1. **No separate `WorkforceReviewStatus`.** LT-1 folds `PENDING_REVIEW` into the single
   `IncidentStatus` enum rather than a second field. Built `WorkforceEventStatus` the same way
   (`PENDING_REVIEW`, `CONFIRMED`, `ALLEGED`, `DISPUTED`) — one enum, not two.
2. **`WorkforceClassificationPort.classify()` takes one `NewsArticle`, returns
   `Optional<WorkforceDisplacementEvent>`** — not a batch method. Matches
   `LiabilityClassificationPort`'s actual signature; the scheduler loops per-article.
3. **Prompt returns JSON**, not pipe-delimited `KEY: value` text — `liability-classify.txt` is
   the current house style for new classifiers, not `claim-classifier.txt`'s older format.
4. **Scan tiers are `COMPETITOR, INDUSTRY, PERPLEXITY`**, not `INDUSTRY/LEGAL/COMPETITOR` as
   originally guessed — confirmed against the live DB that the "Healthcare Outsourcing and
   Jobs Layoffs" topic and the Aug 2026 Perplexity digest both land under these three tiers,
   not LEGAL.
5. **No REST controller.** Neither LT-1 nor PAY-1 has one (only Claim Tracker does) — dropped
   from Phase 1 scope to match actual precedent rather than inventing new scope.
6. **Approve transitions `PENDING_REVIEW` → `ALLEGED`**, not a "published" terminal status —
   there's no FILED-equivalent lifecycle step for a displacement event; ALLEGED is the correct
   default confidence level for an unconfirmed classifier proposal becoming visible.
