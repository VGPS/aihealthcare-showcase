# Slice WF-2 — H-1B LCA Disclosure Harvester (DOL OFLC Structured Data)

**Project:** AIHealthcare (Spring AI)
**Owner:** Bill Blackmon
**Status:** Planned 2026-12-16 — not yet implemented. This is the "Phase 2" explicitly
deferred by `docs/slice-wf1-workforce-displacement-tracker.md` §3 ("H-1B / visa-specific
tracking... that's Phase 2, tracked separately, not blocking this slice").
**Mirrors:** `RegulatoryHarvestScheduler`/`CompositeRegulatoryHarvester` for the
harvest-a-government-dataset shape; extends (does not replace) WF-1's existing
`WorkforceDisplacementEvent`/`WorkforceClassificationAdapter` pipeline.
**Created:** 2026-12-16

---

## 1. Problem / Motivation

WF-1 added `H1B_SUBSTITUTION` as a reserved `WorkforceEventType` value but deliberately
excluded it from the LLM classifier's extraction options, because the classifier only ever
sees RSS/web/Perplexity-harvested *news* articles — and general AI-healthcare news coverage
essentially never names a specific employer's H-1B usage. Verified empirically 2026-12-16: a
full-corpus, no-date-limit search of `news_articles` for "H-1B"/"H1B" returned 11 raw
substring hits, all of them false positives (base64 image-URL noise in RSS body HTML). There
is nothing to classify, at any lookback depth, because the news corpus doesn't contain real
H-1B coverage — this is a missing-data-source problem, not a missing-article problem.

The real H-1B labor-condition data exists, but it isn't news — it's a structured federal
dataset: the Department of Labor's Office of Foreign Labor Certification (OFLC) publishes
quarterly **LCA (H-1B, H-1B1, E-3) Disclosure Data** files at
`dol.gov/agencies/eta/foreign-labor/performance`. Verified live 2026-12-16 (downloaded and
text-extracted the actual FY2026 Q2 record layout PDF, not assumed from memory):

- Public, no auth, no API key — `.xlsx` files at a predictable URL pattern
  (`https://www.dol.gov/media/LCA_Disclosure_Data_FY2026_Q{n}.xlsx`), ~100 columns,
  150–240MB per quarterly file.
- Confirmed real fields relevant to this slice: `CASE_STATUS`, `DECISION_DATE`, `VISA_CLASS`,
  `EMPLOYER_NAME`, `TRADE_NAME_DBA`, `EMPLOYER_CITY`/`EMPLOYER_STATE`, `EMPLOYER_FEIN`,
  **`NAICS_CODE`** (lets us filter to Health Care and Social Assistance — codes 621/622/623 —
  without guessing from job titles), `SOC_CODE`/`SOC_TITLE`, `JOB_TITLE`,
  `TOTAL_WORKER_POSITIONS`, `WAGE_RATE_OF_PAY_FROM`/`WAGE_RATE_OF_PAY_TO`,
  `WORKSITE_CITY`/`WORKSITE_STATE`, and **`SECONDARY_ENTITY`/`SECONDARY_ENTITY_BUSINESS_NAME`**
  — the "is this worker placed at a client site via a staffing/BPO vendor" flag, the
  structural signal critics of IT-outsourcing "body shops" actually look for.
- `poi-ooxml` is already a `pom.xml` dependency (used for DOCX parsing in DI-1) — no new
  Maven dependency needed. But a 150–240MB file is far too large for POI's DOM-based
  `Workbook.open()` on an EC2 box with `MemoryMax=3G` (see `docs/architecture.md` Deployment
  Shape → Hardening (ED-1)); this requires POI's **streaming SAX reader**
  (`XSSFReader` + a custom `SheetContentsHandler`), which is new technical territory for this
  codebase — every existing harvester handles RSS/JSON/small HTTP responses, not a large
  binary file.

**Critical framing constraint:** an H-1B LCA filing is lawful, routine immigration paperwork.
Filing one is not evidence of displacing a domestic worker. The wrong (and legally/
reputationally risky) design would auto-convert filing volume into `H1B_SUBSTITUTION`
accusations. This slice treats LCA data strictly as **corroborating context**, never as a
standalone trigger — see §5.

---

## 2. Goals (Phase 1 — confirmed with user 2026-12-16)

1. Ingest the **current fiscal year's** quarterly LCA Disclosure Data file(s) only (no
   multi-year historical backfill — matches the forward-looking tracking purpose of WF-1,
   keeps initial storage/bandwidth small). Re-parse only when DOL's published file actually
   changes (content-hash check, same pattern as `PageContentHashEntity`'s SHA-256
   change-detection already used by `WebPageHarvester` — avoids re-downloading/re-parsing
   150–240MB on every scheduled run for no reason).
