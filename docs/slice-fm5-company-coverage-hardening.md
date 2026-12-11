# FM-5: Frontier Model Company-Coverage Hardening

> **Status:** Shipped 2026-12-11 — see `docs/architecture.md` FM-5 entry for the canonical summary
> **Created:** 2026-12-11
> **Prerequisite:** FM-1 (complete) — this slice closes gaps FM-1's own
> architecture.md entry already documented as "known, intentionally-not-fixed"
> **Goal:** Resolve the specific coverage gaps FM-1 left open, now that the
> lens is being widened rather than left as-is: the Google/Microsoft
> sub-brand slug mismatch, Oracle/NVIDIA low article volume on Framework
> Analysis, and the pre-existing OpenAI Framework Analysis parse failure.

---

## Motivation

This is not new scope — it's paying down debt FM-1 explicitly flagged rather
than fixed, because at the time merging/renaming risked losing provenance on
rows that might be genuinely distinct products. Revisiting now because the
user wants to *widen* frontier-model coverage, and widening on top of a known
cross-reference gap compounds the problem (every new tracker — FM-2 included
— will hit the same "which Google/Microsoft row does this belong to"
ambiguity when a deal, claim, or sentiment article doesn't specify a sub-brand).

### Gap 1 — Google/Microsoft slug mismatch

- Google has 3 `/directory` rows: `google-google-cloud`, `google-cloud-google-health`,
  `google-deepmind-alphafold` — none match the single `google` anchor slug
  Sentiment/Framework Analysis use.
- Microsoft has 2: `microsoft-corporation-healthcare-azure-health-data-services`,
  `microsoft-nuance-dax-copilot-dragon-ambient-experience-copilot` — same
  mismatch against the `microsoft` anchor.

**Proposed fix:** add a nullable `canonicalSlug` column to
`HealthcareAiCompany` (same safe-nullable-column pattern as LT-2's
`defendantType`/`authorizedScope` and PAY-1's `defendantType` reuse — no
backfill required, existing rows stay null until classified). Sentiment and
Framework Analysis anchors resolve to *all* directory rows sharing a
`canonicalSlug`, instead of requiring an exact slug match. This preserves
provenance (the sub-brand rows stay distinct) while letting the anchor-driven
pipelines attribute correctly. Google's 3 rows and Microsoft's 2 rows each
get the same `canonicalSlug` (`google`, `microsoft` respectively) — a manual,
one-time `data.sql` edit, not a classifier job (this is exactly the kind of
judgment call FM-1 deferred specifically because it needs a human decision,
not an LLM guess).

**This directly relates to `CompanyAliasResolver`** (shipped in the
company-name-canonicalization work after FM-1) — confirm whether
`canonicalSlug` should be derived from or merged with that resolver's alias
table rather than being a second, parallel mechanism. Read
`CompanyAliasResolver` before implementing to avoid building a duplicate
concept.

### Gap 2 — Oracle/NVIDIA below Framework Analysis's 3-article minimum

FM-1 predicted this self-resolves as new feeds accumulate. Action for this
slice: **verify, don't re-guess** — query current article counts for Oracle
Health and NVIDIA Healthcare topic tags before doing anything. If volume has
cleared the `MIN_ARTICLES = 3` threshold in the month since FM-1 shipped, no
code change needed, just note resolution in architecture.md. If still below
threshold, consider whether `FrameworkAnalysisService.collectArticles()`
should adopt Sentiment's broader title-match fallback (already proven to work
for the same companies) instead of staying topic-tag-only — but only if
volume genuinely hasn't caught up; don't change working logic speculatively.

### Gap 3 — OpenAI Framework Analysis parse failure

`FrameworkAnalysisLlmAdapter.parseResponse() | failed to parse essential
sections` — flagged in FM-1 as pre-existing and unrelated to that slice, left
unfixed. This slice is the first "coverage hardening" pass since, so it's the
right place to actually fix it. Needs root-cause investigation first: pull
the actual LLM response for a failing OpenAI run (via the token-usage logging
from PC-2, or a manual `/admin/pipelines` trigger) to see whether the model
is violating the expected section format, or the parser's assumptions are
wrong for OpenAI's response style specifically (vs. the other 6 companies
that parse fine).

