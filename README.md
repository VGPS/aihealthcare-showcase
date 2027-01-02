# AIHealthcare

**Version 1.2.0** · **Live at: https://app.bigskylabs.ai**

An automated AI-powered newsletter, research, and competitive intelligence platform that discovers, summarizes, and delivers the latest artificial intelligence in healthcare news — built with Spring Boot and Spring AI.

---

## What's New in v1.2 — MCP Server + A2A Agent Integration

> **Delineation from v1.1:** v1.2 introduces an HTTP/SSE MCP server that makes AIHealthcare's
> intelligence data queryable by any external AI agent — including the ArchitectureExploration
> prior-authorization agent (v2.0.0), which now calls AIHealthcare for live legislation,
> regulatory events, wiki, and market digest data as part of every coverage determination.
> Prior versions had no agent-queryable API surface.

### New capabilities shipped in v1.2

| Capability | Detail |
|------------|--------|
| **MCP Server (6 tools)** | HTTP/SSE MCP server at `GET /mcp/sse` / `POST /mcp/messages` exposes `search_legislation`, `search_companies`, `search_wiki`, `get_market_digest`, `get_regulatory_events`, and `get_ai_trends` as read-only tools consumable by any MCP-compatible agent or IDE. Runs outside DispatcherServlet via `ServletRegistrationBean` — no authentication required, no session needed. See `AiHealthcareMcpToolHandlers` and `McpServerConfig`. |
| **A2A bridge target** | ArchitectureExploration v2.0.0's prior-auth agent (`PriorAuthService`) connects to this server at startup via `SpringMcpToolSource.connectSse("http://localhost:8080/mcp/sse")`. The agent calls `search_legislation` with the patient's state code to check for applicable mandates, `get_regulatory_events` for recent FDA bariatric device actions, and `search_wiki` for clinical background. This is the first external agent integration with the AIHealthcare platform. |
| **Wiki hybrid search (W7)** | `WikiQueryAdapter.findRelevantPages()` now merges keyword/LIKE hits (guaranteed inclusion) with a pgvector semantic-similarity leg (`type=wiki_page` filter) for non-blank queries, filling remaining slots up to `maxResults`. Blank-query "return everything" path (used by `WikiLintScheduler` and `FeedHarvestScheduler`) is unchanged. `WikiEmbeddingScheduler` embeds wiki pages into the shared `PgVectorStore` table (08:15 UTC daily, 15 min after wiki lint). |
| **LLM call usage tracking (PC-2)** | `CallAdvisor` + `ChatClientCustomizer` captures every Anthropic API call's token counts (prompt + output + total), tagged by pipeline via a `ThreadLocal`. Admin dashboard shows 7-day cost by pipeline and by model. Stored in `llm_call_usage` table. |
| **Spring AI 1.0.0 → 1.1.6 (PC-1)** | Upgraded Spring AI BOM from 1.0.0 to 1.1.6 — groundwork for Anthropic prompt caching (not yet activated; current prompt templates are below the 4,096-token cache-eligibility minimum). No adapter changes required. |
| **MCP branch-coverage tests (+3)** | `AiHealthcareMcpToolHandlersTest` expanded from 13 to 16 tests: `searchLegislation_withCategory_callsGetByCategory`, `getMarketDigest_withDate_callsFindByDate`, `getRegulatoryEvents_withEventType_callsGetByEventType` — covering the exact routing paths the ArchitectureExploration agent exercises. |

### Version compatibility

| Component | Version |
|-----------|---------|
| AIHealthcare | **1.2.0** |
| ArchitectureExploration (A2A client) | **2.0.0** |
| Spring Boot | 3.4.5 |
| Spring AI | 1.1.6 |
| Java | 21 |

---

## Features