2. Filter ingested rows to: `NAICS_CODE` in Health Care and Social Assistance (621/622/623)
   **OR** `EMPLOYER_NAME`/`TRADE_NAME_DBA` matches (via the existing `CompanyAliasResolver`
   normalization) a company already in `HealthcareAiCompanyPort.findAll()`. Persist an
   **aggregated** summary, not every raw row — grouped by
   (employer name normalized, fiscal year, fiscal quarter, SOC code), with certified-filing
   count, total worker positions, and a secondary-entity (body-shop placement) flag count.
   Raw-row-per-LCA storage would be unnecessary bloat for what this feature needs.
3. Surface the aggregated data two ways (both confirmed in scope):
   - **Public fact panel** on `/directory/{slug}` — "H-1B Filing Activity" — raw counts by
     fiscal year/quarter and SOC title, framed explicitly as neutral filing-volume facts,
     **not** a displacement claim. Carries its own disclaimer (see §6).
   - **Classifier corroboration** — `WorkforceClassificationAdapter.classify()` gets access to
     the matching company's LCA summary (if any) before calling the LLM; the
     `workforce-displacement-classify.txt` prompt is extended so `H1B_SUBSTITUTION` becomes a
     valid `eventType` output **only** when (a) the article itself alleges domestic-worker
     replacement by visa labor **and** (b) real filing data corroborates it — with the
     specific counts cited in the generated event's `notes` field, same way existing events
     document their classifier confidence.
4. Admin-only manual "Run Now" trigger at `/admin/pipelines/h1b-lca/harvest`, mirroring every
   other pipeline's pattern, plus a scheduled job (config-externalized cron — DOL updates
   quarterly, so monthly is more than sufficient cadence to catch a new release promptly).
5. Streaming parse confirmed acceptable to run directly on the existing EC2 host (no local
   pre-parse/upload-aggregate-only alternative) — peak memory stays low regardless of file
   size because the SAX reader never materializes the full workbook in memory.

## 3. Out of Scope (this phase)

- Ingesting the companion **Worksites** and **Appendix A** files (richer client-site/
  multi-worksite detail) — only the main Disclosure file's `SECONDARY_ENTITY*` columns are
  needed for the body-shop signal in Phase 1.
- Historical backfill beyond the current fiscal year.
- Attorney/agent-level pattern analysis (`AGENT_ATTORNEY_*` columns) — interesting for a law-
  firm-concentration angle, not needed here.
- A public, all-healthcare-employer "H-1B filing leaderboard" independent of the Company
  Directory — scope creep beyond closing the WF-1 gap; Phase 1 only surfaces data for
  companies already tracked in the Directory.
- Any automatic, unreviewed proposal of a `WorkforceDisplacementEvent` from LCA data alone
  with no corroborating news article — every event still flows through the existing
  human-reviewed `PENDING_REVIEW` queue; LCA data only ever adds *evidence* to an
  LLM-classified article-based proposal, never originates one by itself.

---

## 4. Domain Model (`domain.model` / `domain.port.outbound`)

No change needed to `WorkforceEventType`/`WorkforceEventStatus` (already shipped in WF-1).

### `H1bLcaFilingSummary` (new record, domain-pure — no Spring/JPA)
```java
public record H1bLcaFilingSummary(
        String summaryId,              // UUID PK
        String employerNameNormalized, // via CompanyAliasResolver, for directory cross-ref
        String employerNameRaw,        // as filed, for display
        int    fiscalYear,
        int    fiscalQuarter,          // 1-4
        String socCode,
        String socTitle,
        int    certifiedFilingCount,
        int    totalWorkerPositions,
        int    secondaryEntityFilingCount, // SECONDARY_ENTITY = Y rows, within this group
        String sourceFileVersion,      // e.g. "FY2026_Q2" — which DOL file this came from
        Instant ingestedAt
) { }
```

