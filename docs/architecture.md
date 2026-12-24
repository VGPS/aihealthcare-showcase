# AIHealthcare — Architecture Reference

> Last updated: 2026-12-22 | Reflects OPS-1, FM-1, FM-5, CT-2, LT-1, LT-2, LT-3, PAY-1, SSO-1, WF-1, WF-2, MD-1, RAG-1, SEC-2, Market Analysis, Enterprise Data, Social Posts, Company-Name Canonicalization, Wiki Faithfulness Gate

## Design Philosophy
Spec-Driven Development + Hexagonal Architecture. The OpenAPI spec is the single source of
truth for the HTTP API surface. The domain layer owns business rules and is framework-free.
Infrastructure adapters are pluggable — swapping the AI provider or scraping strategy
requires no domain changes.

---

## Dependency Rules (enforced by code convention + the `arch-guard` review check)

**Note:** `domain`, `application`, `infrastructure`, `web`, and `api` are Java *packages*,
not separate Maven modules — this is a single-module Maven project (one `pom.xml` at the
repo root, no `<modules>` block; `application/` is a plain source folder, not a reactor
module). The boundaries below are enforced by convention and the `arch-guard` agent's
grep-based checks, not by Maven. Do not pass `-pl <name>` to `mvn` for any of these names —
there is no reactor to select from; just run plain `mvn <goal>` from the repo root.

```
web  ──▶  application  ──▶  domain
                ▲                ▲
         infrastructure/*  ──────┘
              (adapters)
api  ──▶  web   (generated DTOs imported here only)
```

- `domain` → no dependencies outside JDK
- `application` → depends on `domain` only
- `infrastructure/*` → depends on `domain`; may use Spring, Spring AI, HTTP clients
- `web` → depends on `application` + `api` (generated DTOs); uses Spring MVC + Thymeleaf
- `api` → OpenAPI Generator output only; no hand-written code

---

## Completed Slices