| Feature | Description |
|---------|-------------|
| **Multi-Source Article Harvesting** | Automated ingestion from 57+ RSS feeds, web scrapers, and APIs across academic, regulatory, and industry tiers |
| **AI Newsletter Generation** | Daily automated newsletter drafts with topic-grouped sections, attributed sources, and TinyMCE WYSIWYG editing |
| **Multi-Model AI Search** | Fan-out synthesis across Claude, GPT, Perplexity Sonar, Perplexity Deep Research, and Gemini with numbered citation references; credit-weighted model selection (Deep Research = 10 credits, Claude / GPT / Gemini = 3 credits, standard Perplexity = 1 credit) with tier-based topK caps (SUBSCRIBER = 20, ENTERPRISE = 50); Deep Research checkbox labeled ~30–60 s with violet badge; anonymous visitors see a teaser gate (locked card + free trial CTA) instead of a login redirect — enables shared links in social posts |
| **Staged Research Pipeline** | AI-planned query decomposition, multi-source retrieval, citation assembly, and synthesized research answers |
| **LLM-Compiled Knowledge Wiki** | AI synthesizes harvested articles into a persistent, searchable wiki with revision history and cross-references; the public search box matches every word typed (title, tags, page text); the hybrid keyword + semantic leg (W7) serves the MCP `search_wiki` tool, not the page; only pages judged GROUNDED against their sources are published (2026-12-27: 450 minor-expansion pages quarantined) — public nav link for discovery/SEO; detail pages, Reversal Watch, Digest, and Ask are tier-gated (SUBSCRIBER/DEMO/ENTERPRISE/ADMIN get full access, FREE sees teaser + upgrade prompt) |
| **Source Provenance Tracking** | Every wiki claim links to its original PubMed, FDA, or industry source for verifiable trust |
| **Contradiction Detection** | Automatically flags when new evidence contradicts prior wiki claims — a "Reversal Watch" for healthcare AI |
| **Copyright-Safe Content Retention** | Sentence-boundary excerpt truncation (500 chars COMPETITOR, 2,000 chars RSS/enriched), robots.txt compliance gate with 24h cache + domain denylist — all articles retained permanently as repository of record |
| **Regulatory Alert System** | Automated FDA 510(k)/De Novo clearance and CMS rule harvesting from openFDA and Federal Register APIs |
| **Sentiment & Risk Scoring** | LLM-powered per-article sentiment classification aggregated into company-level risk scores with confidence metrics |
| **Framework Competitive Analysis** | Config-driven 6-dimension competitive scoring (clinical validation, regulatory, market adoption, tech depth, data assets, partnerships) |
| **Market Analysis Digest** | Daily AI-powered market digest pipeline — Perplexity news research, Claude impact classification, Alpaca market data enrichment, fact/speculation separation, qualifying-bar filtering, 7-day embedding dedup, post-save extraction of regulatory trackers (jurisdiction/stage inference + docket regex), private funding rounds (round-stage inference), and deal terms (keyword-based amount extraction), with per-subscriber ticker watchlist notification filtering and a dedicated Market Enrichment page with tabbed view of all extracted regulatory trackers, funding rounds, and deal terms — titles and company names link out to source articles |
| **Deal Signal Detection** | LLM-enhanced deal classification extracting deal type, amount, counterparty, and confidence from article text |
| **Deal Context Enrichment** | Cross-references deals against sentiment, framework, regulatory, and company profile data for 360-degree context |
| **Public Company Directory** | No-login-required directory ranked by live signal scoring (article velocity + deal bonus − sentiment penalty) with sort tabs (Trending / Recently Funded / Watch List), sector filter pills, signal badges (🔥/💰/⚠) per card, CSV export, JSON-LD Organization schema for SEO, and a minimal public nav (Sign In / Pricing / About only — hides all member-only pages from unauthenticated visitors); **company detail pages** surface a Signal Intelligence Panel (market sentiment badge, score bar, article count, risk summary) sourced from the LLM-analyzed `company_sentiments` table — no login required, no API calls |
| **Company Intelligence Profiles** | Persistent company pages with real article linking, event timelines, trend indicators, and homepage links |
| **Company Relationships** | Visual relationship mapping between companies showing partnerships, acquisitions, and competitive dynamics; force-directed graph with type-colored edges (blue=partnership, red=acquisition, green=investment, orange=competitor), amber hover highlight, sidebar-on-click detail panel |
| **Custom Watchlists** | Subscriber-defined keyword, company, and topic watchlists with automated matching against new articles and regulatory events |
| **Trend Detection** | Weekly keyword frequency analysis across 30/90/180-day windows identifying rising, fading, and new healthcare AI trends |
| **Trend History Archive** | Multi-line chart visualization of keyword trend momentum over time with clickable snapshot detail pages |
| **Health-AI Legislation Registry** | Searchable registry of 58 U.S. state and federal laws (43 state + 15 federal) regulating AI in healthcare, covering enacted statutes, executive orders, and agency rules (FDA/CMS/ONC/HHS), seeded from researched JSON dataset with source provenance links, filterable by jurisdiction/category/status, collapsible usage guide, CSV/Text export, public index page for SEO, weekly source-freshness monitoring with SHA-256 change detection and admin change-review dashboard |
| **AI Healthcare Liability Registry** | Structured public registry of AI healthcare lawsuits, FDA flags, wrongful-death cases, and regulatory sanctions — `IncidentType`/`HarmType`/`IncidentStatus` domain enums, JPA persistence, admin CRUD with pending-review queue, LLM classifier auto-proposes incidents from harvested articles, filing-date sort, type/harm/status filter pills, public search at `/liability` |
| **Legal Timeline** | Unified timeline view merging legal articles, policy events, and regulatory actions into a single chronological feed |
| **Clinical Trial Monitoring** | Tracking AI-related clinical trials with status, phase, and company linkage |
| **PubMed Historical Backfill** | E-utilities API integration retrieves years of academic articles to build longitudinal knowledge depth |
| **Prompt Evaluation Framework** | LLM-as-judge scoring across 5 quality dimensions with A/B variant comparison for prompt optimization |
| **Vendor Competitive Analysis** | AI-driven strengths/weaknesses assessment with Doc Frequency and TF-IDF relevance scoring |
| **Company Discovery Pipeline** | Scrapes YC and startup directories, classifies by healthcare AI subcategory, deduplicates, and renders reports; weekly scheduler also runs discovery from FDA 510(k)/De Novo/PMA manufacturer names (scraped into the MD-1 MAUDE allowlist) and from Crunchbase News funding-roundup headlines (`VC_FUNDING` feed tier), both funneled through the same dedup → extract → cross-validate → persist pipeline as the primary Perplexity discovery run |
| **Vector Semantic Search** | PGVector-powered similarity search across the full article archive for contextual retrieval |
| **RAG-Enhanced Summarization** | Retrieval-augmented generation enriches newsletter sections with relevant archived context |
| **Webhook Notifications** | Configurable webhook channels (Slack, Teams, custom) for pipeline events, deal signals, and regulatory alerts |
| **Failure Email Alerts** | Every scheduled job emails the admin when it fails — red ERROR box with the exception and root cause, stack trace, and the failing job's recent log lines; also alerts on Anthropic account blocks (usage limit, credit, auth) and any LLM call failure inside a pipeline; throttled to one email per failure type per 24h |
| **Analyst Notes** | Per-entity note-taking system for analysts to annotate companies, deals, and trends with private observations |
| **Data Export** | CSV and structured export of articles, companies, trends, and deal signals for external analysis |
| **Enterprise Data Access** | Async job-based data export for ENTERPRISE-tier customers — submit jobs via console or REST, LLM query planning, confined file I/O, remote HTTPS connector with IP-pinned security, job reaper + 14-day retention sweeper, full audit trail, systemd-hardened deployment; scheduled push delivery with per-customer cron schedules, DB-sweeper scheduler with atomic claim semantics, email attachment with size-aware signed-link fallback, and auto-deactivation after consecutive failures |
| **Self-Maintaining Pipeline Orchestrator** | Sequences all 11 post-harvest pipelines with try-catch isolation per step — no single failure breaks the chain; all 25+ admin pipeline triggers are async (202 Accepted) via PipelineAsyncRunner to eliminate gateway timeouts |
| **Subscription Tier Gating** | 5-tier access model (DEMO/FREE_PENDING/FREE/SUBSCRIBER/ENTERPRISE) with Stripe Billing, credit-weighted AI Search throttling (100 credits/month SUBSCRIBER, 2,000 credits/month ENTERPRISE), usage metering, and feature-level gating |
| **SAML2 Enterprise SSO** | Multi-tenant SAML2 Service Provider with per-customer IdP registry, JIT user provisioning, admin CRUD UI, and dual auth (form login + SAML coexist) |
| **Role-Based Access Control** | Spring Security with ADMIN/USER roles, session-based auth, and per-page authorization |
| **Hexagonal Architecture** | Framework-free domain layer with pluggable adapters — swap AI providers or databases with zero domain changes |
| **What Changed Digest** | Weekly activity dashboard showing new pages, updated pages, and detected contradictions with configurable time windows |
| **Evidence Grade Classification** | Automatic source credibility badges (Peer-Reviewed, Regulatory, Industry, Vendor, News) with color-coded provenance |
| **PII Masking** | LogSanitizer utility masks email addresses in log statements to prevent PII exposure in production logs |
| **Branded Error Handling** | Custom error pages replacing Spring Boot's Whitelabel Error Page with consistent branded UI |
| **Document Library** | Admin-managed document upload (PDF/DOCX/TXT/MD, 50MB limit) with vector store embedding for RAG search and public wiki page generation |
| **SEO & Social** | Sitemap index with 6 real-lastmod child sitemaps (pages, wiki, directory, legislation, trends, insights), robots.txt, Open Graph meta tags; public `/trends/{date}` pages with bar chart + Analysis boxes + subscribe CTA — indexed by Google, no login required; per-page `<title>` + `metaDescription` on wiki, legislation, and company detail pages; JSON-LD structured data (Organization + WebSite on home, Legislation schema on law detail pages, paywall schema on wiki detail); 404 on missing slugs; branded 404 error page; `/insights/` public hub page linking to all insight articles; wiki sitemap deduplicated by normalised title (suppresses LLM slug-drift duplicates from inflating the sitemap); Market Digest launch infographic at `/insights/2026-10-08-market-digest-launch.html`; `NewsArticle` JSON-LD (`datePublished`/`headline`/`author`/`publisher`) on the Kaiser Permanente AI-strike analysis at `/insights/2026-12-22-kaiser-nurses-ai-strike.html` |
| **Weekly Intel Roundup** | Saturday weekly roundup generator — fetches 7-day LEGAL + COMPETITOR articles, deduplicates, caps at 10, generates LinkedIn post (body + first comment), Substack markdown article, and standalone infographic HTML with Playwright screenshot |
| **LinkedIn/Facebook/Substack Post Library** | Structured post archive with per-topic txt files (LinkedIn body + first comment + Facebook + Substack + posting instructions), Playwright-generated screenshots, and character-count validation — covers regulatory, legislation, market, and AI paradox angles |
| **93-Page Thymeleaf UI** | Dashboard, wiki, research, newsletter editor, admin panel, search, pricing, trends, regulatory, legislation, watchlist, sentiment, frameworks, deals, market enrichment, company pages, public company directory, enterprise data console, LinkedIn feature post rotation, combined social post generator + draft editor, weekly intel roundup, SSO provider management, and public insights hub |
| **Anti-Slop Content Pipeline** | 3-stage Extract→Write→Check pipeline enforcing house-style rules on AI-generated summaries: Stage 1 extracts structured JSON from articles (writer never sees raw sources), Stage 2 writes prose from the extraction, Stage 3 runs SlopLinter (9 rules: banned-phrase, uncited-claim, bad-citation BLOCK; too-much-bold, bullet-heavy, filler-opener, reflexive-triplet, em-dash-heavy, restating-conclusion WARN). Wiki pages are lint-checked post-generation via W-SLOP gate; BLOCK findings surfaced in CompilationReport.warnings(). Topic summaries now run through the full pipeline — new summaries show a green "✓ Linted · score/100" badge; legacy summaries show a "legacy" badge. Prompt files live-reload from `prompts/` with no restart. Admin report triggers at `/admin/pipelines`. **Data provenance rule** enforced across all 6 public-facing content prompts (social posts, weekly roundup, digest, newsletter sections, intro): every specific statistic, deal amount, and factual claim must trace to a provided source article — fabricated or externally-sourced facts are prohibited. |
| **Social Post Draft Editing** | "Your Take" textarea on the social post generator prepends the user's own voice to both LinkedIn and Facebook posts. LinkedIn posts end with a reader question for comment engagement. "Save as Drafts" saves generated posts to DB; `/dashboard/social/drafts` lists all drafts; each draft opens in a TinyMCE WYSIWYG editor for full editing before posting. Drafts are marked POSTED/ARCHIVED after publishing. Each AI Search synthesis card now has a **"Save as Draft ↗"** button that saves the synthesis directly to the draft queue. |
| **Company Outreach CRM** | Admin-only CRM at `/admin/outreach` — tracks employment and subscription outreach by company slug, one row per company per purpose (EMPLOYMENT / SUBSCRIPTION), with inline status/notes editing and contactedAt auto-stamp on first transition from NOT_STARTED; separate 1-to-many contacts table (name, job title, email, LinkedIn URL, source, status) shared across purposes for the same company; add form uses an HTML5 datalist combo box pre-populated alphabetically from the company directory with dynamic letter-by-letter filtering and a live `fetch()`-powered contact preview panel; detail page resolves company name via `findBySlug()` and shows an amber "Register to Directory" inline form (name, domain, description) when the company is not yet in the directory — submits to `POST /{slug}/register-company` and saves a minimal `HealthcareAiCompany` record so signal scoring, sentiment analysis, and framework comparisons become available; **LinkedIn tracking** per outreach row — date-sent input + outcome dropdown (Connected / No response / Declined / Call booked / Replied); "Track Outreach" shortcut button (ADMIN only) on authenticated user card of public company profile pages; seed script `data_input/seed_outreach_from_prospects.sql` populates outreach rows + contacts from the prospect CLI tables; **OutreachSyncService** (pipeline step 16) — idempotent domain service that diffs all `healthcare_ai_companies` slugs against existing outreach rows and creates `NOT_STARTED` EMPLOYMENT + SUBSCRIPTION rows for every missing slug; runs automatically in `StartupPipelineOrchestrator` and is triggerable via Admin Pipeline page; list view shows sortable columns (slug, purpose, status, contacted-at, last-updated) with `MM/dd/yyyy` last-updated dates and Export CSV button (defaults to `updatedAt DESC`); **inline click-to-edit Notes column** — click any Notes cell to swap span→input, blur/Enter saves via `POST /{id}/notes-inline` with no page reload; **quick-add Contact row** — each list row has a `+ Contact` button that expands a hidden `<tr>` inline form (name, title, email, LinkedIn URL, source defaulting to LINKEDIN) and saves via `POST /{slug}/contacts/add-inline`; **Run Outreach Sync button** at top of `/admin/outreach` with spinner animation and last-run caption (date, status, items processed) powered by `PipelineHealthService` |
| **Frontier AI Claim Tracker** | LLM-powered pipeline at `/dashboard/claims` that extracts and classifies claims made by frontier AI companies (OpenAI, Anthropic, Google, Meta, Microsoft, NVIDIA) from harvested articles. Each claim is assigned a `ClaimType` (CAPABILITY, SAFETY, BENCHMARK, TIMELINE, REGULATORY, PARTNERSHIP, OUTCOME, COST) and a `ClaimVerdict` (EVIDENCE_BACKED, ALLEGED_UNVERIFIED, MARKETING_HYPE, CONTRADICTED, RETRACTED) with LLM-written evidence notes explaining the rating. MARKETING_HYPE notes carry structured metadata — hype severity (MILD/MODERATE/SEVERE), deployment context (CLINICAL/OPERATIONAL/RESEARCH/GENERAL), and the exact triggering phrase — rendered as color-coded badges and a quoted callout in the expandable Notes panel. Tracked companies include OpenAI, Anthropic, Google, Meta, Microsoft, NVIDIA, Oracle, Perplexity, and other major health-AI platform vendors. Claims are deduplicated by company+text hash before persistence. Dashboard shows verdict summary pills, company/verdict/type filter dropdowns, expandable evidence notes, and source links. Sentinel "No_qualifying_claims_found" company names are filtered from the datalist and storage. Admin-only Actions column for Generate Post. Verdict/Type sort headers appear conditionally only when no filter is applied. Collapsible usage guide explains verdict definitions. Sortable by company, verdict, type, claim text, source and detected date; sort links keep every active filter. The public methodology page's claim-type tiles link to `/dashboard/claims?type=X`: a signed-out visitor signs in first and is returned to the filtered view (covered by `LoginReturnToRequestedPageTest`). CSV export for SUBSCRIBER+. Tier-gated: FREE=5 claims, SUBSCRIBER/DEMO/ADMIN=all. REST API at `/api/v1/claims`. Detection runs automatically as the 15th cascade step in `StartupPipelineOrchestrator`. Public **Claims Methodology** page at `/claims/methodology` (no login required) shows live verdict/type counts, company count, latest Marketing Hype callout, five verdict definitions, and a "Running Count is the Story" trajectory section with 50/100/500-claim milestone narrative, first CONTRADICTED/RETRACTED standalone post triggers, and regulatory convergence context. "Claims Methodology" link added to Content dropdown nav. Automated `e2e/capture-claims-dashboard.js` Playwright script date-stamps screenshots and writes `YYYY-MM-DD-claim-of-the-week.txt` with pre-formatted post blocks, running tally, and milestone notes for recurring social content. |
| **FDA AI Device Tracker** | Subscriber-level page at `/fda-ai` (+ `/fda-ai/{submissionNumber}`) with the FDA's list of AI-enabled medical devices (1,709 rows), filters, and the FDA 510(k) record from openFDA on 510(k) device pages. Weekly refresh, no LLM. Login required; FREE users are sent to pricing |
| **Registry Atom Feeds** | Subscriber-level Atom 1.0 feeds (`/feed/liability.xml`, `/feed/payer-litigation.xml`, `/feed/workforce-displacement.xml`) of published registry records, listed on `/feeds`. Signed-in session or a revocable personal feed link (`?token=`) for feed readers; 401/403 otherwise |
| **Safety Commitment Tracker** | Public registry (`/safety-commitments`, admin at `/admin/safety-commitments`) of AI developer safety statements: who made each, whether anyone outside has checked it, who controls what the checker may publish, and what enforces it. Manual entry and review, no LLM cost |
| **Vendor Page Change History** | Public page (`/vendor-changes`) recording the lines AI vendors added to and removed from their own monitored pages, with the date each change was seen. Changed lines only, never expired, no LLM cost. An admin-triggered backfill derives earlier history from Internet Archive snapshots, marked as archive-derived with a link to the archived copy. Each change shows the earlier-version date, highlights the changed words and indents list items. Signed-in users see the full member menu on every page, guarded by `NavigationUniformityTest` |
| **Patient Guide** | Public evergreen page (`/patient-guide`): questions to ask, the state laws on AI in insurer decisions and AI chatbots, and official reporting channels by state (FDA MedWatch, HHS, state insurance departments and attorneys general). Static text that links to the live registries; every law and channel was read at its primary source. Reference only, not legal or medical advice. No login, no LLM cost |
| **Who Pays for AI in the EHR** | Public reference page (`/who-pays-ai`): what public reporting shows about who pays the token cost of EHR-embedded AI (UVA Health and Epic billing, a $10 vs $10,000 feature range, a 250,000 vs 20,000 token prompt gap), the contract controls health system leaders described, and what could not be found. Every item is sourced and dated; secondhand and unconfirmed items are labeled. Static text, no login, no LLM cost |
| **Campaign Traffic** | Admin page (`/admin/campaign-traffic`) charting visits that arrive through UTM-tagged links (for example LinkedIn posts) by day and page. Stores no IP address or browser detail; bots and link-preview fetchers are ignored. No LLM cost |
| **Accurate Pipeline Last-Run Tracking** | All 7 scheduler classes (`FeedHarvestScheduler`, `EmbeddingScheduler`, `TrendDetectionScheduler`, `RegulatoryHarvestScheduler`, `WebMonitoringScheduler`, `ResearchHarvestScheduler`, `MarketAnalysisScheduler`) now call `PipelineHealthService.recordRun()` after each `@Scheduled` cron execution so the Admin Pipeline page displays accurate last-run times reflecting actual cron fires, not only manual triggers. |
| **Pipeline Kill Switches** | Operator-controlled pause toggles for the two schedulers that build and auto-send AI-generated content to real subscribers/customers without a human review step: digest delivery (`DigestDeliveryScheduler`) and enterprise data push (`EnterpriseDataPushScheduler`). Pause state is stored in a `pipeline_pauses` JPA table (keyed by pipeline identifier; absent row = not paused), toggled via checkboxes on the Admin Pipeline page with AJAX fetch calls to `POST /admin/pipelines/digest/pause` and `POST /admin/pipelines/enterprise-push/pause`. When paused, the scheduler logs a single INFO line and exits without sending — no restart or redeploy required. |
| **MCP Server (Model Context Protocol)** | Exposes 6 read-only intelligence tools via an HTTP/SSE MCP server (`GET /mcp/sse`, `POST /mcp/messages`) so any MCP-compatible AI agent or IDE can query AIHealthcare data without a browser: `search_legislation` (U.S. state + federal health-AI laws, filterable by state code and category), `search_companies` (AI healthcare company directory), `search_wiki` (keyword + semantic search over the LLM-compiled knowledge base; the public wiki page itself uses all-words keyword matching), `get_market_digest` (daily ranked market digest with fact/speculation classification), `get_regulatory_events` (FDA 510(k)/De Novo and CMS rules), and `get_ai_trends` (30/90/180-day keyword momentum). All tools are unauthenticated and read-only; the MCP servlet runs outside DispatcherServlet via `ServletRegistrationBean` at `/mcp/*`. |
| **Production LLM Cost Discipline** | Four freshness gates and cadence rules cut API spend by ~50%: topic summaries and wiki compilation skip when no new article is newer than the last run; AI post-processing runs once daily (not on every 4-hour industry tick); duplicate deal-detection cron removed; AI Search defaults to Claude-only instead of fanning out to all 5 providers. Rules are tracked in the private project notes with implemented / candidate status and dates. |
| **Public Page Access Control** | 8 public pages (wiki index/detail/contradictions, claims methodology, liability, trends, company directory, legislation) use a minimal public nav hiding all login-required routes from anonymous visitors; anonymous cap on trends (5 rising topics) with register CTA; liability registry fully public with no cap; legislation CSV/text export locked behind SUBSCRIBER/ADMIN; company detail sentiment panel gated behind authentication; all data exports verified SUBSCRIBER+ only |
| **ROI Watch + Curated Evidence Store** | Two complementary ROI tracking systems: (1) **ROI Watch** at `/dashboard/roi` — automated longitudinal tracking of vendor ROI claims extracted from news via the LLM claim classifier, with structured METRIC/VALUE/UNIT fields, per-company Chart.js timelines, escalation detection, and tier-gated company limits; (2) **ROI Evidence Store** at `/admin/roi-evidence` — curated primary-research database (44 sources, 41 claims from NEJM, Bain, HFMA, SEC EDGAR, Vizient) with BigDecimal precision, 95% confidence intervals, p-values, sample sizes, 6 domain enums (`RoiSourceType`/`ReliabilityTier`/`RoiMeasurementType`/`EvidenceType`/`ConfidenceLevel`/`ReviewStatus`), and an approve/reject review workflow. The gap between vendor claims (Tier 4-5) and independent evidence (Tier 1-2) is the core value proposition. |
| **Admin Error Log Viewer** | `/admin/logs` surfaces application ERROR/WARN entries directly in the browser — no SSH required. Filter by level (ERROR/WARN/ALL) and line count (200/500/1000). Reads the app log file server-side via `@Value`-injected path, parses timestamp/level/logger/message into color-coded rows (red=ERROR, amber=WARN), with an "all clear" empty state when no matches are found. All 9 persistence adapters upgraded from `log.warn` to `log.error` for data-type column-overflow events; 4 article-reference DB columns widened to `VARCHAR(2048)` to match RFC-maximum URL length. |
| **Live Platform Stats Footer** | Shared footer on every page now shows a real-time "# companies / # saved articles / # data sources" row computed on demand — `PlatformStatsService` composes validated-company count, persisted-article count, and configured pipeline data-source count (RSS/competitor feeds + named external APIs) via dedicated outbound ports, replacing hand-typed marketing figures that had drifted stale across templates. 5-minute cache in `FooterModelAdvice` avoids recomputing on every page view. |
| **On-Demand Market Quote + UI** | `MarketQuoteController` exposes `GET /api/market-digest/quote/{ticker}` and `/price-history/{ticker}` — on-request Alpaca lookups independent of the scheduled news-classification pipeline. Reusable `market-quote-widget.js` (stat tile + Chart.js 30-day line chart, or a compact inline badge) surfaces it in five places: a standalone Stock Lookup page (`/dashboard/market/quote`), a "My Watchlist" quotes row on the Market Digest dashboard (reusing the previously-unused `ticker_watchlist` table), inline quote badges on the Deal Signals list, a 5th "Market Snapshot" card on the Deal Signal detail page, and a Market Snapshot card on the public Company Directory detail page (`/directory/{slug}`) gated behind a new nullable `tickerSymbol` column on `HealthcareAiCompany` (LT-2-style safe migration). `KnownTickerLookup` (domain.service, shared by both the directory backfill and deal signals) resolves a free-text company name to a ticker on a best-effort basis (18 known US-listed public companies), auto-backfilled on startup for existing rows via the existing `backfillCategories()` sweep. A 6th placement, `GET /dashboard/market/companies`, lists every directory company with a resolved ticker in one grid of live stat tiles, so a visitor doesn't have to open each company's individual detail page just to check its price. |
| **3,900+ Automated Tests** | Comprehensive test suite across 467 test classes spanning domain, web, persistence, and infrastructure layers — no live AI calls |