### `H1bLcaPort` (outbound)
```java
public interface H1bLcaPort {
    void saveAll(List<H1bLcaFilingSummary> summaries); // upsert by (employerNameNormalized, fiscalYear, fiscalQuarter, socCode)
    List<H1bLcaFilingSummary> findByEmployerNameNormalized(String employerNameNormalized);
    boolean hasChangedSince(String sourceFileVersion, String contentHash); // change-detection gate
    void recordFileHash(String sourceFileVersion, String contentHash);
}
```

### `H1bLcaHarvestPort` (outbound — the parsing/download boundary, mirrors `RegulatoryHarvestingPort`)
```java
public interface H1bLcaHarvestPort {
    List<H1bLcaFilingSummary> harvestCurrentQuarter(); // returns [] if unchanged since last run
}
```

---

## 5. Infrastructure Layer

- `infrastructure.ingestion.h1b.DolLcaFileResolver` — determines the current FY/quarter file
  URL (DOL's naming pattern is predictable: `LCA_Disclosure_Data_FY{year}_Q{n}.xlsx`); tries
  the latest quarter first, falls back to the prior quarter if a 404 (new quarter not
  published yet).
- `infrastructure.ingestion.h1b.DolLcaDownloader` — streams the file to a temp path (never
  loads it fully into memory even for download), computes a SHA-256 content hash for the
  change-detection gate (reuses the same hashing idea as `PageContentHashEntity`).
- `infrastructure.ingestion.h1b.DolLcaStreamingParser` — POI `XSSFReader` +
  `SheetContentsHandler` SAX-style row callback; applies the NAICS/company-name filter
  per-row (no full-row buffering), accumulates in-memory only the small aggregated-group map
  (bounded by distinct employer×quarter×SOC combinations actually matching the filter, not
  by total row count — the ~700k-row full file is filtered down to a tiny, healthcare-only
  subset before anything is held in memory).
- `infrastructure.scheduler.H1bLcaHarvestScheduler` — `@Scheduled` monthly
  (`aihealthcare.h1b-lca.harvest-cron`), calls `H1bLcaHarvestPort.harvestCurrentQuarter()`,
  reports success/failure via `PipelineHealthService` (OPS-1 pattern — every new scheduler
  gets failure alerting for free).
- `infrastructure.persistence.H1bLcaFilingSummaryEntity` + `H1bLcaFilingSummaryRepository`
  (JPA) + `H1bLcaAdapter` implementing `H1bLcaPort`.
- `AdminPipelineController` gets a new `POST /admin/pipelines/h1b-lca/harvest` entry,
  following the exact pattern of `/admin/pipelines/workforce-displacement/classify`
  (`asyncRunner.runAsync(...)`), plus a `PipelineInfo` row in the pipelines list.

### Classifier integration (extends, does not replace, WF-1's existing adapter)
- `WorkforceClassificationAdapter.classify(NewsArticle article)` gains an internal lookup:
  before building the prompt, resolve the article's extracted/likely company name against
  `H1bLcaPort.findByEmployerNameNormalized()`. If a match exists, inject a new
  `{lcaContext}` prompt placeholder with a plain-text summary (e.g. "DOL records show this
  employer filed 340 certified H-1B LCAs in SOC 15-1211 (Computer Systems Analysts) in
  FY2026 Q2, including 210 flagged as secondary-entity/client-site placements."); if no
  match, `{lcaContext}` renders as "No DOL H-1B filing data available for this employer."
- `workforce-displacement-classify.txt` gains an `H1B_SUBSTITUTION` qualifying-event bullet
  and a worked example, explicit that this `eventType` may only be chosen when the article
  itself describes an alleged domestic-worker replacement by visa labor **and** `{lcaContext}`
  shows real filing data — the LLM is instructed to fall back to `LAYOFF`/`OFFSHORE` if the
  article alleges something H-1B-shaped but `{lcaContext}` has no match (keeps the
  corroboration requirement enforceable in the prompt, not just in docs).

---

## 6. Web Layer

- `PublicCompanyController.detail()` — if `H1bLcaPort.findByEmployerNameNormalized()` returns
  rows for the viewed company, pass them to `company-directory-detail.html` for a new
  "H-1B Filing Activity" card: fiscal year/quarter table, SOC titles, filing counts,
  secondary-entity count. Card carries this disclaimer (mirrors the LT-2 floor-not-ceiling /
  journalism-index pattern already used by Liability and Workforce Displacement):

  > Filing a Labor Condition Application (LCA) for H-1B workers is a routine, lawful part of
  > U.S. immigration law and does not by itself indicate that any domestic worker was
  > displaced. This panel shows filing volume reported to the Department of Labor; it is not
  > an allegation about this employer's hiring practices. See the Workforce Displacement
  > Watch for specific, sourced displacement reports.

- No new public REST endpoint needed for Phase 1 (data surfaces only via the existing
  `/directory/{slug}` Thymeleaf page and as classifier context — no OpenAPI change required).

---

## 7. Test Strategy

- `DolLcaStreamingParserTest` — feed a small fixture `.xlsx` (a handful of synthetic rows
  covering: a healthcare-NAICS match, a non-healthcare NAICS non-match, a directory-name
  match outside healthcare NAICS, a `SECONDARY_ENTITY=Y` row, a denied/withdrawn
  `CASE_STATUS` row that must be excluded) — asserts the aggregation groups correctly with
  no full-file dependency.
- `H1bLcaAdapterTest` — `@DataJpaTest`, upsert-by-composite-key behavior.
- `WorkforceClassificationAdapterTest` — extended with a new case: LCA context present +
  article alleges substitution → `H1B_SUBSTITUTION` proposed; LCA context absent + same
  article → falls back to `LAYOFF`/`OFFSHORE`, never `H1B_SUBSTITUTION`.
- `H1bLcaHarvestSchedulerTest` — change-detection gate short-circuits a second run with an
  unchanged file hash (no re-parse).
- `PublicCompanyControllerTest` — extended for the new card's presence/absence.
- No `ai-integration`-tagged test needed for the harvester itself (no LLM call in it at all);
  only the classifier prompt extension needs the existing `ai-integration` smoke-test class
  extended with one new fixture.

---

## 8. Sequencing

1. Domain: `H1bLcaFilingSummary`, `H1bLcaPort`, `H1bLcaHarvestPort`.
2. Infrastructure persistence: entity + repository + adapter (`@DataJpaTest` green before
   moving on).
3. Infrastructure ingestion: file resolver → downloader → streaming parser, unit-tested
   against a small fixture file (no live DOL download in tests).
4. Scheduler + admin manual-trigger wiring (`PipelineInfo` entry, `AdminPipelineController`
   endpoint).
5. Classifier integration: `{lcaContext}` lookup + prompt extension + adapter test cases.
6. Web: company-detail card + disclaimer.
7. One real, live harvest run against production's actual current-quarter file to confirm
   real healthcare-sector rows land correctly (mirrors how WF-1 was end-to-end verified
   against the live DB before being called done) — do this manually via the admin trigger,
   not blindly on a cron, so the first real run can be inspected before it's left unattended.

---

## 9. Open Risk Notes (carried into implementation, not blocking)

- Employer-name matching will be imperfect — DOL data uses whatever legal name an employer
  typed into a government form (e.g. "Trinity Health Corporation" vs. the Directory's
  "Trinity Health"). `CompanyAliasResolver` reuse gives partial coverage; expect some real
  matches to be missed and some near-miss false negatives, same caveat already documented for
  every other free-text company-name canonicalization effort in this codebase (see
  `docs/architecture.md`'s company-name-canonicalization entry).
- DOL's column names/positions have shifted across fiscal years historically (per public
  research) — the parser should read the **current** file's actual header row by name, not
  assume a fixed column index, so a future DOL schema tweak doesn't silently misalign fields.