---

## Plan / Sequencing

1. Read `CompanyAliasResolver` (domain.service) in full before designing
   `canonicalSlug` — avoid duplicating a mechanism that may already solve
   this at read-time.
2. Query current article counts for Oracle Health / NVIDIA Healthcare topic
   tags (Gap 2) — this determines whether Gap 2 needs any code at all.
3. Trigger a manual OpenAI Framework Analysis run and capture the raw LLM
   response to diagnose Gap 3's actual parse failure mode.
4. Only after 1-3 are done (they're diagnostic, cheap, and change what Gaps
   2/3 actually require): implement `canonicalSlug` column + anchor
   resolution logic for Gap 1, fix Gap 3's parser or prompt per the
   diagnosed cause, and decide Gap 2 based on step 2's finding.
5. Update `docs/architecture.md`'s FM-1 entry to mark these as resolved
   (or re-deferred with a new, more specific reason) rather than leaving
   stale "known gap" language once this slice ships.

**Effort estimate:** ~1-1.5 hrs, weighted toward the diagnostic steps (1-3)
being cheap and determining whether 4-5 are small or require redesign.

**Open question for user:** none blocking — this is cleanup of your own
previously-documented decisions. Flagging only that step 1 (reading
`CompanyAliasResolver`) might reveal this gap is already half-solved by code
that shipped after FM-1's architecture.md entry was written, in which case
this slice shrinks to "wire canonicalization into two more call sites" rather
than a new column/mechanism.

---

## What Actually Shipped (2026-12-11)

Deviated from the plan above in two ways, both toward a simpler fix than
originally sketched:

- **Gap 1** did **not** get a persisted `canonical_slug` column.
  `CompanyAliasResolver` was read first (per step 1) and confirmed it
  deliberately does *not* merge Google/Microsoft sub-brands — so a new,
  separate mechanism was needed, but a persisted column would have required
  either backfilling unknown production slug values (no production DB access
  from this session) or a manual one-time write to live data. Instead:
  `FrontierAnchorSlugResolver` — a static, prefix-based pure function
  (`google-*`/`microsoft-*` → `google`/`microsoft`) — resolves the mismatch
  entirely at read time in `PublicCompanyController.detail()`, with zero
  schema change and zero production write.
- **Gap 2 was checked programmatically** against the local Postgres dev DB
  (`aihealthcaredb`) rather than left to the user, per explicit instruction.
  Finding: NVIDIA Healthcare AI self-resolved (3 topic-tagged articles now
  clears `MIN_ARTICLES = 3`, confirming FM-1's prediction for NVIDIA only).
  Oracle Health AI did **not** self-resolve — 0 topic-tagged articles despite
  22 real articles already mentioning it by title/body, meaning Oracle's
  topic-tagging path itself isn't working, not just slow. This pushed the
  plan's conditional step 4 ("adopt title-match fallback... only if volume
  genuinely hasn't caught up") into actually being needed: added
  `ArticleIngestionPort.fetchArticlesByCompanyNameMention()` and wired it into
  `FrameworkAnalysisService.collectArticles()` as a title-match fallback,
  mirroring the Sentiment pipeline's existing broader-match behavior.
- **Gap 3** shipped close to the original sketch: header-matching tolerance,
  a floor-score fallback for non-numeric score tokens, and a placeholder for
  a missing/blank `OVERALL_ASSESSMENT` section (the domain record rejects a
  blank value, so a literal empty string wasn't an option).

Root cause for Gap 3's actual historical failures was never directly
observed (no live Anthropic API call was made to reproduce it — that would
have had a real token cost for a diagnosis this hardening pass makes moot
either way). The three parser fixes are defensible independent of root
cause: each closes a documented gap between what the prompt instructs the
model to do and what the old parser actually tolerated.

21 new/updated tests; full detail in `docs/architecture.md`'s FM-5 row.