### Resume / LinkedIn Feature Bullets

**Platform & Architecture**
- Designed and built a full-stack AI intelligence platform using **Spring Boot 3.4.5, Java 21, Spring AI 1.1.6**, and **hexagonal architecture** (ports-and-adapters) with 107 domain model records, 119 port interfaces, and 104 controllers across 899 Java classes — framework-free domain layer enables swapping AI providers with zero business logic changes
- Implemented a **Model Context Protocol (MCP) server** exposing 6 read-only intelligence tools (`search_legislation`, `search_companies`, `search_wiki`, `get_market_digest`, `get_regulatory_events`, `get_ai_trends`) via HTTP/SSE transport — enabling any MCP-compatible AI agent or IDE to query the platform's data without a browser session
- Wrote **3,900+ automated tests** across 467 test classes (JUnit 5, AssertJ, Mockito, MockMvc, @DataJpaTest) achieving comprehensive coverage across domain, web, persistence, and infrastructure layers with no live AI calls in CI

**Multi-Model AI Integration**
- Integrated **5 LLM providers** (Anthropic Claude, OpenAI GPT, Google Gemini, Perplexity Sonar, AWS Bedrock) via Spring AI ChatClient and RestClient adapters, with fan-out multi-model search returning synthesized answers with numbered `[N]` citation references
- Built **32 externalized prompt templates** powering newsletter summarization, sentiment analysis, framework scoring, deal classification, wiki compilation, trend extraction, market news research, LLM-as-judge evaluation, and anti-slop content quality enforcement across 5 quality dimensions; all public-facing content prompts enforce a data-provenance rule prohibiting fabricated or externally-sourced facts; prompt files live-reload via `PromptLoaderService` with no restart
- Implemented **anti-slop content quality pipeline** — 3-stage Extract→Write→Check enforcing house-style rules on all AI-generated summaries: SlopLinter applies 9 regex-based rules (3 BLOCK: banned phrases, uncited claims, invalid citations; 6 WARN: formatting and rhetoric patterns) scoring output 0–100; wiki pages are lint-checked post-generation (W-SLOP gate) with BLOCK findings surfaced in CompilationReport.warnings(); admin report triggers for baseline audit and before/after comparison

