# Slice MD-1 — FDA MAUDE Adverse Event Harvester (AI/ML-Enabled Device Cross-Reference)

**Project:** AIHealthcare (Spring AI)
**Owner:** Bill Blackmon
**Status:** Scoped 2026-12-19; implemented 2026-12-19 (uncommitted, awaiting manual review) —
see §11 Implementation Notes. The §9.6 supervised live run via the admin trigger has not been
done yet.
**Mirrors:** `RegulatoryHarvestScheduler`/`CompositeRegulatoryHarvester` for the
harvest-a-government-API shape; `LiabilityClassificationAdapter`'s PENDING_REVIEW
auto-propose pattern for surfacing into the existing AI Liability Registry (LT-1/LT-2/LT-3)
— this slice adds a **second, independent source** feeding the same `LiabilityIncident`
table, it does not create a new public page.
**Motivation trigger:** came out of the 2026-12-19 year-end LinkedIn post/newsletter session
on `/liability` — the registry's own disclaimer says its 4 confirmed 2026 cases are a floor,
not a ceiling, because most AI-tool malpractice settlements are confidential and never reach
a public filing. The user asked whether any of that dark matter can be surfaced at all.

---

## 1. Problem / Motivation

A settlement reached **before** any lawsuit is filed (insurer pays the family, a hospital
settles under NDA, nothing ever becomes a court filing) produces zero public record, by
design — no amount of better litigation-tracking closes that gap; it is structurally
invisible. That is *not* what this slice fixes.

What *is* fixable: harm involving an **FDA-cleared** AI/ML medical device doesn't depend on
a lawsuit to become visible at all. Manufacturers and user facilities (hospitals) are legally
required to report device-related deaths and serious injuries to FDA's MAUDE (Manufacturer
and User Facility Device Experience) database regardless of whether anyone ever sues. This is
a **mandatory-disclosure channel independent of litigation** — the one legitimate lever that
bypasses the confidential-settlement dark matter, for the subset of harm involving a cleared
device.

**Scope boundary, stated up front:** this will not catch the kind of cases currently in the
registry (ChatGPT medical-advice harm) — general-purpose LLM chatbots are not FDA-cleared
medical devices, so they never appear in MAUDE. This closes a *different* slice of the gap:
harm from cleared diagnostic/clinical AI tools that never generates a lawsuit, not harm from
unregulated consumer AI products. Worth stating plainly in any future post that cites this
pipeline, so it isn't oversold.

---

## 2. Live-Verified Technical Groundwork (done 2026-12-19, not assumed from memory)

- **openFDA `device/event` endpoint** (`https://api.fda.gov/device/event.json`) is public,
  needs no API key for development-scale volume (confirmed live query returned real
  2026-11-01-dated reports). Rate limits without a key: 240 req/min, 1,000 req/day — a free
  registration key (`api_key` query param) raises this to 240 req/min, 120,000/day, same
  "register for a free key, store in `.env`" pattern already used elsewhere in this project
  (e.g. Alpaca, Perplexity).
- Confirmed real response fields relevant to this slice: `mdr_report_key` (unique report ID),
  `report_number`, `event_type` (`Death` / `Injury` / `Malfunction`), `date_received`,
  `date_of_event`, `pma_pmn_number` (the device's FDA clearance number — e.g. `K203365` — this
  is the join key, see below), `manufacturer_name` / `device[].manufacturer_d_name`,
  `device[].brand_name` / `device[].generic_name`, `device[].openfda.device_name`, and
  `mdr_text[]` (free-text narrative — confirmed present and substantial on a real 2026 report
  in testing, multiple `text_type_code` entries per report).
- Confirmed live volume: **1,081 `Death`-type reports across all medical devices** (not just
  AI) in just a 7-week window (2026-11-01 to 2026-12-19) — this is why Phase 1 restricts to
  `Death`/`Injury` event types only and cross-references against the AI/ML device list before
  persisting anything; `Malfunction` reports (no patient harm) are excluded entirely as noise,
  matching the WF-2 precedent of filtering upstream rather than ingesting everything.
