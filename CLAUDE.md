# AIHealthcare — Claude Code Project Memory

## What This Project Is
A Spring Boot application that scrapes AI-in-Healthcare articles from the web weekly,
summarizes them with Spring AI, and produces a formatted newsletter draft with attributed sources.

See @docs/architecture.md for full package layout and design decisions. Note: this is a
single-module Maven project (one `pom.xml`, no `<modules>` block) — `domain`/`application`/
`infrastructure`/`web`/`api` are Java packages, not Maven modules. Don't pass `-pl <name>`
to `mvn`; run plain `mvn <goal>` from the repo root.
See @docs/CONVENTIONS.md for all coding rules (logging, loops, records, class headers).

---

## LLM Behavioral Guidelines
> Adapted from [Karpathy guidelines](CLAUDE_karpathy.md). These complement the project-specific conventions below.

### Think Before Coding
- State assumptions explicitly. If uncertain, ask before implementing.
- If multiple interpretations exist, present them — don't pick silently.
- If a simpler approach exists, say so. Push back when warranted.

### Simplicity First
- No features beyond what was asked. No abstractions for single-use code.
- No "flexibility" or "configurability" that wasn't requested.
- If you write 200 lines and it could be 50, rewrite it.

welinkedInRules.md for all LinkedIn post and newsletter formatting rules,
including: NO API CHARGES constraint, Anti-Slop lint requirement, combined output
file format, First Comment link order, Data Provenance format, and known conflicts.

---

## ROI Pages — UX Decisions (2026-11-30)

### Page explanation headers
Both ROI pages use **Pattern A** (always-visible `<div class="mb-6">` with `<h1>` + `<p class="text-sm text-on-surface-muted mt-1">`), matching the liability-registry pattern. Upgrade to Pattern B (Alpine.js collapsible, like claim-tracker) only when the explanation grows to 4+ paragraphs or a methodology page is added.

### ROI Watch (`/dashboard/roi`) — client-side pill filter
Summary pills are `<button data-filter="...">` elements. Clicking a verdict pill filters company cards client-side (vanilla JS, no server roundtrip). Multi-select (OR logic). Zero-count pills are disabled with `opacity-40 cursor-not-allowed`. Active pill state uses `data-active="true"` + CSS outline (not Tailwind — avoids purge). `data-verdicts` attribute on each company card drives the filter. "No companies match" empty-state shown when filter yields nothing.

### ROI Evidence Store (`/admin/roi-evidence`) — badge filter links
Measurement, Confidence, and Evidence Type badges in the claims table are `<a>` tags linking to `?selectedX=VALUE`. Reuses the existing server-side filter machinery. A fifth Measurement Type dropdown was added to the filter bar. Segment and Use Case remain dropdown-only (no badge in table).

### Local vs EC2 data gap
ROI Watch (`frontier_claims` COST/OUTCOME types) is populated by the LLM classifier pipeline — not seeded. Local DB will always be empty until the Claim Classifier is manually triggered via `/admin/pipelines`. ROI Evidence Store seed data (44 sources, 41 claims) requires `data.sql` to have run against the local DB after ROI-2 schema was applied.

---

## What NOT to Do
- Do not add auth/security until explicitly requested.
- Do not modify `openapi.yaml` without confirming the change first.
- Do not place business logic in controllers or adapters.
- Do not use `@Autowired` field injection — constructor injection only.
- Do not put outbound port interfaces in `infrastructure` packages — they belong in `domain.port.outbound`.
- Do not use `com.aihealthcare.*` as the base package — all code uses `com.wgblackmon.aihealthcare.*`.