**Data Pipeline & Ingestion**
- Engineered an **11-step self-maintaining pipeline orchestrator** that sequences competitor scraping, regulatory harvesting, article embedding, framework analysis, sentiment scoring, trend detection, and wiki compilation — each step isolated with try-catch to prevent cascade failures
- Automated ingestion from **57+ configurable data sources** (RSS via Rome, web scraping via Jsoup, openFDA/Federal Register APIs, HuggingFace model API, PubMed E-utilities, Perplexity Sonar) with URL-based deduplication and SHA-256 change detection
- Implemented **PGVector-powered semantic search** with Spring AI vector store for contextual article retrieval and RAG-enhanced newsletter summarization

**Intelligence & Analytics**
- Developed **LLM-powered sentiment analysis** classifying per-article sentiment (POSITIVE/NEGATIVE/MIXED/NEUTRAL) with confidence scores and rationale, aggregated into company-level risk dashboards with Chart.js doughnut and bar chart visualization
- Built **config-driven 6-dimension competitive framework analysis** (clinical validation, regulatory positioning, market adoption, technology depth, data assets, partnerships) with radar chart visualization — add companies via YAML, no code changes required
- Created **LLM-enhanced deal signal detection** pipeline with keyword pre-filter + batch LLM classification extracting deal type, amount, counterparty, and confidence, enriched with cross-referenced sentiment/framework/regulatory/company context
- Implemented **weekly trend detection** across 30/90/180-day rolling windows identifying rising, fading, and emerging healthcare AI keywords with multi-line historical trend charts

**Regulatory & Compliance**
- Built automated **FDA 510(k)/De Novo clearance and CMS rule harvesting** from openFDA and Federal Register APIs with deduplication, watchlist matching, and tier-gated display
- Created a **Health-AI Legislation Registry** — searchable registry of 58 U.S. state and federal laws (43 state + 15 federal) regulating AI in healthcare, covering enacted statutes, executive orders, and agency rules (FDA/CMS/ONC/HHS), seeded from a researched JSON dataset with source provenance links, filterable by jurisdiction/category/status with public index for SEO and tier-gated detail pages
- Developed subscriber-defined **custom watchlists** (keyword, company, topic) with automated matching against incoming articles and regulatory events

**Knowledge Management**
- Architected an **LLM-compiled knowledge wiki** that synthesizes harvested articles into persistent, versioned pages with source provenance tracking, cross-references, contradiction detection ("Reversal Watch"), and orphan/stale-ref linting
- Built a **company intelligence platform** with persistent profiles, real article linking, event timelines, relationship mapping (partnerships, acquisitions, competitive dynamics), and a signal-scored public directory (article velocity + deal bonus + sentiment penalty) with sort tabs (Trending / Recently Funded / Watch List), canonical 7-category classifier, and CSV export

**Newsletter & Content Delivery**
- Developed **automated daily newsletter generation** with AI-summarized topic sections, TinyMCE 7.9.0 WYSIWYG editing, and tier-routed delivery (SUBSCRIBER=full newsletter, FREE=digest summary) via Spring Boot Mail + Amazon SES
- Built a **staged research pipeline** with AI-planned query decomposition, multi-source retrieval (Perplexity API + PostgreSQL), citation assembly, and synthesized research answers persisted for audit trail

**SaaS & Monetization**
- Implemented **5-tier subscription model** (DEMO/FREE_PENDING/FREE/SUBSCRIBER/ENTERPRISE) with **Stripe Billing** integration (SDK 28.2.0), Checkout sessions, customer portal, webhook signature verification, per-feature usage metering, and credit-weighted AI Search throttling (Deep Research = 10 credits, Claude/GPT/Gemini = 3 credits, Perplexity = 1 credit; SUBSCRIBER = 100 credits/month, ENTERPRISE = 2,000 credits/month)
- Built **Enterprise Data Access** platform with async job-based data export, LLM query planning, HMAC-SHA256 signed download links, per-customer cron push schedules with atomic claim-based delivery, IP-pinned SSRF-safe remote HTTPS connector, confined file I/O, full audit trail, and systemd-hardened deployment
- Built **Spring Security 6** session-based authentication with ADMIN/USER roles, BCrypt password hashing, **SAML2 SSO** (multi-tenant IdP registry with JIT provisioning), tier-based feature gating, X-API-Key header authentication, and webhook channel notifications for REST endpoints
- Delivered **93-page Thymeleaf + Tailwind CSS UI** with Chart.js visualizations, responsive dashboard, Swagger UI API documentation, and branded error pages

**Performance Engineering & Load Testing**
- Eliminated a critical **N+1 query problem** on the wiki index page (1,299 DB queries/request → 1), confirmed by k6 load testing that revealed 2% pass rate for `/wiki` under 50 concurrent VUs
- Diagnosed and fixed **Hikari connection pool exhaustion** caused by Spring Boot's Open Session In View (OSIV) holding DB connections for the full HTTP request lifecycle including Thymeleaf template rendering — disabling OSIV (`spring.jpa.open-in-view: false`) released connections at service boundary; pool sized 25→50 to match VU count
- Introduced **Spring Data JPA interface projections** (`WikiPageIndexView`) excluding `content_markdown` from the wiki index query, eliminating ~833 KB/request of data transfer (avg 1,284 bytes/page × 649 pages) that was being discarded immediately — at 50 VUs this removed ~40 MB/s of unnecessary RDS-to-app data transfer
- Added **server-side pagination** to the wiki index (60 pages/page with `Pageable`) after profiling showed Thymeleaf CPU saturation rendering 649 card divs simultaneously across 50 concurrent users
- Added **JPA index annotations** on high-traffic FK columns: `news_articles(topic, published_at, url)`, `wiki_source_refs(page_slug)`, `wiki_contradictions(page_slug)`, `wiki_pages(page_type, updated_at)` — eliminates full table scans on the 9,120-row articles table and 649-page wiki
- Verified all optimizations with **k6 smoke tests** (50 VUs, 5-min staged ramp) achieving **0.00% error rate** and **100% pass rate across all 8 tested endpoints** (dashboard, news, search, trends, deals, regulatory, wiki, REST API) — up from wiki's 0% and overall 9.38% error rate before fixes

**Security & Operations**
- Applied **PII masking** via domain-pure LogSanitizer utility across 40+ log statements, preventing email exposure in production logs
- Deployed to **AWS EC2** with Amazon SES email delivery, externalized cron scheduling (11 configurable jobs), and profile-based configuration (dev/aws/prod)

## What It Does

AIHealthcare runs multiple automated pipelines that collectively build a comprehensive intelligence platform for the AI-in-healthcare industry:

1. **Harvest** — Scrapes articles from 57+ RSS feeds (PubMed, Beckers, Healthcare Dive, Google News), competitor web pages (Anthropic, OpenAI, Amazon, Perplexity, Google), and the HuggingFace model API
2. **Store** — Persists articles in PostgreSQL with URL-based deduplication and indexes them as vector embeddings (PGVector) for semantic search
3. **Summarize** — Uses Spring AI (Claude or OpenAI) to generate concise, topic-grouped newsletter sections with attributed sources and per-topic 3-sentence AI summaries
4. **Compile Wiki** — LLM synthesizes harvested articles into a persistent knowledge wiki with provenance, contradiction detection, revision tracking, and orphan/stale-ref linting
5. **Backfill** — PubMed E-utilities API retrieves historical academic articles (2022-2025) across 10 configurable query topics for longitudinal depth
6. **Research** — Staged research pipeline combining Perplexity API + DB articles, with AI-planned query decomposition, multi-source retrieval, citation assembly, and synthesis
7. **Analyze Sentiment** — LLM classifies per-article sentiment (POSITIVE/NEGATIVE/MIXED/NEUTRAL) with confidence scores and rationale, aggregated into company-level risk dashboards
8. **Score Frameworks** — Config-driven 6-dimension competitive analysis (clinical validation, regulatory positioning, market adoption, technology depth, data assets, partnerships) with radar chart visualization
9. **Detect Deals** — Keyword pre-filter + LLM refinement identifies M&A, partnerships, funding rounds, and licensing deals with extracted amounts, counterparties, and confidence levels
10. **Enrich Deals** — Cross-references detected deals against sentiment scores, framework analyses, regulatory events, and company profiles for 360-degree deal context
11. **Evaluate Prompts** — LLM-as-judge scoring across 5 quality dimensions with A/B variant comparison for prompt optimization
12. **Deliver** — Generates a daily newsletter draft for review; SUBSCRIBER tier gets full newsletter, FREE tier gets a digest summary; send manually after editing in the TinyMCE WYSIWYG editor
13. **Export** — NotebookLM-compatible article exports with numbered HTML summaries (citation [N] anchors match visible article numbers); CSV export for articles, companies, trends, and deals; LinkedIn research summary post generator at `/dashboard/linkedin/research-summary`; config-driven LinkedIn feature post rotation (6-week weekday cycle, no AI call) at `/dashboard/linkedin/features`; combined LinkedIn + Facebook social post generator at `/dashboard/social` (SUBSCRIBER tier, market-digest-sourced, platform-specific formatting, "Your Take" voice prefix, question-ending LinkedIn posts, Spring AI agent drafting via `POST /dashboard/social/agent-draft`); DB-backed draft editing at `/dashboard/social/drafts` with TinyMCE WYSIWYG editor, mark-posted/archive lifecycle
14. **Regulate** — Harvests FDA 510(k) clearances, De Novo authorizations, and CMS rules from openFDA and Federal Register APIs; matches against subscriber watchlists
15. **Discover** — Scrapes startup directories (YC, TopStartups), classifies companies by healthcare AI subcategory, builds persistent intelligence profiles with real article linking
16. **Watch** — Subscriber-defined keyword, company, and topic watchlists with automated matching against incoming articles and regulatory events
17. **Trend** — Weekly keyword frequency analysis across rolling 30/90/180-day windows identifying rising, fading, and emerging healthcare AI trends with historical archive
18. **Gate** — Usage metering and feature gating per 5-tier subscription model (DEMO/FREE_PENDING/FREE/SUBSCRIBER/ENTERPRISE): archive depth, AI query limits, data export quotas, with Stripe Billing integration
19. **Enterprise Data** — Async job-based data export with LLM query planning, confined file I/O, IP-pinned HTTPS connectors, HMAC-signed download links, per-customer cron push schedules with email delivery, full audit trail
20. **Orchestrate** — Self-maintaining pipeline orchestrator sequences all 11 post-harvest steps with per-step try-catch isolation, ensuring no single failure breaks the pipeline chain