| Slice | Description | Tests (cumulative) |
|-------|-------------|-------------------|
| 1 | Ingest & Summarize (in-memory) | baseline |
| 2a | JPA Persistence (H2) | +~30 |
| 2b | Vector Store (pgvector + EmbeddingScheduler) | +14 |
| 3 | Scheduling + Email Delivery + Subscribers | 137 |
| 4 | Prompt Evaluation (LLM-as-judge) | 233 |
| 5 | Web Monitoring & Competitive Intelligence | 264 |
| 6 | Prompt Refactoring (search_prompts, PerplexityHarvester stub) | 323 |
| 7 | RAG Generation + Document Ingestion + HTML Export | 333 |
| 8 | Newsletter Filtering, section ordering, HTML link fixes | ~347 |
| 9 | ~~Market Intelligence Service~~ (removed — superseded by Intelligence Console) | 358 |
| 10 | Analytics Dashboard REST (ingestion / runs / evaluations) | 372 |
| 11 | Analytics Dashboard UI — Thymeleaf at `/dashboard` | 379 |
| 12 | Research Refactor: Perplexity-style staged research architecture | 415 |
| 13 | Research Compare UI: side-by-side LEGACY_GOOGLE vs STAGED_RESEARCH | ~420 |
| 14 | Perplexity Live Integration + Research Compare Resilience | ~430 |
| 15 | Research Result Persistence: durable ResearchRun records + export | ~445 |
| 16 | COMBINED Research Mode: merge Perplexity + DB sources before synthesis | ~455 |
| 17 | ResearchHarvestScheduler: proactive daily COMBINED pipeline per topic | ~458 |
| 18 | Research Dashboard UI — Thymeleaf at `/research/runs` | 460 |
| 19 | Vendor Compare UI — Thymeleaf at `/research/vendors` | 470 |
| 20 | News Listing UI + Beckers feed + topic/name separation | 475 |
| 21 | Newsletter Preview/Edit UI with TinyMCE editor | 485 |
| 22 | Anthropic Healthcare news source refactor: 7 sources + keyword filter | ~490 |
| 23 | OpenAI Healthcare & Google Healthcare news source refactor | ~495 |
| 24 | Perplexity Healthcare news source refactor: 5 sources | ~498 |
| 25 | Topic Summary AI Generation: per-topic 3-sentence summaries on news page | 502 |
| 26 | Cron Job Consolidation + Newsletter Draft-First Workflow | 501 |
| 27 | Tier-based content gating — FREE gets teaser, MEMBER gets full newsletter | 520 |
| 28 | Tier rename (PREMIUM→MEMBER), usage metering, feature gating | 542 |
| 29 | Spring Security session-based authentication — login page, user entity | 551 |
| 30 | Archive Depth Gating — per-tier article date filtering (FREE=7d, MEMBER=unlimited) | 559 |
| 31 | Member-only semantic search — vector similarity, tier gating, usage metering | 567 |
| 32 | Role-based access control — ADMIN vs USER page restrictions, 403 page | 573 |
| 33 | Admin panel — user management table, system status dashboard | 577 |
| 34 | HuggingFace enrichment (cardData, likes, library) + sourceTier removed from UI | 577 |
| 35 | Admin user management actions — toggle enable/disable and change role | 585 |
| 36 | Multi-field article search — criteria-based filtering with JPA Specification | 610 |
| 37 | AI-Enhanced Search — multi-model LLM synthesis (Claude, GPT, Perplexity) | 631 |
| 38 | AI Search UI cleanup — numbered article references, default topK=20 | 633 |
| 39 | Simplify search criteria, expand AI synthesis, Healthcare Dive feed | 631 |
| 40 | Merge Semantic Search into AI Search — unified page + NO_MATCH gating | 627 |
| 41 | New AI Healthcare Companies — company discovery pipeline + MEMBER gating | 681 |
| 42 | Search Result Caching — Caffeine TTL-based cache for AI search | ~685 |
| 43 | Subscriber Self-Service Profile Page — tier badge, usage meter, Stripe portal | ~690 |
| 44 | Email Newsletter Template — professional HTML email with inline CSS | ~700 |
| 45 | API Key Management — X-API-Key header auth for REST endpoints | ~710 |
| 46 | Dashboard Analytics Charts — Chart.js trend + doughnut charts | 713 |
| 47 | AI Search Enhancements — Claude fix + Gemini adapter + UI differentiation | 719 |
| W1 | LLM Wiki — domain records, port interfaces, unit tests | 759 |
| W2 | LLM Wiki — persistence, compilation adapter, REST trigger, scheduler wiring | 800 |
| W5 | Reader-Facing Wiki Provenance UI — wiki index, detail, contradictions pages | 808 |
| W6 | Wiki Linter — orphan/broken-ref/stale detection + scheduled lint runs | 847 |
| W3 | Reversal Watch newsletter section from wiki contradictions | 860 |
| — | Vendor Compare UX Overhaul — checkbox grid, compareSelected(), vendor prompt | 862 |
| — | Dynamic model registry + admin failure notifications + AWS Bedrock adapter | 876 |
| — | CompanyDiscoveryScheduler + model availability gating | 879 |
| R1–R8 | Access Model Redesign — 4-tier (DEMO/FREE_PENDING/FREE/SUBSCRIBER), demo expiration, digest email, Stripe re-enable | 909 |
| — | UI polish: shared CSS extraction, news sort, button fixes, label formatting | 914 |
| — | Trend Detection — weekly keyword frequency analysis (rising/fading/new) with UI + REST | 965 |
| W-WATCH | Custom Watchlists — subscriber watchlist with keyword/company/topic matching + scheduler integration | 1021 |
| R-REG | Regulatory Alert System — FDA 510(k)/De Novo + CMS rules harvesting, watchlist integration, tier-gated UI | 1081 |
| — | Sentiment & Risk Scoring — LLM-powered company sentiment classification | 1465 |
| — | Framework Competitive Analysis + Pipeline Orchestrator | 1509 |
| DS-1 | LLM-Enhanced Deal Signal Alerts — cross-referenced context, detail page, type filtering, tier gating | 1509+ |
| MA-1 | Market Analysis (Phases 1–3) — Perplexity news research, Claude impact classifier, Alpaca market data, weekly rollup, price-reaction scoring | 1509+ |
| ED-1 | Enterprise Data PULL — async job-based data export with LLM query planning, confined file I/O, remote HTTPS connector, job reaper + retention scheduler | 1509+ |
| ED-2 | Enterprise Data PUSH — per-customer cron schedules, DB-sweeper scheduler with atomic claim, email delivery with size-aware attachment/signed-link fallback, schedule CRUD REST + console Schedules tab | 1509+ |
| CR-1 | Copyright-Safe Content Retention — excerpt truncation, robots.txt compliance | 1509+ |
| — | Company Directory Signal Scoring — article velocity + deal bonus + sentiment penalty sort | 1509+ |
| CI-30 | Newsletter Digest Quality — 1-day lookback, 75-article cap, tier priority sort | 1509+ |
| CI-37 | Newsletter/Digest Split — SUBSCRIBER=full newsletter, FREE=digest summary | 1509+ |
| L-1 | Legal Timeline — unified chronological view merging legal articles + regulatory events | 1509+ |
| DI-1 | Document Library — admin upload (PDF/DOCX/TXT/MD, 50MB) with vector store + public wiki | 1509+ |
| SSO-1 | SAML2 Enterprise SSO — multi-tenant IdP registry, JIT provisioning, admin CRUD, dual auth | 1509+ |
| — | Combined LinkedIn + Facebook Social Post Generator — tier-gated, market-digest-sourced | 1509+ |
| — | Deal Signal Staleness Fix — 30-day scan window, keyword fallback, standalone 6-hour cron | 1509+ |
| — | Company Outreach CRM — employment/subscription outreach tracking, 1-to-many contacts, datalist combo box with live contact preview, inline Register to Directory form | 3,105 |
| PC-1 | Spring AI 1.0.0 → 1.1.6 upgrade — groundwork for prompt caching; no adapter changes (every current prompt template is below Anthropic's cache-minimum for the model it runs on) | 3,105 |
| PC-2 | Per-Pipeline LLM Token Usage Tracking — `CallAdvisor` + `ChatClientCustomizer` captures every Anthropic call's tokens, tagged by pipeline via a `ThreadLocal`; admin dashboard panel shows 7-day cost by pipeline and by model | 3,123 |
| W7 | Wiki Hybrid Search — `WikiQueryAdapter.findRelevantPages()` merges keyword/LIKE hits with a pgvector semantic-similarity leg (new `WikiEmbeddingScheduler`, shared `PgVectorStore` tagged `type=wiki_page`) for non-blank queries only; blank-query "return everything" contract (used by `WikiLintScheduler`/`WikiLintController`/`FeedHarvestScheduler`) unchanged | 3,139 |
| LT-1 | AI Liability Incident Tracker — `LiabilityIncident` domain record, `LiabilityIncidentPort`, JPA adapter, admin CRUD (`/admin/liability`) with pending-review queue, public registry (`/liability`) with `IncidentType`/`HarmType`/`IncidentStatus` filter pills + filing-date sort, `LiabilityClassificationAdapter` (LLM auto-propose from harvested articles), 4 extended LEGAL-tier RSS feeds, 13 selective tests | 3,139+ |
| CT-1 | Frontier AI Claim Tracker — `FrontierClaim` domain record, `ClaimType` (8 values) + `ClaimVerdict` (5 values) enums, `ClaimClassifierAdapter` (batch LLM extraction + contradiction detection), `FrontierClaimAdapter` JPA, admin CRUD + public `/dashboard/claims` page with verdict/company/type filter dropdowns, sortable columns, expandable evidence notes, tier-gated CSV export, Generate Post action, sentinel-company filtering; `ClaimTrackerRestController` at `/api/v1/claims`; public `/claims/methodology` page with live stats + verdict definitions; Playwright e2e screenshot automation; 43 selective tests | 3,460 |
| CT-2 | Frontier Claim structured hype fields — `HypeSeverity` enum (MILD/MODERATE/SEVERE) + `DeploymentContext` enum (CLINICAL/OPERATIONAL/RESEARCH/GENERAL) added as first-class DB columns (`hype_severity`, `triggering_phrase`, `deployment_context`) on `frontier_claims`; `ClaimClassifierAdapter.parseEvidenceNotes()` extracts `[SEVERITY:x][CONTEXT:x][TRIGGER:x]` prefix from LLM output; claim-tracker UI replaced Alpine.js parser with direct Thymeleaf rendering + added Severity/Context filter dropdowns; severity sub-badge in Verdict cell; 16 new tests | 3,476 |
| ROI-1 | Longitudinal ROI Claim Tracking — 3 structured fields (`claimedMetric`, `claimedValue`, `claimedUnit`) on `FrontierClaim`/`FrontierClaimEntity`; `claim-classifier.txt` prompt METRIC/VALUE/UNIT extraction for COST_CLAIM/OUTCOME_CLAIM; `RoiCompanyTimeline` domain record with verdict ratios + escalation detection; `RoiClaimService` domain service (groups by company, chronological sort, numeric escalation); `RoiWatchController` at `/dashboard/roi` with Chart.js grouped bar chart, company cards, verdict distribution bars, tier-gated company limit; `/dashboard/roi/{company}` detail page with chronological claim cards + structured ROI pills; `findByTypeIn()` port/repository query; 20 new selective tests | 3,496 |
| ROI-2 | Curated ROI Evidence Store — separate `RoiSource` (9 fields) + `RoiClaim` (20 fields) domain records with `BigDecimal` precision, CI intervals, p-values, sample sizes; 6 domain enums (`RoiSourceType`/`ReliabilityTier`/`RoiMeasurementType`/`EvidenceType`/`ConfidenceLevel`/`ReviewStatus`); `RoiEvidenceService` with approve/reject workflow; `RoiSourcePort`/`RoiClaimPort` outbound ports (12+5 methods); JPA adapters + repositories; admin CRUD at `/admin/roi-evidence` with pending-review queue, filterable claims table, source registry; 44 sources + 41 claims seeded from primary research (NEJM, Bain, HFMA, SEC EDGAR); 57 selective tests | 3,553 |
| LT-2 | Liability Registry hardening (from external AI-governance reviewer feedback) — `DefendantType` enum (VENDOR/HEALTH_SYSTEM/INDIVIDUAL_CLINICIAN/OTHER) as a new nullable, filterable field on `LiabilityIncident` surfacing clinician-level accountability distinct from vendor liability; `authorizedScope` nullable field capturing what the deploying org claimed the AI was authorized to do (LLM-extracted where the source article states it); public `/liability` disclaimer block — registry is a journalism/archive index of public filings, not a legal determination, and reflects a floor (not a ceiling) on actual incidents given confidential settlements; `LiabilityClassificationAdapter`/`liability-classify.txt` extended to extract both new fields; 8 new tests | 3,561 |
| LT-3 | Liability Registry — `DATA_BREACH` added to `IncidentType` and `PRIVACY_BREACH` added to `HarmType`, covering a disclosed security incident at an AI healthcare vendor or AI-powered clinical tool that exposed patient health information (scoped to exclude generic non-AI organizational breaches); `liability-classify.txt` extended with the new qualifying category and a teaching example; 1 new test | 3,562 |
| PAY-1 | Payer/Prior-Authorization AI vertical — `ClaimType` extended with `DENIAL_AUTOMATION_CLAIM`/`ACCURACY_CLAIM`/`REGULATORY_COMPLIANCE_CLAIM` (reuses existing `ClaimClassifierAdapter`); `DefendantType` extended with `PAYER`/`PAYER_SUBSIDIARY`, reused as a new nullable `defendantType` column on `HealthcareAiCompany` (classifier-driven, LT-2-safe nullable-column pattern) with a new filter pill on `/directory`; full `PayerLitigationEvent` vertical slice mirroring LT-1 1:1 — domain record, `PayerCaseStatus` enum, `PayerLitigationPort`, JPA adapter, `PayerLitigationClassificationAdapter` (LLM auto-propose from LEGAL+INDUSTRY tier articles) + `PayerLitigationClassificationScheduler`, admin CRUD at `/admin/payer-litigation`, public registry at `/payer-litigation`; cases also surface in the existing Legal Timeline (`/dashboard/legal`) as a new "Payer Litigation" category; 3 new `INDUSTRY`-tier trade-press RSS feeds (Fierce Healthcare Payers, Becker's Payer Issues, Health Payer Intelligence) + extended CMS regulatory `ai-keywords` (reuses existing `CmsRuleHarvester`/Federal Register API, zero new harvester code); seeded with 19 real payer/vendor companies and the 2 active litigation cases (Lokken v. UnitedHealth, Kisting-Leung/Snyder v. Cigna); 34 new tests | 3,596 |
| OPS-1 | Failure email alerts for every scheduled job — audit of all 27 `@Scheduled` methods (11 already reported, 12 swallowed failures silently, 3 uncaught); `ScheduledJobErrorHandler` catch-all on the task scheduler; 12 silent jobs report via `PipelineHealthService.recordSuccess`/`recordFailure`; `TokenUsageLoggingAdvisor` alerts on Anthropic account blocks and pipeline LLM failures; multipart alert email with red ERROR box, root cause, stack trace and recent thread log (`RecentLogBuffer` Logback appender); 24h per-key throttle; research harvest now runs only as a cascade step and reports total failure as FAILED | 3,596+ |
| FM-1 | Frontier Model Enterprise Healthcare coverage gap closed — Microsoft, Oracle, and NVIDIA added to all three independent company-tracking registries that previously only covered Anthropic/OpenAI/Google/AWS: (1) `application.yml` feed sources — one Google-News-RSS-search driver + a COMPETITOR-tier static page per vendor, plus a keyword-filtered `blogs.nvidia.com/feed/` entry (NVIDIA's own healthcare-category RSS 403s; the general blog feed doesn't); (2) `WebMonitoringController`'s hardcoded sentiment-pipeline `anchors` array, which builds `CompanyProfile` rows from topic-feed articles and drives `AnalyzeCompanySentimentUseCase`; (3) the `aihealthcare.frameworks.companies` YAML list that drives Framework Analysis. Slugs were deliberately chosen (or the anchor's display name adjusted, e.g. `"NVIDIA"` → `"NVIDIA Healthcare"`) so `SlugUtils.toSlug()` output matches the existing public `/directory` slug for Oracle (`oracle-health`) and NVIDIA (`nvidia-healthcare`) with no renames; a missing `/directory` row for Amazon Web Services (tracked by Sentiment/Framework for over 3 months but never in the company directory) was added in `data.sql` with the matching `amazon-web-services` slug. **Known, documented, intentionally-not-fixed gap:** Google has 3 directory rows (`google-google-cloud`, `google-cloud-google-health`, `google-deepmind-alphafold`) and Microsoft has 2 (`microsoft-corporation-healthcare-azure-health-data-services`, `microsoft-nuance-dax-copilot-dragon-ambient-experience-copilot`), none matching the single `google`/`microsoft` anchor slug Sentiment and Framework Analysis use — forcing a merge or rename risked losing provenance on rows that may legitimately represent distinct sub-entities, so this was left as a cross-reference gap for future work (e.g. a `canonical_slug` column) rather than resolved here. Frontier Claim Tracker was already company-agnostic (free-text `company` column, no schema change needed) but had zero rows for any of these six vendors; it depends on this slice's new article volume before a classifier run against them produces anything. **Verified live 2026-12-10** (prior Anthropic key had expired — rotated, see memory): harvest confirmed working for Microsoft and NVIDIA (new articles landed from both the Google-News driver and the COMPETITOR page); Oracle's Google News results were all >30 days old on this run (existing staleness filter, not a bug) but Oracle already has substantial pre-existing coverage via general feeds. Sentiment pipeline (title-match + topic-match) successfully scored all 7 companies fresh. Framework Analysis (topic-match only, `MIN_ARTICLES = 3`, silent skip below threshold) scored Google/Amazon/Anthropic/NVIDIA but **silently skipped Microsoft (2 topic-tagged articles) and Oracle Health (0 topic-tagged articles)** — both below the 3-article minimum on day one; this will self-resolve as the new feeds accumulate over subsequent scheduled harvests, since `FrameworkAnalysisService.collectArticles()` only trusts topic-tagged articles, unlike Sentiment's broader title-match fallback. Separately, OpenAI's Framework Analysis failed to parse on all 3 attempts (`FrameworkAnalysisLlmAdapter.parseResponse() | failed to parse essential sections`) — a pre-existing flakiness bug unrelated to this slice, left unfixed (out of scope). Claim Tracker's `/api/v1/claims/detect` only scans a rolling 24-hour article window (not a backfill), so it returned zero claims for all six vendors on this first run — expected, not a bug; it will begin surfacing claims once enough fresh daily volume passes through the new feeds. |
| — | Company-name canonicalization — new `CompanyAliasResolver` (domain.service, pure Java) fixes near-duplicate company rows produced by free-text LLM extraction (discovered via Amazon splitting into 4 ROI Watch cards: "Amazon", "Amazon Web Services", "Aws", "Amazon (aws)"); `resolveAlias()` (alias-lookup, pass-through on no match) wired into `LiabilityClassificationAdapter`/`PayerLitigationClassificationAdapter` defendant fields, `DealClassificationAdapter` company/counterparty fields, `RoiClaimService.getRoiEvolution()`/`getRoiClaimsByCompany()` (read-time, fixes already-persisted rows with no data migration), `PerplexityCompanyDiscoveryService.normalizeName()`, `CompanyDeduplicator.normalize()`, and `OutreachController.registerCompany()` (replacing a third independent ad hoc normalization regex with `SlugUtils.toSlug()`); `canonicalizeWithTitleCaseFallback()` (alias-lookup falling back to title-case) replaces `ClaimClassifierAdapter`'s old `toTitleCase()`, which previously mangled all-caps brand names ("OpenAI"→"Openai", "AWS"→"Aws") — also fixed as a side effect. Deliberately does **not** merge Google/Microsoft sub-brands, consistent with the FM-1 gap above (ambiguous whether those represent genuinely distinct product lines). Does **not** backfill already-persisted `frontier_claims`/`liability_incidents`/`payer_litigation_events`/`deal_signals` rows written before this fix — those keep their original un-canonicalized text; only the ROI Watch read path self-heals without a migration. 8 new/updated test classes, 100 tests passing. | 3,596+ |
| FM-5 | FM-1 coverage-gap hardening — closes two of the three gaps FM-1 documented as known-but-deferred. **Gap 1 (Google/Microsoft slug mismatch):** new `FrontierAnchorSlugResolver` (domain.service, pure Java) — a static resolution function, deliberately *not* a persisted `canonical_slug` column, so no production data migration or write was needed — maps a `/directory` slug containing `google`/`microsoft` back to the `google`/`microsoft` anchor slug the Sentiment pipeline scores under; wired into `PublicCompanyController.detail()` so a sub-brand row's sentiment lookup falls back to the parent lab's score instead of silently showing nothing. Sub-brand rows are still not merged/renamed, consistent with FM-1's original reasoning. **Corrected same-day after a user-reported 404** on a slug this entry originally cited (`google-google-cloud`) — that slug never existed; FM-1's architecture.md examples turned out to be stale/approximate. Verified against the live production `/directory` instead: the real validated rows are `google`, `google-deepmind`, `alphabet-inc-google`, `microsoft-corporation-healthcare-azure-health-data-services`, `microsoft-nuance-dax-copilot-dragon-ambient-experience-copilot`, `nuance-microsoft-dax` — two of those six (`alphabet-inc-google`, `nuance-microsoft-dax`) don't have the anchor name as a slug *prefix*, so the resolver's first version (prefix-only) missed them; widened to substring containment after confirming via direct query that no unrelated validated company's slug contains `google`/`microsoft` today. Separately discovered via the same production query: `company_sentiments` currently has **zero** rows for Microsoft, Oracle Health, or NVIDIA Healthcare despite FM-1's "Sentiment pipeline... successfully scored all 7 companies fresh" note — only `google` (plus `openai`, `amazon-web-services`, `anthropic`, and a few non-frontier companies) actually has a persisted sentiment row, so this fix is only visibly demonstrable for Google's sub-brand pages right now; Microsoft's slug-resolution path is correct but has no sentiment row to fall back to until that pipeline runs again. **Gap 3 (OpenAI Framework Analysis parse failures):** `FrameworkAnalysisLlmAdapter` hardened — header matching now tolerates space/underscore/colon header variants (not just the exact `"OVERALL_ASSESSMENT:"` spelling), a non-numeric dimension score token (e.g. a model writing `"N/A"` instead of the prompt's documented 1-2 floor) now defaults to score 1 instead of silently dropping that whole dimension, and a missing/blank `OVERALL_ASSESSMENT` section no longer discards an otherwise-valid result (substitutes a placeholder string, since `FrameworkAnalysis`'s domain record requires non-blank). **Gap 2 (Oracle/NVIDIA below `MIN_ARTICLES`) — checked programmatically against the local Postgres dev DB rather than assumed:** NVIDIA Healthcare AI now has exactly 3 topic-tagged articles, clearing the `MIN_ARTICLES = 3` threshold (`<` not `<=`) — FM-1's "self-resolves as feeds accumulate" prediction held for NVIDIA. Oracle Health AI did **not** self-resolve: 0 articles are topic-tagged despite 22 real articles already mentioning "Oracle Health" by title/body — the topic-tagging path for Oracle's feeds isn't working, not just slow to accumulate. Fixed by adding `ArticleIngestionPort.fetchArticlesByCompanyNameMention()` (new adapter method delegating to the same `NewsArticleRepository.findRealArticlesByCompanyName()` query the Sentiment pipeline already uses) and wiring it into `FrameworkAnalysisService.collectArticles()` as a title-match fallback merged (deduplicated by article ID) alongside the existing topic-tag collection — Framework Analysis no longer trusts topic tags exclusively, matching Sentiment's long-standing broader-match behavior. 19 new/updated tests (`FrontierAnchorSlugResolverTest` new; `FrameworkAnalysisLlmAdapterTest`, `FrameworkAnalysisServiceTest`, `PublicCompanyControllerTest` extended). | 3,615+ |
| WF-1 | Workforce Displacement Tracker — closes the gap surfaced by a 2026-12-16 labor-market review of the article corpus (Bronx Hospital nurses replaced by outsourced AI, Trinity Health's confirmed 10.5% revenue-cycle cut to an external partner, Intermountain/UnityPoint offshoring found in an Aug 2026 Perplexity research digest). Mirrors LT-1/PAY-1 exactly: `WorkforceDisplacementEvent` domain record (eventType LAYOFF/OFFSHORE/AI_AUTOMATION/H1B_SUBSTITUTION, status PENDING_REVIEW/CONFIRMED/ALLEGED/DISPUTED, headcountAffected, functionAffected, destinationCountry, vendorInvolved), `WorkforceDisplacementPort`/`WorkforceClassificationPort`, JPA adapter, `WorkforceClassificationAdapter` (LLM auto-propose, JSON output, `workforce-displacement-classify.txt` prompt) + `WorkforceDisplacementClassificationScheduler` (06:55 UTC daily, scans COMPETITOR+INDUSTRY+PERPLEXITY tiers — confirmed against the live corpus that the "Healthcare Outsourcing and Jobs Layoffs" topic and the Perplexity outsourcing digest land under these tiers, not LEGAL), admin CRUD at `/admin/workforce-displacement`, public registry at `/workforce-displacement` with type/status/function filter pills + event-date sort + the same LT-2-style floor-not-ceiling disclaimer. `H1B_SUBSTITUTION` is reserved in the enum but deliberately excluded from the classifier prompt's extraction options. **This is a missing-data-source gap, not a scan-window gap** — widening `lookback-days` would not surface H-1B substitution cases, because the classifier only ever sees RSS/web/Perplexity-harvested news articles, and general AI-healthcare news coverage essentially never names specific employers' H-1B usage. The authoritative source for that is the Department of Labor's own H-1B LCA (Labor Condition Application) disclosure data — a separate, structured, quarterly-published government dataset (bulk CSV/Excel from DOL's OFLC, no RSS/API) that nothing in the current ingestion pipeline touches. Confirmed empirically 2026-12-16: a full-corpus, no-date-limit search of `news_articles` for "H-1B"/"H1B" returned 11 raw substring hits, and all 11 were false positives — coincidental matches inside base64-encoded image URLs embedded in harvested RSS body HTML (e.g. `...RRIUUX6H4jh3jJx...`), not real H-1B coverage. Zero genuine H-1B-related articles exist in the harvested corpus at any date range, so even an infinite lookback window would still find nothing to classify. Closing this gap requires a dedicated harvester for DOL's OFLC LCA disclosure files cross-referenced against the company directory (the same shape as `RegulatoryHarvestScheduler`'s FDA/CMS pattern) — out of scope for this slice. 4 new test classes (`WorkforceClassificationAdapterTest`, `WorkforceDisplacementAdapterTest`, `WorkforceDisplacementControllerTest`, `WorkforceDisplacementPublicControllerTest`), 27 tests passing. End-to-end verified against the live local DB on 2026-12-16: a full-window classifier run (199 candidate articles) correctly proposed one real `PENDING_REVIEW` event (Bronx Hospital `AI_AUTOMATION`) and zero false positives; a manual "Run Now" trigger was added at `/admin/pipelines/workforce-displacement/classify` mirroring the Liability pipeline's pattern. GUI surfacing added same day: a "Workforce Watch" dashboard widget (`DashboardController`, `dashboard.html`) showing the latest 3 published events linking to the public registry, and a template-based "Workforce Displacement Watch" newsletter section (`WorkforceDisplacementSectionBuilder`, mirrors `LegalBriefSectionBuilder`'s `##`/`||` bullet-list format, zero LLM cost) appended to every newsletter draft when qualifying events exist in the trailing 7 days. See `docs/slice-wf1-workforce-displacement-tracker.md` for the full plan. **Deployed to production 2026-12-16** (first deploy of this slice): `/workforce-displacement` now returns 200 instead of redirecting to `/login`. The first production run of `/admin/pipelines/workforce-displacement/classify` proposed zero events — not a bug, a lookback-window gap: `aihealthcare.workforce-displacement.lookback-days` defaults to 7, and the real-world Montefiore/Bronx articles that motivated this slice (Jacobin, Truthout) were already 8–9 days old by deploy day, so they fell outside the scan window even though production's `news_articles` table has them. Worked around for this one case via the admin page's own manual "Add Event" form (`/admin/workforce-displacement/add`, documented as the intended fallback in the page's own subtitle text) followed by `approve()` (`PENDING_REVIEW` → `ALLEGED`, per `WorkforceDisplacementController.approve()` — approval does not claim `CONFIRMED`), so the Bronx Hospital/Montefiore nursing-automation case (12 nurses, per Truthout) is now live and public, with its `notes` field documenting the manual-seed provenance and the five source articles (Norwood News, WNY Labor Today, Crain's NY Business, Truthout, Jacobin) behind it. The lookback-window gap itself is left unfixed — future daily scheduler runs (06:55 UTC) will naturally catch new qualifying articles within their 7-day window; this only affected backfilling pre-existing older stories on first deploy. |
| W-FAITH | Wiki Faithfulness Gate — closes the "primary-source record undercut by LLM misrepresentation" risk in `WikiCompilationAdapter.compileNewSources()`, which previously persisted every LLM-compiled page with no check that generated prose was grounded in its cited sources (`SlopLinter.lintWiki()` only checks style, never faithfulness, and is advisory). New `WikiFaithfulnessPort`/`WikiFaithfulnessAdapter` (mirrors `ClaimClassifierAdapter`'s batching/parsing pattern, Sonnet-tier model via `aihealthcare.ai.faithfulness-check-model`) runs a second LLM-judge pass per compilation batch over each generated page against its source excerpts, returning `FaithfulnessVerdict.GROUNDED`/`MINOR_EXPANSION`/`UNSUPPORTED`/`UNCHECKED`; `UNSUPPORTED` pages are **not persisted** this run (skipped, retried next batch, `[FAITHFULNESS]` warning added to `CompilationReport`) — the first blocking (not advisory) content gate in the wiki pipeline. Any LLM/parse failure on the judge call yields `UNCHECKED` (logged WARN), and since commit `2fd6c620` (same day) `UNCHECKED` pages are skipped like `UNSUPPORTED` ones — the gate **fails closed**, so a judge outage pauses wiki writes rather than publishing unchecked pages. **2026-12-24 fix:** the judge was receiving no source text (the compile prompt only returns article IDs, so every `SourceRef.excerpt` was null) and rejected every page from Dec 15; `WikiCompilationAdapter.resolveSources` now fills each excerpt from the real article body (2,000-char cap); **Follow-up 2026-12-24:** compile now skips pages whose cited sources all have under 300 chars of body text (`MIN_SOURCE_BODY_CHARS`); `wiki-detail.html` states per page what was checked (grounded / beyond sources / unsupported / no sources / unchecked); `WikiFaithfulnessRecheckAdapter` + `POST /admin/pipelines/wiki-faithfulness/recheck?limit=N` re-judges still-`UNCHECKED` pages from real article bodies (pages with no usable source text are marked `Not checkable`). A full re-check (~$2 list) judged 613 pre-gate pages: 105 grounded, 221 minor expansion, 287 unsupported; 1,312 had no source text on record. The 21 headline-only new pages and the 287 unsupported pages were quarantined (not deleted) into `wiki_quarantine_*` tables and removed from the live wiki and vector store; 1,640 pages remain live. **Source re-attach (2026-12-24):** `WikiSourceReattachAdapter` re-matched 1,256 source-less pages to real articles by similarity and judge-verified them: 430 gained verified sources, 786 were judged UNSUPPORTED and quarantined (live wiki now 854 pages; `wiki_quarantine_pages` holds 1,094), 43 found no similar article and stay live as "unchecked, no sources". **Quarantine retention:** the `wiki_quarantine_*` tables are temporary, not an archive. Required before deletion: hand-review a random sample of ~30 quarantined pages to measure judge false-positive rate (restore any wrongly rejected; if >10% are wrong, re-judge instead of dropping). **Sample review done 2026-12-24:** 32 re-attach-quarantined pages read against the judge's stated rationale; 0 wrongly rejected. Every rationale named a specific claim absent from the sources (invented names/figures, wrong dates, or analysis resting on a headline-only source). About 8 of the 32 had a core fact the sources did support, so they could be rebuilt as short factual stubs if wanted. This checks the judge's reasons, not a fresh re-read of every source article. Drop date: 2027-03-24 (90 days); then drop the tables and record only the counts here. Pages are LLM-derived and regenerable from `news_articles`, which are never deleted. Policy: wiki content must be verifiable against an original downloaded article, never LLM inference alone. **Headline-stub sweep (2026-12-24):** the 300-char source minimum counted markup, so Google News items (an anchor tag plus a redirect URL, under 100 chars of real text) passed as bodies; `WikiCompilationAdapter.hasUsableText()` now strips tags/entities first and is used by compile, re-check and re-attach. 133 live pages whose only sources were such stubs were quarantined (live wiki 722 pages; `wiki_quarantine_pages` 1,227). 91 further live pages whose every source had under 300 chars of text (headline-only plain text or one-paragraph blurbs) were quarantined the same day after review. The 43 no-similar-article pages (`UNCHECKED`, no sources) were quarantined too, so every live page now has at least one source ref to an article with 300+ chars of text: live wiki 588 pages, `wiki_quarantine_pages` 1,361, 35 contradictions (24 without sources). One quarantined page (`community-health-network-oracle-health-digital-chief`) was restored as a hand-written, single-source stub. `WikiLintService`/`LintReport` gained a 5th check, `unfaithfulPages`, read purely from the persisted `WikiPageEntity.faithfulnessStatus`/`faithfulnessNote` columns at scheduler time — zero added LLM cost in `WikiLintScheduler`'s daily run. Separately fixed the UPDATE wholesale-replace gap: `buildPrompt()` previously showed the LLM only a one-line summary of each existing page on re-compilation, risking silent loss of prior accurate facts; it now includes full existing-page content (newest-updated first, ~40k-char budget) and `wiki-compile.txt` instructs the model to preserve prior accurate facts unless directly contradicted by new sources. `wiki-detail.html` gained an amber disclaimer (reusing `liability-public.html`'s box pattern) stating the page was LLM-compiled and faithfulness-checked, not a guarantee of accuracy, with a conditional second sentence on any page with an open faithfulness flag. Document-upload text was confirmed already bounded — `WikiCompilationAdapter.truncateBody()` caps every article body (including the Document Library pseudo-article) at 2,000 chars before the compile prompt, so no separate excerpt-cap change was needed there. Deliberately deferred: per-origin (document vs. news) strictness or disclaimer wording, sentence-level/per-claim provenance, full diff/merge UI, chunked document ingestion. New tests: `WikiFaithfulnessAdapterTest`; extended `WikiCompilationAdapterTest`, `WikiLintServiceTest`. |
| WF-2 | H-1B LCA Disclosure Harvester — closes the WF-1-documented missing-data-source gap for `WorkforceEventType.H1B_SUBSTITUTION` (the harvested news corpus has zero genuine H-1B coverage at any lookback depth; real H-1B data is a structured DOL dataset, not news). New `H1bLcaFilingSummary` domain record (aggregated per employer/fiscal-year/fiscal-quarter/SOC-code, not per-raw-row) + `H1bLcaPort`/`H1bLcaHarvestPort` outbound ports; `H1bLcaFilingSummaryEntity`/`H1bLcaIngestedFileEntity` JPA persistence with upsert-by-composite-key and a SHA-256 file-hash change-detection ledger so a 150–240MB quarterly DOL file is never re-downloaded/re-parsed when unchanged; `DolLcaFileResolver` (federal fiscal year/quarter URL resolution, current-fiscal-year-only, newest-quarter-first with fallback), `DolLcaDownloader` (streaming SHA-256 hash, never buffers the full response), `DolLcaStreamingParser` (Apache POI `XSSFReader`/`XSSFSheetXMLHandler` SAX event API — never materializes the ~700k-row workbook in memory, safe under the EC2 host's `MemoryMax=3G` cap; header-driven column lookup, not fixed-index, since DOL's column layout has shifted across fiscal years), `H1bLcaHarvestAdapter` orchestrating download → change-detection → NAICS 621/622/623-or-directory-name filter → aggregate → persist; `H1bLcaHarvestScheduler` (monthly, OPS-1 failure-email alerting) + an admin manual "Run Now" trigger at `/admin/pipelines/h1b-lca/harvest`. Corroboration design constraint (not an auto-trigger): `WorkforceClassificationAdapter` does a cheap pre-LLM keyword match of the article against the Company Directory, looks up any matching employer's DOL filing summary, and injects it into the `workforce-displacement-classify.txt` prompt as a new `{lcaContext}` placeholder — `H1B_SUBSTITUTION` is only ever proposed when the article itself alleges domestic-worker substitution **and** real filing data corroborates it; an uncorroborated allegation falls back to `LAYOFF`/`AI_AUTOMATION`. Public-facing: `/directory/{slug}` gained a neutral "H-1B Filing Activity" fact panel (fiscal period, SOC occupation, certified filing count, secondary-entity/client-site placement count) carrying an explicit disclaimer that a filing is lawful routine immigration paperwork, not a displacement claim, with a link to the Workforce Displacement Watch for actual sourced reports. Employer-name matching reuses the same lowercase/strip-non-alphanumeric normalization as `CompanyDeduplicator`, with prefix-containment fallback — an acknowledged imprecision (DOL's filed legal name, e.g. "Trinity Health Corporation," often differs from the Directory's display name) documented as an open risk rather than solved with fuzzy matching in this slice. See `docs/slice-wf2-h1b-lca-harvester.md` for the full plan, including the Phase-1 scope decisions (fact panel + classifier corroboration both built; current-fiscal-year-only backfill; on-EC2 streaming parse) confirmed with the user before implementation. 59 new/updated tests (`H1bLcaFilingSummaryTest`, `H1bLcaAdapterTest`, `DolLcaStreamingParserTest`, `DolLcaFileResolverTest`; extended `WorkforceClassificationAdapterTest`, `PublicCompanyControllerTest`). |
| MD-1 | FDA MAUDE Adverse Event Harvester — adds a **second, independent, mandatory-disclosure source** to the existing AI Liability Registry (LT-1/2/3), not a new vertical: no new page, template, or domain vertical. Manufacturers and user facilities must report device-related deaths and serious injuries to FDA's MAUDE database whether or not anyone ever sues, so for the subset of harm involving an **FDA-cleared AI/ML device** this bypasses the litigation dependency the `/liability` disclaimer describes. New `MaudeAiDeviceClearance` domain record + `MaudeAiDeviceClearancePort` (upsert-only allowlist, `saveAll`/`allClearanceNumbers`) + `MaudeHarvestPort` (`harvestRecentDeathInjuryReports()` → ready-to-persist `LiabilityIncident`s); new `HarmType.DEVICE_MALFUNCTION` ("Device Malfunction") used for every MAUDE-sourced proposal, Death and Injury alike. `FdaAiDeviceListScraper` (Jsoup) extracts authorization numbers from FDA's own public AI-Enabled Medical Devices list — verified live 2026-12-19 at 1,647 510(k) entries plus 40 De Novo and 22 PMA links (1,709 total; the De Novo/PMA links use a lower-case `id=` the plan doc's original `ID=` pattern would have missed, so matching is case-insensitive) — into `maude_ai_device_clearance` via `MaudeAiDeviceClearanceAdapter` (never purges an entry missing from a later scrape). PMA supplement numbers (e.g. `P980016S939`) are kept verbatim rather than reduced to the base PMA: MAUDE's `pma_pmn_number` only carries the base number, and live data showed two supplement-scoped listings would otherwise have swept in an entire implantable-defibrillator family (~530 of ~570 matches in an Oct–Dec 2026 probe). `OpenFdaMaudeClient` (injected `RestClient.Builder`) pulls `event_type:(Death OR Injury)` reports for a rolling `date_received` window (`aihealthcare.maude.lookback-days`, default 35) one day at a time — a 35-day window held 50,763 Death/Injury reports across all devices, above openFDA's 25,000 `skip` ceiling — streaming each page to the caller; 100 reports/page unauthenticated, 1,000 with the optional `aihealthcare.maude.api-key` (`MAUDE_API_KEY`, blank by default; openFDA rejects `limit=1000` without a key). `MaudeHarvestAdapter` filters locally by exact `pma_pmn_number` allowlist membership (the confirmed MAUDE↔FDA-list join — set membership, no device-name guessing) and Death/Injury event type, then dedups on `sourceUrl` = the report-number-keyed openFDA query (`https://api.fda.gov/device/event.json?search=report_number:%22…%22`; reachable without a key, never carries the key, unique per report — no new schema column; `accessdata.fda.gov` detail pages 302-block via Akamai and are not used). **Zero LLM cost — deterministic field mapping:** `incidentType=FDA_FLAG`, `status=PENDING_REVIEW`, `defendantType=VENDOR`, `defendant` = manufacturer (top-level `manufacturer_name` is routinely blank on real reports, so `device[0].manufacturer_d_name` is the fallback) through `CompanyAliasResolver.resolveAlias()`, `title` from brand name + Death/Injury, `notes` = provenance header + `mdr_text` excerpt capped at 2,000 chars, `filingDate`/`harmDate` = `date_of_event`. `MaudeAllowlistRefreshScheduler` (monthly) and `MaudeHarvestScheduler` (weekly) report through `PipelineHealthService` (OPS-1); manual "Run Now" at `POST /admin/pipelines/maude/harvest` refreshes the allowlist then harvests. **Scope boundary — do not oversell:** this covers harm reported for FDA-listed AI/ML devices only; a MAUDE report records that a death/injury involving the device was reported, not that the AI function caused it. It does **not** cover general-purpose LLM chatbots (not FDA-cleared, never in MAUDE — the kind of case the registry currently holds), payer-side or other non-FDA-cleared software, and it does **not** close the confidential pre-litigation-settlement gap; copy citing it should say "device harm bypassing litigation," not imply the registry's floor is now a ceiling. See `docs/slice-md1-fda-maude-harvester.md` (incl. Implementation Notes). New tests: `FdaAiDeviceListScraperTest`, `OpenFdaMaudeClientTest`, `MaudeHarvestAdapterTest`, `MaudeAiDeviceClearanceAdapterTest`; extended `AdminPipelineControllerTest`. |
| RAG-1 | Hybrid Article Search — `VectorStoreArticleSearchAdapter.findSimilar()` (backing `ArticleSearchPort`, consumed by member AI Search and newsletter RAG summarization) changed from pgvector-only similarity search to a 3-leg hybrid search merged via Reciprocal Rank Fusion (`RRF_K = 60`). **Motivation:** pure embedding search blurs exact lexical detail (names, codes, IDs) in favor of semantic gist and always returns the closest-K candidates even when nothing in the store is a genuine match — the same gap W7 (Wiki Hybrid Search) had already closed for wiki pages, but article search still had. **Leg 1 (semantic, pre-existing):** `VectorStore.similaritySearch()` with `.similarityThreshold(...)` (already set, see PC-era fix history). **Leg 2 (lexical, new):** `NewsArticleRepository.searchArticleIdsByFullText()` — Postgres native `to_tsvector`/`ts_rank` over title + body, computed on the fly (no stored `tsvector` column — the query's `to_tsvector` expression is recomputed per row every call). **Index note (added 2026-12-20):** the column itself is unindexed, but a GIN index on the exact expression (`idx_news_articles_fulltext`, `data.sql`) lets Postgres use it instead of a sequential scan — justified because `news_articles` grows continuously (harvesters run daily/every 4h, articles are never deleted) rather than being a fixed-size table. **Leg 3 (graph, new):** a company-relationship expansion — if the query names a company from the directory (cheap substring match against `HealthcareAiCompanyPort.findAll()`, same pattern `WorkforceClassificationAdapter` already uses for DOL/LCA corroboration), its 1-hop neighbors in the existing `CompanyRelationship` graph (`CompanyRelationshipPort.findByCompany()`) contribute their `evidenceArticleId` articles as candidates, ranked by relationship confidence — surfacing an article that never mentions the query's terms at all but is relevant because it's about a company connected to the one named. **Index note (added 2026-12-20):** `findByCompany()`'s underlying query (`findBySourceCompanyIgnoreCaseOrTargetCompanyIgnoreCase`) renders as `upper(column) = upper(?)` (confirmed against the actual generated Hibernate SQL — an earlier draft of this note incorrectly assumed `lower(...)`); `CompanyRelationshipEntity` gained plain-column `@Index`es (`idx_company_relationships_source`/`_target`) for completeness, but the query itself is accelerated by the matching `upper(source_company)`/`upper(target_company)` expression indexes in `data.sql` — a plain-column index can't satisfy an `upper(...)` predicate. All three legs run independently; any one failing (vector store unavailable, DB error, company directory unreachable) contributes zero candidates rather than failing the whole search — `findSimilar()` only returns empty when every leg does. Each leg pulls a widened candidate pool (`max(topK * 3, 20)`) before RRF truncates to the caller's requested `topK`, since rank fusion needs more signal than the final result size to re-rank from. `NewsArticleRepository.findByUrl()` added to resolve `evidenceArticleId` when it's a URL rather than an article ID (`RelationshipClassificationAdapter` stores the URL when the article has one, falling back to the article ID only when it doesn't). No `ArticleSearchPort` interface or caller changes — `AiSearchService` and `NewsletterService` both keep calling the same `findSimilar(query, topK)` signature, unaware the implementation is now 3-leg hybrid. 11 new/updated tests in `VectorStoreArticleSearchAdapterTest` (full-text leg empty/throwing/overlapping-with-vector-leg, graph leg empty/throwing/URL-vs-ID evidence resolution/no-company-mentioned/no-relationships-found, result truncation). | 3,660 |
| SEC-2 | IDOR / header-trust hardening — a self-audit against common "vibe-coded app" vulnerability classes (OWASP-style IDOR, mass assignment, client-side-only tier gating) surfaced that 7 REST endpoints across 6 controllers trusted an optional, client-supplied `X-Subscriber-Email` header for tier/identity resolution instead of the authenticated `Principal` — any caller could claim a higher-tier subscriber's email (widening their own access) or omit the header entirely (skipping gating/usage-metering outright, since the header was optional everywhere it appeared). **`SecurityConfig`:** `POST /api/v1/claims/detect`, `/api/v1/deals/detect`, `/api/v1/sentiment/analyze` were reachable by any authenticated user under the generic `/api/**` → `.authenticated()` fallback and could force repeated, costly LLM classification/analysis pipeline runs — now `hasRole("ADMIN")`. **`ArticleController`/`ArticleSearchController`:** archive-depth tier gating (FREE = 7-day window) now resolves from `Principal` via `TierResolver.resolveTier(Principal)`, not the header; `ArticleSearchController` additionally clamps a caller-supplied `publishedFrom` to their tier's archive window server-side (previously the query parameter itself bypassed the gate entirely). **`NewsletterRunController`:** `GET /api/v1/runs/{runId}` returned the full newsletter body (SUBSCRIBER/DEMO/ENTERPRISE-only content) to any authenticated caller regardless of tier — now 403s via `TierResolver.hasFullAccess(Principal)`. **`AiSearchRestController`:** had no tier or credit gating at all (the Thymeleaf `AiSearchController` it mirrors already had both) — a FREE-tier account could loop it for unlimited real multi-model LLM calls at zero metered cost; now FREE/FREE_PENDING is rejected with 403, credit-weighted usage (Deep Research=10, Claude/GPT/Gemini=3, Perplexity=1) is checked against the caller's monthly quota with 429 on exhaustion, and `topK` is tier-capped (20 non-enterprise, 50 enterprise/admin), mirroring the Thymeleaf page exactly. **`CompanyDiscoveryController`:** SUBSCRIBER-only gating resolved from the header — now `Principal`. **`ResearchController`:** the worst of the seven — usage metering was skipped entirely whenever the header was omitted (not just spoofable, actually optional-to-bypass); now every request is metered against the authenticated caller's own monthly quota via `TierResolver`/`UsageTrackingPort`, unconditionally. All six application-layer fixes follow the same pattern already established by prior `TierResolver` work: swap `@RequestHeader(value = "X-Subscriber-Email", required = false) String subscriberEmail` for a `Principal principal` parameter and call the existing `resolveTier(Principal)`/`getName()` overloads — no new domain or port code, `TierResolver.resolveTier(String email)` (the vulnerable header-accepting overload) is left in place only because nothing still calls it after this fix, not because it's still needed. Every fixed endpoint already sat behind `/api/**` → `.authenticated()` in `SecurityConfig`, so `principal` is guaranteed non-null at the point each fix reads it — this was a pure trust-boundary bug (authenticated callers could act as a different identity), not a missing-authentication bug. 13 new/updated test classes across both controller layers; `DealSignalRestControllerTest`'s one `/deals/detect` test needed `@WithMockUser(roles = "ADMIN")` after the `SecurityConfig` change. | 3,660+ |

---

## Package Naming Convention

```
com.wgblackmon.aihealthcare.domain.model
com.wgblackmon.aihealthcare.domain.port.inbound
com.wgblackmon.aihealthcare.domain.port.outbound
com.wgblackmon.aihealthcare.domain.service
com.wgblackmon.aihealthcare.domain.exception
com.wgblackmon.aihealthcare.infrastructure.ai
com.wgblackmon.aihealthcare.infrastructure.config
com.wgblackmon.aihealthcare.infrastructure.delivery
com.wgblackmon.aihealthcare.infrastructure.ingestion
com.wgblackmon.aihealthcare.infrastructure.ingestion.feed
com.wgblackmon.aihealthcare.infrastructure.ingestion.document
com.wgblackmon.aihealthcare.infrastructure.ingestion.huggingface
com.wgblackmon.aihealthcare.infrastructure.ingestion.maude
com.wgblackmon.aihealthcare.infrastructure.ingestion.perplexity
com.wgblackmon.aihealthcare.infrastructure.ingestion.regulatory
com.wgblackmon.aihealthcare.infrastructure.ingestion.web
com.wgblackmon.aihealthcare.infrastructure.persistence
com.wgblackmon.aihealthcare.infrastructure.research
com.wgblackmon.aihealthcare.infrastructure.scheduler
com.wgblackmon.aihealthcare.web.controller
com.wgblackmon.aihealthcare.web.dto
```

---

## AI Integration Pattern

Spring AI `ChatClient` is wrapped by AI adapters, all in `infrastructure.ai`:

| Adapter | Port implemented | Purpose |
|---------|-----------------|---------|
| `AiSummarizationAdapter` | `AiSummarizationPort` | Newsletter section summarization (standard + RAG) + topic summaries |
| `AiEvaluationAdapter` | `AiEvaluationPort` | LLM-as-judge prompt evaluation scoring |
| `AiReportAdapter` | `AiReportPort` | Monthly market intelligence report generation |
| `AnthropicAiSearchAdapter` | `AiSearchPort` | Claude synthesis for AI-enhanced search |
| `OpenAiSearchAdapter` | `AiSearchPort` | GPT synthesis for AI-enhanced search |
| `PerplexityAiSearchAdapter` | `AiSearchPort` | Perplexity Sonar synthesis via RestClient |
| `GeminiAiSearchAdapter` | `AiSearchPort` | Google Gemini synthesis via RestClient |
| `WikiCompilationAdapter` | `KnowledgeCompilationPort` | LLM wiki compilation — articles → pages/contradictions |
| `DealClassificationAdapter` | `DealClassificationPort` | LLM deal classification — batch articles → confirmed DealSignals with extracted fields |
| `ClaimClassifierAdapter` | `ClaimClassifierPort` | LLM claim extraction + contradiction detection — batch articles → `FrontierClaim` records with `ClaimType`/`ClaimVerdict`/`HypeSeverity`/`DeploymentContext`; `parseEvidenceNotes()` extracts structured prefix from LLM output |
| `LiabilityClassificationAdapter` | `LiabilityClassificationPort` | LLM auto-propose `LiabilityIncident` records (PENDING_REVIEW) from harvested LEGAL-tier articles |
| `PayerLitigationClassificationAdapter` | `PayerLitigationClassificationPort` | LLM auto-propose `PayerLitigationEvent` records (PENDING_REVIEW) from harvested LEGAL+INDUSTRY-tier articles — mirrors `LiabilityClassificationAdapter` |
| `WorkforceClassificationAdapter` | `WorkforceClassificationPort` | LLM auto-propose `WorkforceDisplacementEvent` records (PENDING_REVIEW) from harvested COMPETITOR+INDUSTRY+PERPLEXITY-tier articles — mirrors `LiabilityClassificationAdapter` |

Unit tests inject mock ports — no real AI calls outside `@Profile("ai-integration")`.

Prompt templates (`application/src/main/resources/prompts/`):
- `summarize-articles.txt` — standard newsletter summarization
- `summarize-articles-rag.txt` — RAG-augmented summarization
- `evaluate-section.txt` — LLM-as-judge scoring (5 dimensions)
- `generate-introduction.txt` — newsletter intro generation
- `research-plan.txt` — research query decomposition
- `research-synthesis.txt` — research answer synthesis
- `vendor-compare.txt` — vendor assessment (strengths/weaknesses/relevance + Doc Frequency/TF-IDF)
- `topic-summary.txt` — 3-sentence topic summary from article titles
- `ai-search-synthesis.txt` — multi-model AI search synthesis with `[N]` citations
- `wiki-compile.txt` — structured wiki compilation (PAGE/CONTRADICTION/WARNING sections)
- `deal-classification.txt` — batch deal classification (TYPE/AMOUNT/COMPANY/COUNTERPARTY/CONFIDENCE/SUMMARY/ANALYSIS)
- `claim-classifier.txt` — batch claim extraction (COMPANY/TYPE/VERDICT/CLAIM_TEXT/EVIDENCE_NOTES with structured `[SEVERITY:x][CONTEXT:x][TRIGGER:x]` prefix)
- `claim-contradiction.txt` — contradiction detection between new and prior claim sets
- `liability-classify.txt` — LLM auto-propose liability incidents from harvested articles
- `payer-litigation-classify.txt` — LLM auto-propose payer/UM-vendor litigation cases from harvested articles
- `workforce-displacement-classify.txt` — LLM auto-propose workforce displacement events (layoff/offshore/AI-automation) from harvested articles

---

## Article Ingestion Pattern

Multiple harvesters feed into `ArticleStoragePort` → `ArticleStorageAdapter` → `news_articles` table.

```
FeedHarvestScheduler     → RomeFeedHarvester     → RSS feeds (ACADEMIC/REGULATORY/INDUSTRY)
WebMonitoringScheduler   → WebPageHarvester       → Competitor web pages (SHA-256 change detection)
                         → HuggingFaceHarvester   → HuggingFace model API
ResearchHarvestScheduler → PerplexityHarvester    → Perplexity API (COMBINED research mode, daily)
RegulatoryHarvestScheduler → CompositeRegulatoryHarvester → FDA/CMS APIs (510(k), De Novo, Federal Register)
```

All harvested articles share the `NewsArticle` domain record (11 fields). `ArticleStorageAdapter`
deduplicates by URL before persisting. Regulatory events use a separate `RegulatoryEvent` domain
record (13 fields) persisted via `RegulatoryEventAdapter` with dedup by reference number and source URL.

Not every harvester produces articles. Two structured government-data harvesters write straight into
their own domain records instead:

```
H1bLcaHarvestScheduler → H1bLcaHarvestAdapter (H1bLcaHarvestPort) → DOL OFLC LCA .xlsx → h1b_lca_filing_summary
MaudeAllowlistRefreshScheduler → FdaAiDeviceListScraper → FDA AI-Enabled Devices page → MaudeAiDeviceClearancePort
MaudeHarvestScheduler → MaudeHarvestAdapter (MaudeHarvestPort) → openFDA device/event (MAUDE) → LiabilityIncidentPort (PENDING_REVIEW)
```

---

## Research Pipeline

Three research modes selectable via `aihealthcare.research.mode`:

```
LEGACY_GOOGLE    → LegacyGoogleResearchAdapter  → DB articles only
STAGED_RESEARCH  → PerplexityResearchAdapter    → Perplexity API live search
COMBINED         → both adapters merged         → DB + Perplexity, deduped by URL
```

`ResearchOrchestratorService` drives the full pipeline:
1. `ResearchPlanningService` — decomposes query into `RetrievalQuery` list via AI
2. Source retrieval via `SourceRetrievalPort` adapters
3. `CitationAssembler` — deduplicates and ranks `SourceCitation` list
4. `ResearchSynthesisService` — synthesizes `ResearchAnswer` via AI
5. `ResearchRunPort.save()` — persists `ResearchRun` record for the audit trail

`ResearchHarvestScheduler` runs daily, executing the COMBINED pipeline per configured topic
and persisting results so the DB is pre-warmed for subsequent queries.

---

## Thymeleaf UI Pages

| URL | Controller | Template |
|-----|-----------|----------|
| `GET /dashboard` | `DashboardController` | `dashboard.html` — analytics overview |
| `GET /dashboard/articles` | `DashboardController` | `articles.html` — article list |
| `GET /research/compare` | `ResearchCompareController` | `research-compare.html` — side-by-side compare |
| `GET /research/runs` | `ResearchDashboardController` | `research-runs.html` — run history |
| `GET /research/runs/{runId}` | `ResearchDashboardController` | `research-run-detail.html` — run detail |
| `GET /research/vendors` | `VendorCompareController` | `vendor-compare.html` — vendor comparison card grid |
| `GET /dashboard/news` | `DashboardController` | `news-listing.html` — articles grouped by topic |
| `GET /newsletter/runs` | `NewsletterPreviewController` | `newsletter-runs.html` — run list with edit links |
| `GET /newsletter/runs/{runId}/edit` | `NewsletterPreviewController` | `newsletter-edit.html` — TinyMCE WYSIWYG editor |
| `GET /dashboard/search` | `DashboardController` | `search.html` — multi-field article search with filter form |
| `GET /admin` | `AdminController` | `admin.html` — user management + system status (ADMIN only) |
| `GET /research/ai-search` | `AiSearchController` | `ai-search.html` — unified AI search with multi-model synthesis |
| `GET /pricing` | `PricingController` | `pricing.html` — tier comparison with Stripe checkout |
| `GET /login` | `LoginController` | `login.html` — Spring Security login form |
| `GET /wiki` | `WikiController` | `wiki-index.html` — searchable wiki page grid with type filter |
| `GET /wiki/{slug}` | `WikiController` | `wiki-detail.html` — rendered markdown + provenance table + contradictions |
| `GET /wiki/contradictions` | `WikiController` | `wiki-contradictions.html` — reversal watch contradiction feed |
| `GET /dashboard/trends` | `TrendController` | `trends.html` — keyword trend analysis (rising/fading/new) |
| `GET /watchlist` | `WatchlistController` | `watchlist.html` — subscriber watchlist with keyword/company/topic items + matches |
| `GET /dashboard/regulatory` | `RegulatoryController` | `regulatory.html` — FDA/CMS regulatory alerts with filter tabs + tier gating |
| `GET /dashboard/deals` | `DealSignalController` | `deals.html` — deal signals with type filter, tier gating |
| `GET /dashboard/deals/{signalId}` | `DealSignalController` | `deals-detail.html` — cross-referenced deal context (sentiment, framework, regulatory, profile) |
| `GET /directory` | `PublicCompanyController` | `company-directory.html` — public company list with sector filter pills; no login required |
| `GET /directory/{slug}` | `PublicCompanyController` | `company-directory-detail.html` — public company profile with clickable `[N]` citation anchors; JSON-LD SEO |
| `GET /enterprise/data` | `EnterpriseDataConsoleController` | `enterprise-data-console.html` — ENTERPRISE tier console: submit jobs, monitor progress, tail logs, download artifacts |
| `GET /dashboard/market` | `MarketDashboardController` | `market-digest.html` — daily market digest with ranked entries |
| `GET /dashboard/market/history` | `MarketDashboardController` | `market-digest-history.html` — date-range browser |
| `GET /dashboard/market/weekly` | `MarketDashboardController` | `market-digest-weekly.html` — weekly rollup |
| `GET /dashboard/legal` | `LegalTimelineController` | `legal-timeline.html` — unified legal/regulatory timeline |
| `GET /dashboard/clinical-trials` | `ClinicalTrialController` | `clinical-trials.html` — AI clinical trial tracking |
| `GET /dashboard/risk` | `SentimentDashboardController` | `risk-dashboard.html` — company sentiment overview |
| `GET /dashboard/risk/{slug}` | `SentimentDashboardController` | `risk-detail.html` — company sentiment detail |
| `GET /dashboard/frameworks` | `FrameworkDashboardController` | `framework-analysis.html` — radar chart + company cards |
| `GET /dashboard/frameworks/{slug}` | `FrameworkDashboardController` | `framework-detail.html` — 6-dimension breakdown |
| `GET /dashboard/trends/history` | `TrendHistoryController` | `trend-history.html` — multi-line chart + timeline |
| `GET /dashboard/trends/history/{epochMillis}` | `TrendHistoryController` | `trend-history-detail.html` — snapshot detail |
| `GET /legislation` | `StateLawController` | `legislation-index.html` — searchable state law registry |
| `GET /legislation/{id}` | `StateLawController` | `legislation-detail.html` — law detail with sources |
| `GET /liability` | `LiabilityController` | `liability-public.html` — public AI liability incident registry with type/harm/status filter pills + filing-date sort |
| `GET /admin/liability` | `LiabilityTrackerController` | `liability-admin.html` — admin CRUD: add/edit/delete incidents, approve/reject LLM proposals |
| `GET /payer-litigation` | `PayerLitigationPublicController` | `payer-litigation-public.html` — public payer/UM-vendor AI litigation registry with status/defendantType filter pills + filing-date sort |
| `GET /admin/payer-litigation` | `PayerLitigationController` | `payer-litigation-admin.html` — admin CRUD: add/edit/delete cases, approve/reject LLM proposals |
| `GET /admin/sso` | `SsoAdminController` | `sso-providers.html` — SSO IdP list with status badges |
| `GET /admin/sso/new` | `SsoAdminController` | `sso-provider-form.html` — create new IdP configuration |
| `GET /admin/sso/{id}/edit` | `SsoAdminController` | `sso-provider-form.html` — edit IdP configuration |
| `GET /admin/pipelines` | `PipelineManagementController` | `admin-pipelines.html` — manual pipeline triggers |
| `GET /admin/outreach` | `OutreachController` | `outreach.html` — outreach CRM list with datalist combo box add form + live contact preview |
| `GET /admin/outreach/{slug}` | `OutreachController` | `outreach-company.html` — company detail: outreach rows, contacts, inline status/notes editing, Register to Directory form when company not in directory |
| `GET /dashboard/social` | `MarketSocialPostController` | `social-post.html` — combined LinkedIn + Facebook post generator |
| `GET /profile` | `ProfileController` | `profile.html` — subscriber self-service |
| `GET /register` | `RegistrationController` | `register.html` — self-registration for DEMO users |
| `GET /privacy` | `PrivacyController` | `privacy.html` — privacy policy |
| `GET /dashboard/claims` | `ClaimTrackerController` | `claim-tracker.html` — frontier AI claim registry with verdict/company/type/severity/context filters, sortable columns, expandable evidence notes; tier-gated CSV export; ADMIN-only Generate Post + empty-state message |
| `GET /claims/methodology` | `ClaimTrackerController` | `claims-methodology.html` — public methodology page: live verdict/type counts, company count, latest MARKETING_HYPE callout, verdict definitions, trajectory narrative; no login required |
| `GET /dashboard/roi` | `RoiWatchController` | `roi-watch.html` — per-company ROI claim timelines with Chart.js bar chart, verdict distribution bars, escalation badges; tier-gated company limit |
| `GET /dashboard/roi/{company}` | `RoiWatchController` | `roi-company-detail.html` — chronological claim cards with structured ROI fields (metric/value/unit), verdict/severity/context badges |
| `GET /admin/roi-evidence` | `RoiEvidenceAdminController` | `roi-evidence-admin.html` — curated ROI evidence store: source registry, pending-review queue, filterable claims table with approve/reject workflow |
| `GET /workforce-displacement` | `WorkforceDisplacementPublicController` | `workforce-displacement-public.html` — public registry of layoffs/offshoring/AI-automation job cuts with type/status/function filter pills + event-date sort; no login required |
| `GET /admin/workforce-displacement` | `WorkforceDisplacementController` | `workforce-displacement-admin.html` — admin CRUD: add/edit/delete events, approve/reject LLM proposals |

---

## REST API Surface

| Method | Path | Controller |
|--------|------|-----------|
| GET | `/api/v1/articles` | `ArticleController` |
| GET | `/api/v1/articles/search` | `ArticleSearchController` |
| GET/GET | `/api/v1/runs`, `/api/v1/runs/{runId}` | `NewsletterRunController` |
| POST | `/api/v1/newsletter/deliver` | `NewsletterDeliveryController` |
| POST/GET/DELETE | `/api/v1/subscribers` | `SubscriberController` |
| POST/GET/DELETE | `/api/v1/variants`, `/api/v1/variants/{id}` | `PromptVariantController` |
| POST/GET | `/api/v1/evaluations`, `/api/v1/evaluations/{id}` | `PromptEvaluationController` |
| POST | `/api/v1/comparisons` | `PromptEvaluationController` |
| POST/POST/POST/POST/GET | `/monitoring/harvest`, `/monitoring/competitor`, `/monitoring/huggingface`, `/monitoring/summaries`, `/monitoring/hashes` | `WebMonitoringController` |
| GET/GET/PUT | `/api/v1/search-prompts`, `/api/v1/search-prompts/{engine}` | `SearchPromptController` |
| POST | `/api/v1/documents/ingest` | `DocumentIngestionController` |
| GET | `/api/v1/analytics/ingestion`, `/api/v1/analytics/runs`, `/api/v1/analytics/evaluations` | `AnalyticsController` |
| POST | `/api/v1/research` | `ResearchController` |
| GET/GET | `/api/v1/research/runs`, `/api/v1/research/runs/{runId}` | `ResearchRunController` |
| GET | `/api/v1/search/ai` | `AiSearchRestController` |
| POST | `/api/v1/stripe/checkout` | `StripeCheckoutController` |
| POST | `/api/v1/stripe/webhook` | `StripeWebhookController` |
| POST | `/api/v1/companies/discover` | `CompanyDiscoveryController` |
| POST | `/monitoring/wiki/compile` | `WikiCompilationController` |
| GET/POST | `/api/v1/trends/latest`, `/api/v1/trends/detect` | `TrendRestController` |
| GET/GET/POST | `/api/v1/deals`, `/api/v1/deals/{signalId}`, `/api/v1/deals/detect` | `DealSignalRestController` |
| POST/GET/GET/POST/GET/GET/GET/GET | `/api/v1/enterprise/data/jobs`, `/api/v1/enterprise/data/jobs/{jobId}`, `/api/v1/enterprise/data/jobs`, `/api/v1/enterprise/data/jobs/{jobId}/cancel`, `/api/v1/enterprise/data/feeds`, `/api/v1/enterprise/data/feeds/{feedId}/prompts`, `/api/v1/enterprise/data/jobs/{jobId}/log`, `/api/v1/enterprise/data/jobs/{jobId}/artifact` | `EnterpriseDataRestController` |
| POST/GET/GET/PUT/DELETE | `/api/v1/enterprise/connections`, `/api/v1/enterprise/connections/{id}`, `/api/v1/enterprise/connections`, `/api/v1/enterprise/connections/{id}`, `/api/v1/enterprise/connections/{id}` | `EnterpriseConnectionRestController` |
| POST/GET/PUT/DELETE/POST/GET | `/api/v1/enterprise/data/schedules`, `/api/v1/enterprise/data/schedules`, `/api/v1/enterprise/data/schedules/{scheduleId}`, `/api/v1/enterprise/data/schedules/{scheduleId}`, `/api/v1/enterprise/data/schedules/{scheduleId}/run`, `/api/v1/enterprise/data/schedules/preview` | `EnterpriseScheduleRestController` |
| GET | `/d/{token}` | `SignedDownloadController` — HMAC-SHA256 signed artifact download (no login required) |
| GET/GET/PUT/DELETE | `/api/v1/sso/providers`, `/api/v1/sso/providers/{id}` | `SsoRestController` |
| GET/GET/GET/GET | `/api/market-digest/latest`, `/api/market-digest/{date}`, `/api/market-digest`, `/api/market-digest/weekly-rollup` | `MarketDigestController` |
| GET/GET/GET | `/api/market-digest/regulatory-tracker`, `/api/market-digest/funding`, `/api/market-digest/deal-terms/{headline}` | `RegulatoryTrackerController`, `PrivateFundingController`, `DealTermsController` |
| GET/GET/GET/POST | `/api/v1/legislation/state-laws`, `/api/v1/legislation/state-laws/{id}`, `/api/v1/legislation/state-laws/upcoming`, `/api/v1/legislation/refresh` | `StateLawRestController` |
| GET/GET/POST | `/api/v1/sentiment`, `/api/v1/sentiment/{slug}`, `/api/v1/sentiment/analyze` | `SentimentRestController` |
| GET/GET/POST | `/api/v1/frameworks`, `/api/v1/frameworks/{slug}`, `/api/v1/frameworks/analyze` | `FrameworkRestController` |
| GET/POST/POST/POST/POST/POST/POST | `/admin/outreach/contacts-json`, `/admin/outreach/add`, `/admin/outreach/{id}/status`, `/admin/outreach/{id}/notes`, `/admin/outreach/{id}/delete`, `/admin/outreach/{slug}/contacts/add`, `/admin/outreach/{slug}/register-company` | `OutreachController` |
| GET/GET/GET/POST | `/api/v1/claims`, `/api/v1/claims/{claimId}`, `/api/v1/claims/export` (CSV), `/api/v1/claims/detect` | `ClaimTrackerRestController` |

---

## Persistence Schema

| Table | Entity | Notes |
|-------|--------|-------|
| `topics` | `TopicEntity` | Seeded via `data.sql` |
| `news_articles` | `NewsArticleEntity` | url VARCHAR(2048), bodyText TEXT; deduped by URL |
| `newsletter_runs` | `NewsletterRunEntity` | htmlContent + plainTextContent as CLOB |
| `subscribers` | `SubscriberEntity` | email unique, active flag |
| `prompt_variants` | `PromptVariantEntity` | name, template, active |
| `evaluation_results` | `EvaluationResultEntity` | articleIds pipe-delimited |
| `comparison_results` | `ComparisonResultEntity` | variantA vs variantB |
| `page_content_hashes` | `PageContentHashEntity` | SHA-256 change detection for web pages |
| `search_prompts` | `SearchPromptEntity` | engine, templateText, active |
| `research_runs` | `ResearchRunEntity` | runId, query, mode, citationCount, researchedAt |
| `topic_summaries` | `TopicSummaryEntity` | topic PK, summaryText TEXT, generatedAt; upsert by topic |
| `wiki_pages` | `WikiPageEntity` | slug PK (natural key), pageType, tags/relatedSlugs pipe-delimited, lastEmbeddedRevision (W7) |
| `wiki_source_refs` | `WikiSourceRefEntity` | pageSlug FK, articleId, provenance link |
| `wiki_contradictions` | `WikiContradictionEntity` | pageSlug, prior/new claims, pipe-delimited sourceIds |
| `wiki_page_revisions` | `WikiPageRevisionEntity` | pageSlug, revision, contentMarkdown CLOB |
| `compilation_reports` | `CompilationReportEntity` | run timestamps, articlesProcessed, pipe-delimited slugs |
| `trend_snapshots` | `TrendSnapshotEntity` | generatedAt, windowDays, JSON-serialized rising/fading/new signals |
| `watchlist_items` | `WatchlistItemEntity` | itemId PK, userEmail, itemType, value, label, createdAt |
| `watchlist_matches` | `WatchlistMatchEntity` | matchId PK, itemId FK, articleId, matchedOn, snippet TEXT |
| `regulatory_events` | `RegulatoryEventEntity` | eventId PK, eventType, regulatoryBody, referenceNumber, applicantName, deviceName, aiHealthcareKeywords TEXT (pipe-delimited) |
| `enterprise_data_jobs` | `DataJobEntity` | jobId UUID PK, ownerEmail, feedId, format, status, rowCount, byteSize, contentSha256, artifactPath, logPath, heartbeatAt, expiresAt |
| `enterprise_data_audit` | `DataAccessAuditEntity` | id BIGSERIAL PK, occurredAt, ownerEmail, jobId, action, outcome, detail |
| `enterprise_canned_prompts` | `CannedPromptEntity` | promptId UUID PK, feedId, label, description, templateText, sortOrder |
| `enterprise_remote_connections` | `RemoteConnectionEntity` | connectionId UUID PK, ownerEmail, label, kind, baseUrl, authType, headerName, secretRef, active |
| `enterprise_push_schedules` | `DataPushScheduleEntity` | scheduleId UUID PK, ownerEmail, label, feedId, promptId, promptText, parameters TEXT, format, cronExpression, zoneId, recipients TEXT (pipe-delimited), active, nextRunAt, lastRunAt, lastStatus, lastJobId, consecutiveFailures, createdAt, updatedAt |
| `sso_identity_providers` | `SsoIdentityProviderEntity` | registrationId VARCHAR PK, entityId, ssoUrl, certificate TEXT, emailAttribute, active |
| `sso_provisioning_events` | `SsoProvisioningEventEntity` | eventId UUID PK, registrationId FK, email, action, occurredAt |
| `market_digest` | `MarketDigestEntity` | digestId BIGSERIAL PK, digestDate DATE UNIQUE, generatedAt |
| `market_digest_entry` | `MarketDigestEntryEntity` | id BIGSERIAL PK, digest FK, headline, category, factClassification, marketImpactRank |
| `market_digest_impact_assessment` | `MarketDigestImpactAssessmentEntity` | id BIGSERIAL PK, entry FK, dimension, direction, rationale |
| `market_digest_affected_company` | `MarketDigestAffectedCompanyEntity` | id BIGSERIAL PK, entry FK, companyName, tickerSymbol, peerGroup |
| `guidance_history` | `GuidanceHistoryEntity` | ticker + metric composite, prior/new guidance ranges |
| `regulatory_trackers` | `RegulatoryTrackerEntity` | jurisdiction, stage, docketId, commentDeadline |
| `private_funding_rounds` | `PrivateFundingRoundEntity` | companyName, roundStage, amountUsd, leadInvestors |
| `analyst_rating_changes` | `AnalystRatingChangeEntity` | firm, ticker, previous/new rating and price target |
| `deal_terms` | `DealTermsEntity` | headline FK, upfrontCashUsd, milestonePayments, equityStake |
| `ticker_watchlist` | `TickerWatchlistEntity` | subscriberEmail + ticker composite |
| `corporate_action_confirmations` | `CorporateActionConfirmationEntity` | ticker, actionType, exDate, amount |
| `price_reaction_snapshots` | `PriceReactionSnapshotEntity` | entryId FK, horizon, priceAtEvent, priceAtHorizon |
| `state_laws` | `StateLawEntity` | id VARCHAR PK (slug), stateCode, billNumber, status, categories |
| `state_law_sources` | `StateLawSourceEntity` | lawId FK, sourceType, url, lastFetchedAt, contentHash |
| `law_change_events` | `LawChangeEventEntity` | lawId FK, changeType, detail, reviewed |
| `new_bill_candidates` | `NewBillCandidateEntity` | stateCode, billNumber, confidence, reviewed, promotedLawId |
| `company_sentiments` | `CompanySentimentEntity` | companySlug PK, overallScore, JSON-serialized article sentiments |
| `framework_analyses` | `FrameworkAnalysisEntity` | companySlug PK, JSON-serialized dimensions/strengths/weaknesses |
| `deal_signals` | `DealSignalEntity` | signalId PK, signalType, companyName, dealAmount, counterpartyName, llmAnalysis |
| `company_outreach` | `CompanyOutreachEntity` | id BIGSERIAL PK, slug, purpose, status, contactedAt, notes, unique(slug, purpose) |
| `company_contacts` | `CompanyContactEntity` | id BIGSERIAL PK, slug FK (company slug), fullName, jobTitle, email, linkedinUrl, source, status, notes |
| `llm_call_usage` | `LlmCallUsageEntity` | id BIGSERIAL PK, pipelineId, model, promptTokens, outputTokens, totalTokens, occurredAt |
| `frontier_claims` | `FrontierClaimEntity` | claimId VARCHAR PK, company, claimText TEXT, claimDate, sourceUrl, sourceTitle, claimType, verdict, evidenceNotes TEXT, hype_severity (nullable), triggering_phrase TEXT (nullable), deployment_context (nullable), articleId, detectedAt, lastReviewedAt; deduped by company+text hash |
| `roi_source` | `RoiSourceEntity` | id VARCHAR PK, name, url, sourceType, reliabilityTier INT (1-5), cadence, expectedPublishMonth, lastCheckedAt, lastSeenVersion |
| `roi_claim` | `RoiClaimEntity` | claimId VARCHAR PK, sourceId FK, statement TEXT, metric, value DECIMAL(20,6), unit, measurementType, segment, useCase, sampleSize, period, selfReported, confidence, evidenceType (nullable), ci95Lower DECIMAL(20,6), ci95Upper DECIMAL(20,6), pValue DECIMAL(10,6), reviewStatus, createdAt, updatedAt |
| `payer_litigation_events` | `PayerLitigationEventEntity` | case_id VARCHAR PK, caseCaption, court, filingDate, caseNumber, plaintiff, defendant, defendant_type (nullable), aiSystemName, allegedErrorRate, claimsAtIssue, caseStatus, sourceUrl, sourceTitle, notes TEXT, articleId, createdAt, updatedAt; deduped by sourceUrl |
| `workforce_displacement_events` | `WorkforceDisplacementEntity` | event_id VARCHAR PK, eventType, status, title, company, headcountAffected (nullable INT), functionAffected (nullable), destinationCountry (nullable), vendorInvolved (nullable), eventDate (nullable), sourceUrl, notes TEXT, createdAt, updatedAt |
| `h1b_lca_filing_summary` | `H1bLcaFilingSummaryEntity` | summary_id VARCHAR PK, employerNameNormalized, employerNameRaw, fiscalYear, fiscalQuarter, socCode, socTitle (nullable), certifiedFilingCount, totalWorkerPositions, secondaryEntityFilingCount, sourceFileVersion, ingestedAt; upserted by (employerNameNormalized, fiscalYear, fiscalQuarter, socCode) |
| `h1b_lca_ingested_files` | `H1bLcaIngestedFileEntity` | source_file_version VARCHAR PK, contentHash (SHA-256), ingestedAt; change-detection ledger so an unchanged quarterly DOL file is never re-parsed |
| `maude_ai_device_clearance` | `MaudeAiDeviceClearanceEntity` | clearance_number VARCHAR(30) PK (K/DEN/P number, PMA supplement suffix kept verbatim), deviceName (nullable), lastSeenOnFdaList; MD-1 allowlist scraped from FDA's AI-Enabled Medical Devices page; upsert-only, never purged |

---

## Scheduler Summary

All cron expressions are externalized to `application.yml` — no hardcoded schedules.

| Scheduler | Trigger (UTC) | Config key | Action |
|-----------|---------------|------------|--------|
| `FeedHarvestScheduler` | 04:00 daily (ACAD/REG) + every 4h (INDUSTRY) | `aihealthcare.harvest.daily-cron`, `industry-rate-ms` | RSS harvest → DB → topic summary generation → wiki compilation |
| `ResearchHarvestScheduler` | 04:00 daily, as a step of the pipeline cascade | `aihealthcare.research.harvest.cron` (`-`, disabled) | COMBINED pipeline → ResearchRun records; throws when every topic fails so the cascade records FAILED |
| `WebMonitoringScheduler` | 05:00 daily (competitors) + 05:30 (HuggingFace) | `aihealthcare.harvest.competitor-cron`, `huggingface-cron` | Web scrape + HF discovery → DB |
| `EmbeddingScheduler` | 07:00 daily | `aihealthcare.embedding.schedule` | Embed all articles into vector store |
| `WikiEmbeddingScheduler` | 08:15 daily | `aihealthcare.wiki.embedding-cron` | Embed wiki pages needing (re-)embedding into shared vector store (`type=wiki_page`) |
| `NewsletterGenerationScheduler` | 00:00 daily (midnight) | `aihealthcare.newsletter.schedule` | Ingest → generate DRAFT (no auto-send) |
| `TrendDetectionScheduler` | Sunday 08:00 | `aihealthcare.trends.schedule` | Keyword frequency analysis → TrendSnapshot |
| `RegulatoryHarvestScheduler` | 04:30 daily | `aihealthcare.regulatory.schedule` | FDA/CMS harvest → dedup → save → watchlist match |
| `EnterpriseDataJobReaper` | Every 5 min | `aihealthcare.enterprise.data.reaper-cron` | Mark stale RUNNING jobs as FAILED/ORPHANED |
| `EnterpriseDataRetentionScheduler` | 03:15 daily | `aihealthcare.enterprise.data.retention-cron` | Delete expired artifacts + logs, mark jobs EXPIRED |
| `EnterpriseDataPushScheduler` | Every 1 min | `aihealthcare.enterprise.data.push.sweep-cron` | DB sweeper: query due schedules, atomic claim via conditional UPDATE on `next_run_at`, execute job + email delivery |
| `MarketAnalysisScheduler` | 12:00 daily (noon) | `aihealthcare.market-analysis.schedule` | Perplexity news research → Claude classification → Alpaca data → digest |
| `MarketAnalysisScheduler` (price) | Hourly | `aihealthcare.market-analysis.price-reaction-cron` | Multi-horizon price-reaction scoring |
| `LegislationMonitorScheduler` | Monday 10:30 + 11:00 | `aihealthcare.legislation.source-check-schedule`, `discovery-schedule` | Source freshness check + Perplexity bill discovery |
| `DealSignalScheduler` | Every 6 hours | `aihealthcare.deals.detection-cron` | Standalone deal signal detection scan |
| `PayerLitigationClassificationScheduler` | 06:50 daily | `aihealthcare.payer-litigation.classification-cron` | Scan LEGAL+INDUSTRY tier articles → LLM-propose `PayerLitigationEvent` records (PENDING_REVIEW) |
| `WorkforceDisplacementClassificationScheduler` | 06:55 daily | `aihealthcare.workforce-displacement.classification-cron` | Scan COMPETITOR+INDUSTRY+PERPLEXITY tier articles → LLM-propose `WorkforceDisplacementEvent` records (PENDING_REVIEW) |
| `H1bLcaHarvestScheduler` | Monthly, 1st @ 07:00 UTC | `aihealthcare.h1b-lca.schedule` | Resolve current fiscal quarter's DOL LCA file → skip if unchanged (SHA-256 gate) → stream-parse/filter/aggregate → persist `h1b_lca_filing_summary` |
| `MaudeAllowlistRefreshScheduler` | Monthly, 1st @ 06:15 UTC | `aihealthcare.maude.allowlist-refresh-cron` | Scrape FDA's AI-Enabled Medical Devices page → upsert clearance numbers into `maude_ai_device_clearance` (never deletes) |
| `MaudeHarvestScheduler` | Weekly, Wed @ 07:30 UTC | `aihealthcare.maude.harvest-cron` | openFDA MAUDE Death/Injury reports, last `aihealthcare.maude.lookback-days` (35) by `date_received` → exact `pma_pmn_number` allowlist filter → skip already-proposed `sourceUrl` → save `PENDING_REVIEW` `LiabilityIncident` rows; no LLM |

### Failure alerting (OPS-1)

Every scheduled job's failure reaches the admin by email through `AdminNotificationPort.notifyPipelineFailure(alertKey, summary, detail, error)`:

| Source | Alert key | Covers |
|--------|-----------|--------|
| `PipelineHealthService.recordFailure` / `recordRun` (FAILED) | `pipeline:<id>` | Jobs that track their runs; the 12 previously silent jobs were moved onto `recordSuccess`/`recordFailure` (they keep their catch-and-continue behaviour) |
| `StartupPipelineOrchestrator.runStep` | `pipeline:<id>` | Failed cascade steps |
| `ScheduledJobErrorHandler` (on Boot's `ThreadPoolTaskScheduler` via `ThreadPoolTaskSchedulerCustomizer` in `AppConfig`) | `scheduled:Class.method` | Any exception escaping a `@Scheduled` method; never rethrows, so the repeating task survives |
| `TokenUsageLoggingAdvisor` | `anthropic-account`, `llm-call:<pipeline>` | Anthropic usage-limit/credit/auth errors; any LLM failure inside a tagged pipeline |

`AdminNotificationAdapter` throttles one email per key per 24h (in memory) and sends a multipart email: red ERROR box (exception, root cause) first, then details, stack trace, and recent log lines from the failing thread. Log lines come from `infrastructure.logging.RecentLogBuffer`, a Logback appender registered in `logback-spring.xml` (root + enterprise logger) that keeps the last 3,000 INFO+ lines in memory.

---

## OpenAPI → Code Flow
1. Edit `api/src/main/resources/openapi.yaml`
2. Run `mvn generate-sources -pl api`
3. Generated interfaces land in `api/target/generated-sources/`
4. `web` controllers implement the generated delegate interfaces
5. Never edit generated files by hand

---

## Testing Pyramid

| Layer | Test type | AI calls? | Profile needed |
|-------|-----------|-----------|----------------|
| domain | Pure unit | No | none |
| domain service | Unit + mock ports | No (mock) | none |
| web | MockMvc slice (`@WebMvcTest`) | No (mock) | none |
| infrastructure/persistence | `@DataJpaTest` | No | none |
| infrastructure/ai | Smoke test | Yes | `ai-integration` |

**3,660+ tests** across 368 test classes — all pass with `mvn test` (no live AI or network calls). (Exact post-SEC-2 total not re-verified via a full suite run per the project's selective-testing convention — the 13 affected test classes were confirmed green via `mvn test -Dtest=...`.)

---

## LLM Wiki Layer

The wiki is a persistent, LLM-compiled knowledge base providing longitudinal context
to the newsletter.  Three ownership layers:

```
Immutable sources (NewsArticle)
        ↓ read-only
LLM-owned wiki (WikiPage, Contradiction, CompilationReport)
        ↓ query
Newsletter drafting (WikiQueryPort)
```

- **Compilation:** `KnowledgeCompilationPort.compileNewSources()` reads new articles,
  creates/updates wiki pages, detects contradictions, returns a `CompilationReport`.
  Raw sources are never mutated.
- **Query:** `WikiQueryPort` decouples consumers from compilation — semantic search
  via `findRelevantPages()`, direct lookup via `getPage()`, and contradiction feed
  via `recentContradictions()`.
- **Provenance:** Every wiki claim traces to `SourceRef` records linking back to
  `NewsArticle.articleId()`.

Domain records (`domain.model`): `WikiPageType`, `SourceRef`, `WikiPage`, `Contradiction`, `CompilationReport`.
Ports (`domain.port.outbound`): `KnowledgeCompilationPort`, `WikiQueryPort`.

Adapter implementations completed in Slice W2.

---

## Deployment Shape

**Phase 1 (current plan):** Always-on Spring Boot app on a single small AWS instance
(EC2 or Lightsail).  The nightly pipeline is triggered internally by Spring `@Scheduled`
cron, which requires the JVM to be running at trigger time.  Chosen for operational
simplicity (one moving part, no AWS orchestration to learn) and because the planned
public wiki view (Slice W5) needs an always-on web app anyway.

**Phase 2 (optional later migration):** External trigger via Amazon EventBridge
Scheduler launching a run-and-exit ECS Fargate task (`ApplicationRunner` behind a
`batch` profile, exits after pipeline completes) to cut idle compute cost.  The
migration touches only the trigger mechanism, never the pipeline ports, so it can
be deferred safely.

**Note:** Postgres/pgvector (RDS) runs 24/7 in either shape and will dominate early
hosting cost, not the app.

**Hardening (ED-1):** The systemd unit enforces `ProtectSystem=strict` (read-only root),
`NoNewPrivileges`, `IPAddressDeny` blocking IMDS and private subnets, and `MemoryMax=3G`.
IMDSv2 is required on the instance (`--http-tokens required`). Enterprise data artifacts
live under `/var/lib/aihealthcare/data-exports` with a 14-day retention sweeper.