- **FDA's own public "List of AI/ML-Enabled Medical Devices" page** exists and is live at
  `https://www.fda.gov/medical-devices/software-medical-device-samd/artificial-intelligence-and-machine-learning-aiml-enabled-medical-devices`
  (redirects to a dated permalink — confirmed 1,647 distinct device entries on the single
  rendered page as of 2026-12-19, each row carrying the device's 510(k)/PMA/De Novo number
  as an outbound link, e.g. `.../pmn.cfm?ID=K142037`). **This is the critical cross-reference
  the harvester depends on**: MAUDE's `pma_pmn_number` field matches these same clearance
  numbers directly, so "is this adverse event about an AI/ML-cleared device" becomes an exact
  set-membership check — a clearance-number allowlist — not fuzzy device-name matching. This
  is a meaningfully more precise join than WF-2's employer-name matching had available.
- **Open risk, confirmed live:** a naive request to `accessdata.fda.gov`'s MAUDE detail page
  (the only candidate for a per-report public source link) returned a `302` from an Akamai
  edge — the same bot-blocking behavior already hit and worked around in WF-2 (commit
  `177f60fc`, "Akamai UA block" fix). Implementation will need the same browser-like
  `User-Agent` workaround, or fall back to linking the openFDA API query itself (less
  reader-friendly, but always available, no key, no block).

---

## 3. Goals (Phase 1 proposal — not yet confirmed with user)

1. Scrape FDA's AI/ML-Enabled Medical Devices list page on a slow cadence (monthly is more
   than sufficient — FDA updates this page irregularly, roughly quarterly in practice),
   extracting the clearance-number set (`K#####`/`P#####`/`DEN######` patterns) into a small
   persisted allowlist table. No large-file streaming concern here (this is one HTML page,
   not a 150MB spreadsheet) — a plain HTTP GET + regex/Jsoup extraction is enough, no POI
   streaming-parser machinery needed (unlike WF-2).