## Architecture

The project follows **hexagonal architecture** (ports and adapters), keeping the domain layer framework-free and all infrastructure concerns pluggable:

```
web (104 controllers + 88 Thymeleaf pages)  -->  application (use cases)  -->  domain (107 models + 119 ports)
                                                                                    ^
                              infrastructure/* (adapters) --------------------------+
                              - ai/          Spring AI adapters (9 adapters: summarize, evaluate, search x4, wiki, sentiment, deals, frameworks)
                              - config/      AppConfig, SecurityConfig, bean wiring, properties
                              - enterprise/  Confined file store, remote endpoint guard, job runner, push delivery
                              - ingestion/   RSS, web scraping, HuggingFace, Perplexity, PubMed backfill, regulatory
                              - persistence/ JPA entities (70), repositories, storage adapters
                              - delivery/    Email (JavaMailSender + SES) + NotebookLM export + transactional emails
                              - research/    Perplexity + legacy Google research adapters
                              - scheduler/   Pipeline orchestrator, newsletter generation, enterprise job reaper
```

Swapping the AI provider, database, or delivery mechanism requires no domain changes — only a new adapter.

### Key Flows

**Article Harvest -> Pipeline Orchestrator -> Newsletter Draft**
```
FeedHarvestScheduler (04:00 UTC)
  -> RomeFeedHarvester.harvestAll()           fetch RSS from 57+ configured feeds
  -> ArticleStoragePort.save()                persist to news_articles (dedup by URL)
  -> StartupPipelineOrchestrator              sequences 11 post-harvest pipelines:
     1. Competitor page scraping              SHA-256 change detection
     2. HuggingFace model discovery           healthcare LLM tracking
     3. Regulatory event harvest              FDA/CMS from openFDA + Federal Register
     4. Clinical trial discovery              AI-related trial tracking
     5. Article embedding                     vector store refresh for semantic search
     6. Framework competitive analysis        6-dimension LLM scoring per company
     7. Company discovery                     startup directory scraping + classification
     8. Sentiment analysis                    per-article LLM classification -> company risk scores
     9. Trend detection                       keyword frequency analysis (30/90/180-day)
    10. Legal trend analysis                  policy/legal event extraction
    11. Wiki compilation                      LLM wiki page synthesis + contradiction detection

NewsletterGenerationScheduler (00:00 UTC)
  -> IngestArticlesUseCase.ingest()           load previous day's articles
  -> GenerateNewsletterUseCase.generate()     AI-summarize into sections, render HTML
  -> NewsletterRunPort.save()                 persist as DRAFT

User reviews at /newsletter/runs/{runId}/edit (TinyMCE WYSIWYG)
  -> POST .../save                            save edits
  -> POST .../send                            deliver to all active subscribers (tier-routed)
```

**Multi-Model AI Search**
```
GET /research/ai-search  (or GET /api/v1/search/ai)
  -> ArticleSearchPort.findSimilar()         vector similarity search across article archive
  -> Fan-out to selected models:
     - AnthropicAiSearchAdapter (Claude)     Spring AI ChatClient
     - OpenAiSearchAdapter (GPT)             Spring AI ChatClient
     - PerplexityAiSearchAdapter (Sonar)     RestClient to Perplexity API
     - GeminiAiSearchAdapter (Gemini)        RestClient to Gemini API
  -> Each model synthesizes articles with [N] citation references
  -> NO_MATCH gating: models return null when articles are irrelevant
  -> Results cached via Caffeine TTL
```

**Deal Signal Detection + Enrichment**
```
DealSignalDetectionService
  -> Keyword pre-filter (M&A, acquisition, partnership, funding, etc.)
  -> DealClassificationPort (LLM)           batch classification (10 articles/call)
  -> Extracts: type, amount, counterparty, confidence, analysis
  -> DealSignalPort.save()                  persist with 12-field records

DealEnrichmentService (pure domain)
  -> Cross-references deal against:
     - CompanySentimentPort                 sentiment scores + risk summary
     - FrameworkAnalysisPort                competitive analysis dimensions
     - RegulatoryEventPort                  relevant regulatory events
     - CompanyProfile data                  company context
  -> Returns DealContext with full 360-degree view
```

**Sentiment & Risk Analysis**
```
CompanySentimentService
  -> Load company profiles
  -> Fetch recent articles per company
  -> SentimentAnalysisPort (LLM)            batch article classification
  -> Per-article: label (POS/NEG/MIXED/NEUTRAL), confidence, rationale
  -> Aggregate into company-level scores    overall score, distribution, risk summary
  -> CompanySentimentPort.save()            persist for dashboard + deal enrichment
```

**Research Pipeline**
```
POST /api/v1/research  (or ResearchHarvestScheduler daily at 04:00 UTC)
  -> ResearchPlanningService                AI decomposes query into retrieval queries
  -> SourceRetrievalPort adapters           Perplexity API + DB article fetch
  -> CitationAssembler                      deduplicate + rank sources
  -> ResearchSynthesisService               AI synthesizes answer with citations
  -> ResearchRunPort.save()                 persist for audit trail
```

## Tech Stack

### Core Framework
| Component | Technology | Version |
|-----------|------------|---------|
| Application Framework | Spring Boot | 3.4.5 |
| Language | Java (LTS) | 21 |
| Build Tool | Apache Maven | 3.8+ |
| Dependency Management | Spring AI BOM | 1.1.6 |

### AI / LLM Integration
| Component | Technology | Version |
|-----------|------------|---------|
| AI Framework | Spring AI | 1.1.6 |
| Anthropic Claude | spring-ai-starter-model-anthropic | 1.1.6 |
| OpenAI GPT | spring-ai-starter-model-openai | 1.1.6 |
| AWS Bedrock | spring-ai-starter-model-bedrock-converse (Nova/Titan) | 1.1.6 |
| Perplexity Sonar | RestClient direct integration | — |
| Google Gemini | RestClient direct integration | — |
| Vector Store | spring-ai-starter-vector-store-pgvector | 1.1.6 |
| Prompt Templates | 23 externalized prompt files | — |

### Data & Persistence
| Component | Technology | Version |
|-----------|------------|---------|
| Relational DB | PostgreSQL | 16 |
| Vector Store | PGVector (PostgreSQL extension) | — |
| ORM | Spring Data JPA / Hibernate | — |
| Test DB | H2 (in-memory, @DataJpaTest) | — |
| Schema | 70 JPA entities across 50+ tables | — |

### Web & UI
| Component | Technology | Version |
|-----------|------------|---------|
| Server-Side Rendering | Thymeleaf | — |
| CSS Framework | Tailwind CSS | — |
| Newsletter Editor | TinyMCE (WebJar) | 7.9.0 |
| Charts & Visualization | Chart.js (radar, doughnut, bar, multi-line) | — |
| Markdown Rendering | CommonMark | 0.24.0 |
| API Documentation | springdoc-openapi / Swagger UI | 2.8.6 |
| Security Templating | thymeleaf-extras-springsecurity6 | — |

### Security & Auth
| Component | Technology | Version |
|-----------|------------|---------|
| Authentication | Spring Security 6 (session-based form login + SAML2 SSO) | — |
| SAML2 SSO | spring-security-saml2-service-provider + OpenSAML | — |
| Password Hashing | BCrypt | — |
| Authorization | Role-based (ADMIN/USER) + tier-based (5-tier) | — |
| API Auth | X-API-Key header authentication | — |
| CSRF Protection | Spring Security CSRF tokens | — |

### Billing & Payments
| Component | Technology | Version |
|-----------|------------|---------|
| Payment Processing | Stripe Billing | SDK 28.2.0 |
| Checkout | Stripe Checkout (hosted) | — |
| Customer Portal | Stripe Customer Portal | — |
| Webhooks | Stripe webhook signature verification | — |
| JSON Serialization | Gson (Stripe SDK dependency) | — |

### Data Ingestion & Scraping
| Component | Technology | Version |
|-----------|------------|---------|
| RSS/Atom Parsing | Rome | 2.1.0 |
| Web Scraping | Jsoup (HTML parsing + CSS selectors) | 1.18.3 |
| PDF Parsing | Apache PDFBox | 3.0.3 |
| DOCX Parsing | Apache POI-OOXML | 5.3.0 |
| External APIs | openFDA, Federal Register, HuggingFace, PubMed E-utilities, Perplexity | — |

### Email & Delivery
| Component | Technology | Version |
|-----------|------------|---------|
| Mail Framework | Spring Boot Mail (JavaMailSender) | — |
| Dev SMTP | MailHog (SMTP trap at localhost:1025) | — |
| Prod SMTP | Amazon SES (STARTTLS) | — |
| Transactional Email | Welcome, demo expiration, admin notifications | — |
| Newsletter Delivery | Tier-routed (SUBSCRIBER=full, FREE=digest) | — |

### Caching & Performance
| Component | Technology | Version |
|-----------|------------|---------|
| Cache Framework | Spring Cache | — |
| Cache Provider | Caffeine (TTL-based in-memory) | — |
| Use Case | AI search result caching | — |

### Testing
| Component | Technology | Version |
|-----------|------------|---------|
| Test Framework | JUnit 5 | — |
| Assertions | AssertJ | — |
| Mocking | Mockito | — |
| Security Testing | spring-security-test (@WithMockUser) | — |
| Web Testing | MockMvc (@WebMvcTest slices) | — |
| Persistence Testing | @DataJpaTest (H2 in-memory) | — |
| Coverage | 4,386 tests (4,258 full suite green 2026-12-31, plus 31 campaign-traffic, 77 vendor-page-history, 4 navigation, 4 patient-guide, 5 who-pays-ai, 4 claim-tracker sort and 3 login-redirect tests) | — |

### Infrastructure & DevOps
| Component | Technology | Version |
|-----------|------------|---------|
| Cloud Provider | AWS (EC2, SES, Secrets Manager) | — |
| Code Generation | Lombok (@Slf4j, @Data) | — |
| Architecture | Hexagonal / Ports-and-Adapters | — |
| Scheduling | Spring @Scheduled (16 externalized cron jobs) | — |

## Prerequisites

- **Java 21+**
- **Maven 3.8+**
- **PostgreSQL 16** with PGVector extension
- **API Key** — at least one of `ANTHROPIC_API_KEY` or `OPENAI_API_KEY`

## Getting Started

### 1. Set Environment Variables

```bash
export ANTHROPIC_API_KEY=your-key-here
# or
export OPENAI_API_KEY=your-key-here

# Optional — enables additional AI models and features
export PERPLEXITY_API_KEY=your-key-here    # Perplexity research pipeline + Sonar search
export GEMINI_API_KEY=your-key-here        # Google Gemini AI search synthesis
```

### 2. Build and Run

```bash
# Build and run tests
mvn verify

# Start the application
mvn spring-boot:run
```

The application starts on `http://localhost:8080`. You will be redirected to the login page.

### Default Login Credentials (dev only)

| Email | Password | Role |
|-------|----------|------|
| `admin@gmail.com` | `admin123` | ADMIN |
| `demo@gmail.com` | `demo123` | USER |

## Authentication

Spring Security protects all Thymeleaf UI pages behind session-based form login. REST API endpoints (`/api/**`), Stripe webhooks (`/stripe/**`), monitoring triggers (`/monitoring/**`), and the pricing page (`/pricing`) remain publicly accessible.

| Path Pattern | Access |
|-------------|--------|
| `/login`, `/register`, `/pricing`, `/privacy`, `/unsubscribe/**` | Public |
| `/insights/**`, `/robots.txt`, `/sitemap.xml` | Public (static insights pages, SEO) |
| `/directory`, `/directory/**` | Public (no login required) |
| `/wiki` | Public (index page, no login required) |
| `/trends`, `/trends/**` | Public (SEO trend pages, no login required) |
| `/api/**`, `/monitoring/**`, `/stripe/**` | Public (secured separately via API keys / Stripe signatures) |
| `/dashboard/**`, `/newsletter/**`, `/research/**`, `/wiki/**` (except index) | Requires login |
| `/admin/**`, `/monitoring/**` | Requires ADMIN role |
| `/watchlist`, `/api/v1/companies/discover` | Requires SUBSCRIBER tier |
| `/enterprise/**` | Requires ENTERPRISE tier |
| `/saml2/**`, `/login/saml2/**` | Public (SAML2 SSO authentication flow) |
| `/d/**` | Public (HMAC-SHA256 signed token auth) |

## Web UI (Thymeleaf)

91 pages organized across 7 navigation sections:

### Dashboard & Analytics
| URL | Description |
|-----|-------------|
| `/dashboard` | Analytics overview — newsletter runs, evaluations, Chart.js trend + topic charts |
| `/dashboard/articles` | Article list with topic filter, sort, and pagination |
| `/dashboard/news` | Articles grouped by 13 configurable topic sections with per-topic AI summaries |
| `/dashboard/search` | Multi-field article search with criteria-based filtering (topic, author, date range) |

### Intelligence & Analysis
| URL | Description |
|-----|-------------|
| `/dashboard/risk` | Sentiment & risk overview — horizontal bar chart + company cards with sentiment distribution |
| `/dashboard/risk/{slug}` | Company sentiment detail — doughnut chart + article-level sentiment table with rationale |
| `/dashboard/frameworks` | Framework competitive analysis — Chart.js radar chart + score cards per company |
| `/dashboard/frameworks/{slug}` | Framework detail — 6-dimension breakdown with strengths, weaknesses, recent developments |
| `/dashboard/deals` | Deal signal feed — type filter pills, amount/counterparty columns, tier-gated (FREE=10, SUBSCRIBER=100) |
| `/dashboard/deals/{signalId}` | Deal context detail — cross-reference cards for sentiment, framework, regulatory, company profile |
| `/dashboard/trends` | Keyword trend analysis — rising, fading, and new healthcare AI trends with momentum charts |
| `/dashboard/trends/history` | Trend history archive — multi-line Chart.js chart + clickable snapshot timeline table |
| `/dashboard/trends/history/{epochMillis}` | Trend snapshot detail — bar chart + rising/new keyword cards with linked articles |
| `/dashboard/regulatory` | FDA/CMS regulatory alerts — summary badges, filter tabs (FDA/CMS), color-coded type badges, tier gating |
| `/dashboard/legal` | Legal timeline — unified chronological view of legal articles, policy, and regulatory events |

### Research & Search
| URL | Description |
|-----|-------------|
| `/research/ai-search` | Multi-model AI search — Claude, GPT, Perplexity, Gemini synthesis with model selection checkboxes |
| `/research/vendors` | Vendor comparison card grid — AI-scored strengths/weaknesses with relevance bars |
| `/research/runs` | Research run history table with mode badge, citation count, timestamp |
| `/research/runs/{runId}` | Research run detail card with full synthesized answer and source citations |

### Wiki & Knowledge Base
| URL | Description |
|-----|-------------|
| `/wiki` | Searchable wiki page grid with type filter (Entity/Concept/Comparison/Overview) — **public, no login required** |
| `/wiki/{slug}` | Wiki page detail — rendered markdown, provenance, contradictions, related pages; **tier-gated** (FREE=teaser, SUBSCRIBER+=full) |
| `/wiki/contradictions` | Reversal Watch — contradiction feed with claim comparison and date filter; **SUBSCRIBER only** |
| `/wiki/digest` | What Changed digest — new pages, updates, and contradictions over configurable time window; **SUBSCRIBER only** |
| `/wiki/ask` | Wiki Q&A — ask natural language questions answered from wiki knowledge base; **SUBSCRIBER only** |

### Company Intelligence
| URL | Description |
|-----|-------------|
| `/companies` | Company intelligence index — all tracked companies with article counts and trend indicators |
| `/companies/{slug}` | Company detail — linked articles, event timeline, discovered/updated dates, homepage link |
| `/companies/{slug}/relationships` | Company relationship network — partnerships, acquisitions, integrations, competitive dynamics |

### Public Directory (no login required)
| URL | Description |
|-----|-------------|
| `/directory` | Public AI healthcare company directory — ranked by live signal score with sort tabs (Trending / Recently Funded / Watch List), sector filter pills, signal badges, CSV export |
| `/directory/export.csv` | CSV download of all companies with signal data (articles 90d, deal amount, sentiment score, relevance score) |
| `/directory/{slug}` | Company profile — category, funding stage, website, HQ, clickable `[N]` citation anchors linking to Discovery Sources |

### Newsletter & Content
| URL | Description |
|-----|-------------|
| `/newsletter/runs` | Newsletter run list with status badges (DRAFT/SENT/ARCHIVED) and edit links |
| `/newsletter/runs/{runId}/edit` | TinyMCE WYSIWYG editor — edit and send newsletter drafts |
| `/watchlist` | Subscriber watchlist — add keyword/company/topic items, view recent matches (SUBSCRIBER only) |
| `/dashboard/social` | Combined LinkedIn + Facebook social post generator — market-digest-sourced, tier-gated (SUBSCRIBER only) |
| `/dashboard/weekly-roundup` | Weekly Intel Roundup — generates LinkedIn post (body + first comment), Substack markdown article from top 10 LEGAL + COMPETITOR articles |
| `/notes` | Analyst notes dashboard — personal annotations on companies, deals, and trends |

### Admin & Account
| URL | Description |
|-----|-------------|
| `/admin` | User management table + system status dashboard (ADMIN only) |
| `/admin/pipelines` | Pipeline management — manual trigger controls for 23 individually-triggerable pipelines, including Deal Signal Detection (ADMIN only) |
| `/admin/sso` | SSO provider management — list all IdPs with status badges, add/edit/delete (ADMIN only) |
| `/admin/sso/new` | Create new SSO IdP configuration — registrationId, entityId, SSO URL, certificate |
| `/admin/sso/{id}/edit` | Edit existing SSO IdP configuration |
| `/pricing` | Tier comparison (Demo/Free/Subscriber) with Stripe Checkout integration |
| `/profile` | Subscriber self-service — tier badge, usage meter, Stripe customer portal link |
| `/login` | Session-based form login with "Remember Me" |
| `/register` | Self-registration for new DEMO users (7-day trial) |
| `/developer` | Developer portal — API documentation, key management, usage examples |
| `/enterprise/data` | Enterprise data console — submit jobs, monitor progress, tail logs, download artifacts, manage push schedules (ENTERPRISE only) |
| `/tour` | Public product tour — embedded subscriber-view walkthrough video, now narrated (Zira voice, starts muted), with playback speed controls (0.5×–2×); no login required. Rebuilt with `tools/slideshow` |
| `/privacy` | Privacy policy — data collection, opt-in process, unsubscribe, and bounce/complaint handling disclosure |

## REST API Endpoints

### Articles & Content
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/articles?topic=&limit=` | List harvested articles |
| GET | `/api/v1/articles/search` | Multi-field article search with criteria filtering |

### Newsletter & Delivery
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/runs` | List all newsletter runs |
| GET | `/api/v1/runs/{runId}` | Get a specific newsletter run |
| POST | `/api/v1/newsletter/deliver` | Trigger newsletter delivery |
| POST | `/api/v1/subscribers` | Subscribe an email address |
| GET | `/api/v1/subscribers` | List all subscribers |
| DELETE | `/api/v1/subscribers?email=` | Unsubscribe an email address |