2. On a separate, more frequent cadence (weekly — MAUDE reports land continuously, unlike
   DOL's quarterly cycle), query `device/event` for `event_type:(Death OR Injury)` within a
   rolling lookback window (proposal: 35 days, to tolerate FDA's own reporting-lag overlap
   without gaps), then **locally** filter results to `pma_pmn_number` values present in the
   AI/ML allowlist — never querying openFDA per-clearance-number (1,647 values would make an
   absurd query string; filter client-side after one bounded date-range pull instead).
3. For each matching report, auto-propose a new `LiabilityIncident` row
   (`incidentType = FDA_FLAG`, `status = PENDING_REVIEW`, `defendantType = VENDOR`,
   `defendant = manufacturer_name` canonicalized via the existing `CompanyAliasResolver`,
   `harmType` mapped from `event_type` — `Death` → a new or existing `HarmType` value, see
   open question in §6 — `title` built from device brand name + event type,
   `notes` populated with a truncated `mdr_text` excerpt, `sourceUrl` per the Akamai-workaround
   decision above). **Deterministic field mapping, zero LLM cost** — unlike
   `LiabilityClassificationAdapter`'s article-based proposals, there is no ambiguous prose to
   interpret here; MAUDE's structured fields map directly onto `LiabilityIncident`'s columns,
   so an LLM call would be pure waste. This keeps MD-1 consistent with the project's
   NO-API-CHARGES-by-default discipline even though that rule is written for social content,
   not pipelines — the same frugality applies here for the same reason.
4. Every proposed incident lands in the **existing** `PENDING_REVIEW` admin queue at
   `/admin/liability` — no new admin page, no new public page. Once approved, it is already
   live on the public `/liability` registry through existing rendering. This is the biggest
   simplification relative to WF-1/WF-2/PAY-1: **MD-1 adds a data source, not a vertical.**
5. Dedup by `mdr_report_key` (MAUDE's own stable unique ID) — never re-propose an incident
   already created from the same report on a later run.
6. Admin manual "Run Now" trigger at `/admin/pipelines/maude/harvest`, mirroring every other
   pipeline's established pattern, plus the two scheduled jobs from items 1–2 above
   (externalized crons, OPS-1 failure-alerting wired in by default like every other
   scheduler added since OPS-1 shipped).

## 4. Out of Scope (this phase)

- `Malfunction`-type reports (device broke, nobody was harmed) — Phase 1 cares only about
  confirmed death/injury, to keep the `PENDING_REVIEW` queue from being swamped with
  low-signal noise. Revisit only if Death/Injury volume against the AI/ML allowlist turns out
  to be surprisingly low and a human reviewer wants more raw material to triage.
- Any attempt to infer "this device uses AI" beyond the FDA's own published list — no
  keyword-guessing from device names. The allowlist is authoritative-or-nothing by design,
  same philosophy as WF-2 preferring a real government source over fuzzy inference.
- Narrative LLM summarization of `mdr_text` into prose — Phase 1 stores a truncated raw
  excerpt (same `truncateBody()`-style cap already used in `WikiCompilationAdapter`), not a
  generated summary. A future phase could add this behind the existing
  `aihealthcare.ai.*`-gated adapters if raw-excerpt review proves too noisy for admins.
- Historical backfill beyond whatever the rolling lookback window covers on first run —
  matches WF-2/WF-1's "forward-looking from here" precedent, not a multi-year import.
- Payer-side or non-FDA-cleared software harm (this is the structural dark-matter gap named
  in §1 — explicitly **not** solved by this slice; do not imply otherwise in any future post).

## 5. Domain Model (proposed — `domain.model` / `domain.port.outbound`)

No change needed to `LiabilityIncident`, `IncidentType` (`FDA_FLAG` already exists), or
`DefendantType` (`VENDOR` already exists). One new domain record for the allowlist/dedup
bookkeeping:

```java
public record MaudeAiDeviceClearance(
        String clearanceNumber,   // "K203365" / "P970003" / "DEN123456" — PK
        String deviceName,        // as listed on the FDA AI/ML page, for display/debug
        Instant lastSeenOnFdaList // refreshed each scrape; stale entries are not purged automatically
) { }
```

```java
public interface MaudeAiDeviceClearancePort {
    void saveAll(List<MaudeAiDeviceClearance> clearances); // upsert by clearanceNumber
    Set<String> allClearanceNumbers();                      // for the in-memory filter pass
}
```

```java
public interface MaudeHarvestPort {
    List<LiabilityIncident> harvestRecentDeathInjuryReports(); // already filtered + mapped;
                                                                 // returns [] entries already
                                                                 // proposed (dedup by mdr_report_key)
}
```

`MaudeHarvestPort`'s implementation owns the "query openFDA, filter by allowlist, dedup by
`mdr_report_key` against existing `LiabilityIncident.sourceUrl`/a new tracking column, map
fields" logic — it returns ready-to-persist `LiabilityIncident` domain objects directly rather
than inventing a parallel `MaudeAdverseEventReport` entity, since nothing downstream of MAUDE
needs anything beyond what `LiabilityIncident` already models. **Open question for
implementation:** whether dedup needs its own `mdr_report_key` column on
`LiabilityIncidentEntity` (clean, explicit) versus overloading `sourceUrl` uniqueness (reuses
the existing dedup pattern LT-1 already has, but conflates two different "source" concepts) —
flagged here rather than decided, since it's a one-line schema choice best made at
implementation time against the real entity.

## 6. Open Questions (need a decision before implementation starts)

1. **`HarmType` mapping for MAUDE's `Death`/`Injury` event types.** The existing enum
   (`MISDIAGNOSIS`, `MEDICATION_ERROR`, `AUTONOMOUS_DEVICE`, `DOCUMENTATION_TRAP`,
   `DELAYED_CARE`, `PRIVACY_BREACH`, `OTHER`) doesn't have a clean fit for "device malfunction
   caused physical injury/death" outside `AUTONOMOUS_DEVICE`, which implies the device acted
   autonomously (not all AI/ML-cleared devices are autonomous — some are decision-support
   only). Options: (a) always map to `AUTONOMOUS_DEVICE` and accept the imprecision, (b) add
   a new `HarmType.DEVICE_MALFUNCTION` value (mirrors how LT-2/LT-3 extended enums when a
   real case didn't fit), (c) default to `OTHER` and let the human reviewer correct it during
   approval. Leaning (b), but this is a schema-touching decision and should be confirmed, not
   assumed.
2. **Allowlist staleness handling.** FDA's list only grows (devices aren't usually removed),
   so monthly re-scrape + upsert is low-risk — but should a clearance number that silently
   disappears from a later scrape be purged from the allowlist, or kept forever once seen?
   Proposal: keep forever (never shrink the allowlist from a disappearance, only grow it) —
   avoids accidentally losing coverage on an incidental page-structure hiccup — but worth a
   one-line confirmation.
3. **Akamai-blocked per-report source URL (§2).** Decide at implementation time whether the
   browser-UA workaround is worth the added fragility versus just linking the openFDA API
   query URL (functional but not a nice reading experience for a registry visitor clicking
   "source").
4. **API key or not.** Development/low-volume testing works with no key at all (confirmed
   live). Decide whether to register a free openFDA key up front (same `.env` pattern as every
   other integration) before the first scheduled weekly run, to avoid hitting the no-key daily
   cap if other `api.fda.gov` usage already exists elsewhere in the app (it does — the existing
   FDA 510(k)/De Novo harvester in `CompositeRegulatoryHarvester` also calls `api.fda.gov`;
   worth checking whether that one already holds a key that this slice should share).

## 7. Infrastructure Layer (proposed)

- `infrastructure.ingestion.maude.FdaAiDeviceListScraper` — fetches the FDA AI/ML list page,
  extracts clearance numbers via a predictable `ID=([KPD]\d+|DEN\d+)` link pattern (confirmed
  live against the real page in §2), upserts into the allowlist table.
- `infrastructure.ingestion.maude.OpenFdaMaudeClient` — thin wrapper over
  `device/event.json`, built on the project's standard **injected `RestClient.Builder`**
  (per the HTTP-client-builder fix already applied across 13 other adapters — do not
  construct a local builder here either), date-range + event-type query construction.
- `infrastructure.ingestion.maude.MaudeHarvestAdapter implements MaudeHarvestPort` —
  orchestrates: pull allowlist → query MAUDE for the lookback window → filter by
  `pma_pmn_number` membership → dedup by `mdr_report_key` against already-proposed incidents
  → map to `LiabilityIncident` (`PENDING_REVIEW`).
- `infrastructure.scheduler.MaudeAllowlistRefreshScheduler` — monthly
  (`aihealthcare.maude.allowlist-refresh-cron`).
- `infrastructure.scheduler.MaudeHarvestScheduler` — weekly
  (`aihealthcare.maude.harvest-cron`), OPS-1 failure-alerting wired in from day one.
- `AdminPipelineController` gains `POST /admin/pipelines/maude/harvest`, same pattern as every
  other manual trigger (`H1bLcaHarvestScheduler`'s, `WorkforceDisplacementClassificationScheduler`'s).
- **No new web page.** `LiabilityTrackerController`'s existing `PENDING_REVIEW` approve/reject
  flow and the public `/liability` registry handle MD-1's output with zero template changes.

## 8. Test Strategy (proposed)

- `FdaAiDeviceListScraperTest` — fixture HTML (a small excerpt of the real page's link
  pattern) → asserts correct clearance-number extraction, no live HTTP call in the test.
- `OpenFdaMaudeClientTest` — mocked `RestClient`, asserts correct query construction
  (date range, event-type filter) and response deserialization against a fixture JSON payload
  shaped like the real response captured in §2.
- `MaudeHarvestAdapterTest` — mocked allowlist + mocked MAUDE client: asserts (a) a
  Death/Injury report whose `pma_pmn_number` is in the allowlist produces a
  `PENDING_REVIEW` `LiabilityIncident`, (b) a report whose clearance number is absent from the
  allowlist produces nothing, (c) a `Malfunction`-type report is excluded even with a matching
  clearance number, (d) a report already proposed on a prior run (same `mdr_report_key`) is
  not re-proposed.
- No `ai-integration`-tagged test needed anywhere in this slice — there is no LLM call in the
  pipeline at all (see §3 item 3's zero-LLM-cost design choice).

## 9. Sequencing (proposed, not started)

1. Resolve the four open questions in §6 with the user.
2. Domain: `MaudeAiDeviceClearance`, `MaudeAiDeviceClearancePort`, `MaudeHarvestPort`.
3. Infrastructure persistence: allowlist entity + repository + adapter.
4. Infrastructure ingestion: FDA list scraper (unit-tested against a fixture, no live scrape
   in tests) → MAUDE client → harvest adapter.
5. Scheduler + admin manual-trigger wiring for both the allowlist refresh and the harvest run.
6. One real, live harvest run via the manual admin trigger (not left unattended on a cron
   first) to confirm real Death/Injury reports against the real allowlist land correctly in
   the `PENDING_REVIEW` queue before the scheduled cron is ever allowed to run unsupervised —
   same discipline WF-1/WF-2 followed.

## 10. Honest Framing for Future Posts Citing This Pipeline

Once live, "AI Liability Registry now cross-references FDA's own mandatory device adverse
event reports" is a legitimately strong claim — it is a real, government-mandated disclosure
channel, not another layer of news-scraping. But it does **not** close the "confidential
pre-litigation settlement" gap named in the 2026-12-19 post/newsletter (see §1's scope
boundary) — any future copy should say "device harm bypassing litigation" specifically, not
imply the registry's floor has become a ceiling.

---

## 11. Implementation Notes (2026-12-19)

### §6 open questions — how they were resolved

1. **`HarmType` mapping** — option (b): new `HarmType.DEVICE_MALFUNCTION` ("Device Malfunction"),
   used for every MAUDE-sourced proposal, Death and Injury alike (not split further). No template
   change needed — `/liability` and `/admin/liability` render `HarmType.values()` generically.
   The LLM prompt `liability-classify.txt` was deliberately **not** extended; the value is MAUDE-only.
2. **Allowlist staleness** — keep forever. `MaudeAiDeviceClearanceAdapter.saveAll()` upserts by
   `clearanceNumber` and never deletes; a number missing from a later scrape keeps its row and its
   old `lastSeenOnFdaList`.
3. **Per-report source URL** — no Akamai/browser-UA workaround. `sourceUrl` is the openFDA query
   for the one report: `https://api.fda.gov/device/event.json?search=report_number:%22<url-encoded report_number>%22`
   (falls back to `mdr_report_key:` only if a report has no report number). It never carries the API key.
4. **API key** — optional and additive: `aihealthcare.maude.api-key` (bound to `${MAUDE_API_KEY:}`,
   blank by default), appended as `&api_key=` only when non-blank. Nothing was added to `.env`;
   `Fda510kHarvester`/`FdaDeNovoHarvester` were not touched.
5. **Dedup key** — no new column. `LiabilityIncidentPort.existsBySourceUrl()` already existed (LT-1)
   and is reused unchanged; the report-number-keyed `sourceUrl` is unique per MAUDE report. A
   per-run `Set` also guards against the same report appearing twice in one pull.

### What was built

- Domain: `MaudeAiDeviceClearance` record, `MaudeAiDeviceClearancePort`, `MaudeHarvestPort`,
  `HarmType.DEVICE_MALFUNCTION`.
- Persistence: `MaudeAiDeviceClearanceEntity` (`maude_ai_device_clearance`, created by
  `ddl-auto: update`), `MaudeAiDeviceClearanceRepository` (PK-only projection query),
  `MaudeAiDeviceClearanceAdapter`.
- Ingestion (`infrastructure.ingestion.maude`): `FdaAiDeviceListScraper` (injected
  `RestClient.Builder`, Jsoup), `OpenFdaMaudeClient` (injected `RestClient.Builder`),
  `MaudeReport` (infrastructure-only data record), `MaudeHarvestAdapter`.
- Schedulers: `MaudeAllowlistRefreshScheduler` (`aihealthcare.maude.allowlist-refresh-cron`,
  default monthly 1st @ 06:15 UTC) and `MaudeHarvestScheduler` (`aihealthcare.maude.harvest-cron`,
  default Wed @ 07:30 UTC), both reporting through `PipelineHealthService.recordSuccess`/`recordFailure`
  (OPS-1 alert emails). Config added to `application.yml` under `aihealthcare.maude`
  (`allowlist-refresh-cron`, `harvest-cron`, `lookback-days: 35`, `api-key`).
- Web: `POST /admin/pipelines/maude/harvest` in `AdminPipelineController` via `PipelineAsyncRunner`,
  plus a `maude-harvest` `PipelineInfo` card on `/admin/pipelines`. No new templates.
- Zero LLM calls anywhere in the slice.

### Selective test run

`mvn test -Dtest=FdaAiDeviceListScraperTest,OpenFdaMaudeClientTest,MaudeHarvestAdapterTest,MaudeAiDeviceClearanceAdapterTest,AdminPipelineControllerTest,LiabilityIncidentAdapterTest`
→ **61 tests, 0 failures, BUILD SUCCESS.** New: `FdaAiDeviceListScraperTest` (5),
`OpenFdaMaudeClientTest` (5), `MaudeHarvestAdapterTest` (5 — the four §8 cases plus empty-allowlist
short-circuit), `MaudeAiDeviceClearanceAdapterTest` (3, `@DataJpaTest`, asserts only on its own
uniquely-prefixed rows). `AdminPipelineControllerTest` gained 2 MAUDE endpoint tests.
`LiabilityIncidentAdapterTest` (unchanged) round-trips every `HarmType` value, so it covers
`DEVICE_MALFUNCTION` persistence. No live HTTP in any test (`MockRestServiceServer` / mocks).

### Deviations from the original plan, and why

All found by live probing of openFDA and the FDA page on 2026-12-19 (read-only, unauthenticated):

1. **Clearance-link pattern.** §2/§7's `ID=([KPD]\d+|DEN\d+)` only matches the 1,647 510(k) links
   (`pmn.cfm?ID=K…`). De Novo (`denovo.cfm?id=DEN…`, 40 links) and PMA (`pma.cfm?id=P…`, 22 links)
   use lower-case `id=`. The scraper matches case-insensitively on `/cfdocs/…?id=` and upper-cases
   the number: 1,709 numbers total. (The page has also been renamed and now redirects to a new
   permalink; the original URL still resolves.)
2. **PMA supplement numbers kept verbatim.** Some PMA entries are supplements (`P980016S939`,
   `P220012S059`, `P130020S005`, `P140011S008`). MAUDE's `pma_pmn_number` only carries the base PMA.
   Reducing to the base would have matched every adverse event for the whole device family — a live
   probe of Oct 1–Dec 19 2026 found ~571 allowlist matches, ~532 of them from just those two base
   PMAs (Medtronic implantable-defibrillator families). Keeping the suffix means supplement-scoped
   listings never match. That cuts the expected review queue to roughly 40 per 2.5 months, and it
   matches the §4 authoritative-or-nothing philosophy. This is a judgment call; reverse it in
   `FdaAiDeviceListScraper.CLEARANCE_LINK` if family-wide coverage is preferred.
3. **Volume / paging.** §2 cited 1,081 Death reports in 7 weeks, but Injury reports are far more
   numerous: a 35-day `date_received` window held **50,763** Death/Injury reports across all devices.
   That is above openFDA's 25,000 `skip` ceiling, so `OpenFdaMaudeClient` queries the window
   **one day at a time** (peak ~4,800/day). It streams each page to the adapter's filter instead of
   collecting the whole window in memory. The design is still "one bounded date-range pull, filtered
   locally" as specified, just sliced by day.
4. **Page size depends on the key.** Without a key, openFDA rejects `limit=1000` with
   `API_KEY_MISSING` (999 and below work). The client therefore uses 100/page with no key and
   1,000/page with one. A 35-day run is therefore ~500 requests and ~350 MB transferred with no key,
   against the 1,000 req/day unauthenticated cap shared with the 510(k)/De Novo harvesters, and ~51
   requests with a key. **Registering the free openFDA key before the weekly cron runs unsupervised
   is strongly recommended.** A cheaper future alternative was not built because §3.2 ruled it out:
   query `pma_pmn_number:(…)` in ~12 batches of ~150 allowlist numbers. The live probe above did
   exactly that in 12 small requests.
5. **Manual trigger refreshes the allowlist first.** On a fresh deploy the allowlist stays empty until
   the 1st of the month. The harvest adapter returns immediately on an empty allowlist rather than
   pulling ~50k reports for nothing. So `POST /admin/pipelines/maude/harvest` runs the allowlist
   refresh and then the harvest in one async job, which makes the §9.6 supervised first run work
   without a second endpoint.
6. **Field-mapping details not spelled out in the plan:** `harmDate` and `filingDate` both use
   `date_of_event`, and `filingDate` falls back to `date_received` when the event date is blank so
   rows still sort on `/liability`. `court` = "FDA MAUDE" and `caseNumber` = MAUDE `report_number`.
   `defendant` falls back to "Unknown manufacturer" if both manufacturer fields are blank, so the
   report still reaches a human instead of being dropped. `notes` starts with a provenance header,
   which says a MAUDE report does not by itself establish AI causation. The scraper throws on a
   zero-number result, so a silent FDA page redesign shows up as an OPS-1 failure, not a 0-row
   success.
7. **Pre-existing test drift fixed in passing:** `AdminPipelineControllerTest` was missing an
   `H1bLcaHarvestScheduler` mock and still expected 31 pipelines. Both are WF-2 leftovers; HEAD
   already had 32 pipelines. The test now has the missing mock plus the two MAUDE scheduler mocks
   and expects 33. Separately, 28 corrupt `"* (1).class"` duplicate files in `target/` (no matching
   sources) were breaking Spring context startup in `@DataJpaTest`/`@WebMvcTest`. They were deleted
   as build artifacts.

### Not yet done

- The §9.6 supervised live run (`POST /admin/pipelines/maude/harvest` against the real allowlist
  and real MAUDE data) before letting the weekly cron run unattended.
- openFDA key registration (`MAUDE_API_KEY`).