### Research & AI Search
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/research` | Execute staged research query |
| GET | `/api/v1/research/runs` | List research run history |
| GET | `/api/v1/research/runs/{runId}` | Get research run detail |
| GET | `/api/v1/search/ai` | Multi-model AI search with synthesis |

### Intelligence & Analysis
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/sentiment` | List all company sentiment scores |
| GET | `/api/v1/sentiment/{slug}` | Get company sentiment detail with article-level breakdown |
| POST | `/api/v1/sentiment/analyze` | Trigger sentiment analysis pipeline |
| GET | `/api/v1/frameworks` | List all framework competitive analyses |
| GET | `/api/v1/frameworks/{slug}` | Get framework analysis detail for a company |
| POST | `/api/v1/frameworks/analyze` | Trigger framework analysis pipeline |
| GET | `/api/v1/deals` | List deal signals with optional type filter |
| GET | `/api/v1/deals/{signalId}` | Get deal signal detail with cross-referenced context |
| POST | `/api/v1/deals/detect` | Trigger deal signal detection pipeline |
| GET/POST | `/api/v1/trends/latest`, `/api/v1/trends/detect` | Retrieve latest trend snapshot / trigger detection |
| GET | `/api/v1/trends/history` | Retrieve all historical trend snapshots |
| GET | `/api/market-digest/regulatory-tracker` | All tracked regulatory actions from market digest pipeline |
| GET | `/api/market-digest/regulatory-tracker/approaching?days=30` | Regulatory trackers with approaching comment deadlines |
| GET | `/api/market-digest/regulatory-tracker/{docketId}?jurisdiction=` | Single tracker by docket ID and jurisdiction |
| GET | `/api/market-digest/funding?days=90&peerGroup=` | Recent private funding rounds, optional peer group filter |
| GET | `/api/market-digest/deal-terms/{headline}` | Deal terms for an M&A/partnership digest entry |
| GET | `/api/market-digest/quote/{ticker}` | On-demand real-time quote for any ticker (Alpaca) |
| GET | `/api/market-digest/price-history/{ticker}?start=&end=` | On-demand daily OHLCV bars for any ticker (defaults to last 30 days) |

### Company & Discovery
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/companies/count` | Live company directory count — public, no auth required |
| POST | `/api/v1/companies/discover` | AI healthcare company discovery pipeline (SUBSCRIBER only) |

### Documents & Export
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/documents/ingest` | Ingest documents for RAG (PDF, DOCX, TXT) |

### Analytics
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/analytics/ingestion` | Ingestion analytics |
| GET | `/api/v1/analytics/runs` | Newsletter run analytics |
| GET | `/api/v1/analytics/evaluations` | Evaluation analytics |

### Prompt Management
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET/PUT | `/api/v1/search-prompts/{engine}` | View/update search prompt templates |
| POST/GET/DELETE | `/api/v1/variants` | Manage prompt variants |
| POST/GET | `/api/v1/evaluations` | Run/view prompt evaluations |
| POST | `/api/v1/comparisons` | Compare two prompt variants |

### Enterprise Data Access (ENTERPRISE tier)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/enterprise/data/jobs` | Submit data export job (async, 202) |
| GET | `/api/v1/enterprise/data/jobs/{jobId}` | Get job status |
| GET | `/api/v1/enterprise/data/jobs` | List your jobs (paginated) |
| POST | `/api/v1/enterprise/data/jobs/{jobId}/cancel` | Cancel a non-terminal job |
| GET | `/api/v1/enterprise/data/feeds` | List available data feeds |
| GET | `/api/v1/enterprise/data/feeds/{feedId}/prompts` | List canned prompts for a feed |
| GET | `/api/v1/enterprise/data/jobs/{jobId}/log` | Tail job execution log |
| GET | `/api/v1/enterprise/data/jobs/{jobId}/artifact` | Download completed artifact |
| POST | `/api/v1/enterprise/data/schedules` | Create push schedule |
| GET | `/api/v1/enterprise/data/schedules` | List your push schedules |
| PUT | `/api/v1/enterprise/data/schedules/{id}` | Update a push schedule |
| DELETE | `/api/v1/enterprise/data/schedules/{id}` | Delete a push schedule |
| POST | `/api/v1/enterprise/data/schedules/{id}/run` | Trigger immediate push run |
| GET | `/api/v1/enterprise/data/schedules/preview` | Preview next run times for a cron expression |
| POST | `/api/v1/enterprise/connections` | Register remote HTTPS connection |
| GET | `/api/v1/enterprise/connections` | List your remote connections |
| GET | `/d/{token}` | Signed artifact download (no login required, HMAC token auth) |

### Webhook Configuration
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/webhooks` | Create webhook channel (SUBSCRIBER only) |
| GET | `/api/v1/webhooks` | List user's webhook channels |
| DELETE | `/api/v1/webhooks/{id}` | Delete webhook channel |
| POST | `/api/v1/webhooks/{id}/test` | Send test notification to webhook |

### SSO Management (ADMIN)
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/sso/providers` | List active SSO identity providers |
| POST | `/api/v1/sso/providers` | Create SSO identity provider |
| PUT | `/api/v1/sso/providers/{id}` | Update SSO identity provider |
| DELETE | `/api/v1/sso/providers/{id}` | Delete SSO identity provider |

### Monitoring & Pipeline Triggers (ADMIN)
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/monitoring/harvest` | Trigger RSS feed harvest |
| POST | `/monitoring/feeds` | Trigger full RSS feed harvest across all tiers |
| POST | `/monitoring/competitor` | Trigger competitor page harvest |
| POST | `/monitoring/huggingface` | Trigger HuggingFace model discovery |
| POST | `/monitoring/summaries` | Trigger AI topic summary generation |
| POST | `/monitoring/embeddings` | Trigger article embedding into vector store |
| POST | `/monitoring/wiki/compile` | Trigger LLM wiki compilation from recent articles |
| POST | `/monitoring/backfill` | Trigger PubMed historical backfill (10 queries, 2022-2025) |
| POST | `/monitoring/backfill/custom?query=` | Run custom PubMed backfill query |
| POST | `/monitoring/regulatory/harvest` | Trigger regulatory event harvest (FDA/CMS) |
| GET | `/monitoring/hashes` | List page content hashes |

### Billing
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/stripe/checkout` | Create Stripe Checkout session for upgrade |
| POST | `/api/v1/stripe/webhook` | Stripe webhook receiver (tier updates) |

## Scheduled Jobs

All schedules are configurable via `application.yml` — no hardcoded cron expressions.

| Job | Default (UTC) | Config Key | Description |
|-----|---------------|------------|-------------|
| RSS Harvest (ACAD/REG) | 04:00 daily | `aihealthcare.harvest.daily-cron` | RSS feeds -> DB + topic summaries -> full pipeline orchestrator |
| Regulatory Harvest | 04:30 daily | `aihealthcare.regulatory.schedule` | FDA/CMS harvest -> dedup -> save -> watchlist match |
| Research Harvest | 04:00 daily (cascade step) | `aihealthcare.research.harvest.cron` (`-` = disabled) | COMBINED pipeline per topic; runs once a day inside the RSS-harvest pipeline cascade, so its own cron is disabled to avoid a second run |
| Competitor Scrape | 05:00 daily | `aihealthcare.harvest.competitor-cron` | Web page SHA-256 change detection |
| HuggingFace Discovery | 05:30 daily | `aihealthcare.harvest.huggingface-cron` | Healthcare LLM model API |
| Industry RSS | Every 4 hours | `aihealthcare.harvest.industry-rate-ms` | High-frequency industry feeds |
| Embedding | 07:00 daily | `aihealthcare.embedding.schedule` | Vector store refresh (after harvests) |
| Wiki Embedding | 08:15 daily | `aihealthcare.wiki.embedding-cron` | Embed wiki pages needing (re-)embedding into shared vector store (`type=wiki_page`) |
| Trend Detection | Sunday 08:00 | `aihealthcare.trends.schedule` | Keyword frequency analysis -> TrendSnapshot |
| Newsletter Draft | 00:00 daily | `aihealthcare.newsletter.schedule` | Generate DRAFT (review + send manually) |
| Market Digest | 12:00 daily (noon) | `aihealthcare.market-analysis.schedule` | Perplexity news research + Claude classification + Alpaca data |
| Price Reaction | Hourly | `aihealthcare.market-analysis.price-reaction-cron` | Multi-horizon price-reaction scoring |
| Enterprise Job Reaper | Every 5 min | `aihealthcare.enterprise.data.reaper-cron` | Mark stale RUNNING jobs as FAILED |
| Enterprise Retention | 03:15 daily | `aihealthcare.enterprise.data.retention-cron` | Delete expired artifacts + logs |
| Enterprise Push Sweep | Every 1 min | `aihealthcare.enterprise.data.push.sweep-cron` | DB sweeper: query due schedules, claim + execute |
| Demo Expiration | Daily | `aihealthcare.demo.expiration-cron` | Expire DEMO accounts after 7-day trial |

### Failure Alerts

Every scheduled job emails the admin (`aihealthcare.admin.email`) when it fails:

- **Jobs that report to `PipelineHealthService`** (`recordSuccess` / `recordFailure`) — failures also appear on `/admin/pipelines`. Jobs that process a list finish the remaining items, then report once (e.g. "1 of 2 stale jobs failed") with the first error.
- **Uncaught exceptions** in any `@Scheduled` method are caught by `ScheduledJobErrorHandler`, installed on Spring Boot's task scheduler — this also covers jobs added later.
- **Pipeline cascade steps** that fail, and a research harvest where every topic fails, alert too.
- **LLM calls** (`TokenUsageLoggingAdvisor`): Anthropic usage-limit / credit / auth errors alert immediately; any other failed LLM call inside a pipeline alerts as well (interactive AI search keeps its own model-failure alert).

The email puts a red **ERROR** box first (what failed, the exception message, the root cause), then when/thread/alert key, the stack trace, and the recent log lines from the failing job's thread (from `RecentLogBuffer`, an in-memory Logback appender of INFO+ lines). A plain-text version leads with an `===== ERROR =====` banner. Each alert key sends at most one email per 24 hours (in memory — a restart resets it).

Not alerted: failed optional webhook dispatches, single RSS feeds that fail inside an otherwise successful harvest, and non-LLM calls an adapter swallows while the job still completes.

## Configuration

### News Topics

13 topic sections are configured in `application.yml`, each with multiple feed sources:

- General AI Healthcare News
- AI Healthcare Software Development
- Healthcare Outsourcing and Jobs Layoffs
- AI Healthcare Government Policy
- AI Healthcare Legal
- OpenAI Healthcare
- Anthropic Healthcare
- Amazon Connect Health
- Perplexity Healthcare
- Google Healthcare
- Beckers Hospital Review
- New AI Healthcare Companies (Subscriber only)
- Clinical Trials

### Subscription Tiers

| Feature | Demo (7-day trial) | Free | Subscriber ($19/mo) | Enterprise |
|---------|------|------|---------------------|------------|
| Newsletter content | Full newsletter | Digest summary | Full newsletter | Full newsletter |
| Article archive | Unlimited | 7 days | Unlimited | Unlimited |
| AI Search credits | 15/month | 15/month | 100/month | 2,000/month |
| Semantic search | Yes | No | Yes | Yes |
| Multi-model AI search | Yes | Limited | Yes | Yes |
| New AI Healthcare Companies | Yes | No | Yes | Yes |
| Custom Watchlists | Yes | No | Yes | Yes |
| Regulatory Alerts | 50 events | 5 events | 50 events | 50 events |
| Sentiment & Risk Dashboard | All companies | 5 companies | All companies | All companies |
| Framework Analysis | Yes | Limited | Yes | Yes |
| Deal Signals | 100 signals | 10 signals | 100 signals | 100 signals |
| Trend History | Full archive | 4 snapshots | Full archive | Full archive |
| Wiki Detail Pages | Full content | Teaser + upgrade prompt | Full content | Full content |
| Webhook Notifications | No | No | Yes | Yes |
| API Keys | No | No | 3 keys | 10 keys |
| Data Export Jobs | No | No | No | Yes |
| Push Schedules | No | No | No | Yes |
| Remote Connections | No | No | No | Yes |
| Team Management | No | No | No | Yes |
| Company Directory CSV Export | No | No | No | Yes |

### Framework Company Configuration

Competitive framework analysis companies are configured via YAML — no code changes needed:

```yaml
aihealthcare:
  frameworks:
    companies:
      - slug: tempus-ai
        name: Tempus AI
        url: https://www.tempus.com
        topics:
          - precision medicine
          - clinical genomics
```

### Profiles

- **demo** (default) — development mode with PostgreSQL on localhost
- **dev** (`application-dev.yml`) — MailHog on `localhost:1025`
- **aws** (`application-aws.yml`) — production on AWS EC2 with Amazon SES
- **prod** (`application-prod.yml`) — Amazon SES with STARTTLS

### Environment Variables

| Variable | Required | Description |
|----------|----------|-------------|
| `ANTHROPIC_API_KEY` | One of these | Claude AI model access |
| `OPENAI_API_KEY` | One of these | GPT AI model access |
| `PERPLEXITY_API_KEY` | Optional | Perplexity Sonar search + research pipeline |
| `GEMINI_API_KEY` | Optional | Google Gemini AI search synthesis |
| `STRIPE_API_KEY` | Optional | Stripe Billing backend |
| `STRIPE_PUBLISHABLE_KEY` | Optional | Stripe Checkout frontend |
| `STRIPE_WEBHOOK_SECRET` | Optional | Stripe webhook signature verification |
| `STRIPE_MEMBER_PRICE_ID` | Optional | Stripe Price ID for subscriber tier |

## Testing

4,381 tests (4,258 full suite green 2026-12-31, plus 31 campaign-traffic, 77 vendor-page-history, 4 navigation, 4 patient-guide, 5 who-pays-ai, 4 claim-tracker sort and 3 login-redirect tests) — all pass with no live AI or network calls.

```bash
# Run all unit tests (no AI calls, uses H2 in-memory DB for @DataJpaTest)
mvn test

# Run specific tests for changed code (recommended for development)
mvn test -Dtest="FooServiceTest,BarControllerTest"

# Run AI integration smoke tests (requires valid API key)
mvn test -Dspring.profiles.active=ai-integration
```

### Test Pyramid

| Layer | Test Type | AI Calls? | Count |
|-------|-----------|-----------|-------|
| Domain models | Pure unit tests | No | ~200 |
| Domain services | Unit + mock ports | No (mocked) | ~300 |
| Web controllers | MockMvc slice (`@WebMvcTest`) | No (mocked) | ~350 |
| Persistence adapters | `@DataJpaTest` | No | ~150 |
| Infrastructure adapters | Unit + mock clients | No (mocked) | ~300 |
| AI smoke tests | Integration | Yes | `@Profile("ai-integration")` only |

## Project Structure

```
AIHealthcare/
├── application/src/main/java/com/wgblackmon/aihealthcare/
│   ├── domain/
│   │   ├── model/           # 107 records: NewsArticle, WikiPage, DealSignal, CompanySentiment, DataJob, DataPushSchedule...
│   │   ├── port/inbound/    # Use-case interfaces (inbound ports)
│   │   ├── port/outbound/   # Port interfaces (outbound ports) — 119 total
│   │   ├── service/         # Domain services: Newsletter, Research, Evaluation, Wiki, Sentiment, Framework, Deal...
│   │   └── exception/       # Domain exceptions
│   ├── infrastructure/
│   │   ├── ai/              # 9 Spring AI adapters: summarize, evaluate, search x4, wiki, sentiment, deals, frameworks
│   │   ├── config/          # AppConfig, SecurityConfig, bean wiring, properties
│   │   ├── delivery/        # EmailDeliveryAdapter, TransactionalEmailAdapter, NotebookLMService
│   │   ├── ingestion/       # RSS, web scraping, HuggingFace, Perplexity, PubMed backfill, regulatory harvesters
│   │   ├── enterprise/      # Confined file store, remote endpoint guard, push delivery, signed links
│   │   ├── persistence/     # 70 JPA entities, repositories, storage adapters
│   │   ├── research/        # Perplexity + legacy Google research adapters
│   │   └── scheduler/       # Pipeline orchestrator, newsletter generation, enterprise job reaper
│   └── web/
│       ├── controller/      # 104 REST + Thymeleaf controllers
│       └── dto/             # Request/response records
├── application/src/main/resources/
│   ├── prompts/             # 23 AI prompt templates
│   └── templates/           # 88 Thymeleaf HTML templates + fragments
├── application/src/test/    # 440 test classes (3,662 tests)
├── docs/                    # PRIVATE repo only: architecture, conventions, QA plan, slice plans
├── pom.xml                  # PRIVATE repo only
└── CLAUDE.md                # PRIVATE repo only: AI assistant project context
```

### Which files live in which repository

This project is kept in two repositories. The **private** repository is the working copy and holds everything. The **public showcase** repository is generated from it by `scripts/sync-showcase.sh`, which publishes one new commit of the private tree with the paths below removed. Nothing is copied by hand, and the script refuses to publish if an excluded path survives.

| Path | Private | Public showcase | Why |
|------|:------:|:---------------:|-----|
| `application/src/main/java`, `application/src/test`, `templates/`, `prompts/`, `static/` | yes | yes | The code is the showcase: it shows the architecture and how the pieces fit. |
| `README.md`, `e2e/`, `scripts/` | yes | yes | Documentation of the public code and its tooling. |
| `docs/` (architecture, specs, slice plans, rules, pricing and cost notes) | yes | no | Working design and business notes. Not needed to read the code, and they would make the design easy to copy. |
| `CLAUDE.md`, `.claude/` (agent instructions, skills, commands, plans) | yes | no | Prompts and workflows used to build and run the project. They are working know-how, not part of the product. |
| `pom.xml`, `application.yml`, `data.sql` | yes | no | Exact dependency versions, production configuration and seed data. The public copy therefore does not build as-is. |
| Business, outreach and marketing material, and other local notes | yes | no | Confidential business information. |

Anything in this README that points at a private-only path (for example `application.yml` in the Configuration section) refers to a file that exists only in the private repository.

## AI Prompt Templates

23 prompt templates drive the AI features:

| Template | Purpose |
|----------|---------|
| `summarize-articles.txt` | Standard newsletter section summarization |
| `summarize-articles-rag.txt` | RAG-augmented summarization with archived context |
| `evaluate-section.txt` | LLM-as-judge scoring on 5 quality dimensions |
| `generate-introduction.txt` | Newsletter introduction generation |
| `research-plan.txt` | Research query decomposition into retrieval queries |
| `research-synthesis.txt` | Research answer synthesis with citations |
| `vendor-compare.txt` | Vendor assessment (strengths/weaknesses/relevance) |
| `topic-summary.txt` | 3-sentence topic summary from article titles |
| `ai-search-synthesis.txt` | Multi-model AI search synthesis with `[N]` citations |
| `wiki-compile.txt` | Structured wiki compilation (PAGE/CONTRADICTION/WARNING) |
| `sentiment-analysis.txt` | Per-article sentiment classification (label/confidence/rationale) |
| `framework-analysis.txt` | 6-dimension competitive scoring with structured output |
| `deal-classification.txt` | Batch deal classification (TYPE/AMOUNT/COMPANY/COUNTERPARTY/CONFIDENCE) |
| `intel-report.txt` | Monthly market intelligence report generation |
| `digest-summary.txt` | FREE-tier daily digest newsletter summary |
| `tech-trend-score.txt` | Article significance scoring (1-10 scale) |
| `trend-extract.txt` | Keyword extraction from article corpus |
| `trend-summary.txt` | Trend narrative summary for analyst consumption |
| `market-news-research.txt` | Perplexity market news discovery prompt |
| `market-impact-classify.txt` | Claude impact classification for market digest entries |
| `enterprise-query-plan.txt` | LLM query planning for enterprise data export |
| `relationship-detect.txt` | Company relationship extraction from article text |
| `legal-trend-extract.txt` | Legal trend extraction from policy/legal articles |

## Author

**Bill Blackmon**

## License and Use Restrictions

This repository is **source-available, not open source**.

AIHealthcare is publicly visible for portfolio, demonstration, evaluation, and
transparency purposes only. Unless you have received prior written permission
from the owner, you may not copy, redistribute, sublicense, sell, commercialize,
host, operate, modify, or create derivative works from this repository or any
substantial portion of it.

All rights are reserved. See [`LICENSE`](./LICENSE) and [`NOTICE`](./NOTICE) for
the full terms.

### Commercial Use

Commercial use is not permitted without prior written permission. This includes,
but is not limited to:

- using this project to operate a newsletter, publication, SaaS product, content
  automation system, healthcare AI product, or competing service;
- copying or adapting the prompts, workflows, editorial process, source
  ingestion logic, summarization logic, or monetization strategy;
- republishing, reselling, sublicensing, or incorporating this project into a
  paid product or service.

For licensing, acquisition, partnership, or commercial-use inquiries, contact:

**newsletter@bigskylabs.ai**

### Security and Private Configuration

This public repository should not contain production secrets, API keys,
passwords, private credentials, subscriber data, sponsor data, or confidential
business information.

Any real deployment should use private configuration files, environment
variables, GitHub Actions secrets, AWS Secrets Manager, Parameter Store, Vault,
or a private companion repository.

If you discover a secret or sensitive file in this repository, please report it
privately to:

**newsletter@bigskylabs.ai**
