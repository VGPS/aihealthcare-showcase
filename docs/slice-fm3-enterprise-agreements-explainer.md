# FM-3: Public Explainer — What's Inside a Frontier-Model Healthcare Enterprise Agreement

> **Status:** Proposed — not started
> **Created:** 2026-12-11
> **Prerequisite:** None (content-only, no schema/pipeline changes)
> **Goal:** A public, static reference page explaining what BAAs,
> zero-data-retention agreements, EHR-embedded/OEM partnerships, compute
> commitments, and on-prem/VPC deployment actually are — and how they differ
> — so readers (health-IT buyers, independent developers, journalists) can
> make sense of the deal terms the FM-2 tracker surfaces.

---

## Motivation

FM-2 will surface *that* a deal happened (BAA executed, EHR embedded,
compute commitment signed) but not *what that means*. Readers unfamiliar
with healthcare-AI procurement won't know why a BAA alone doesn't guarantee
data isn't used for training (that's the ZDR rider's job), or why most
hospitals never sign a frontier-lab contract directly (Epic/Oracle Health
embed the model instead). This page is the glossary/explainer that makes the
tracker legible — same relationship `/claims/methodology` has to
`/dashboard/claims`.

This is pure content — no new domain type, port, or pipeline. It should ship
independently of and before FM-2, since FM-2's tracker is more useful once
this exists to link into.

---

## Content Outline

1. **The five arrangement types** (plain-language definitions, one paragraph each):
   - BAA — HIPAA gate, enterprise-tier only, necessary but not sufficient
   - Zero-Data-Retention agreement — the actual "will my data train the model" answer
   - Compute/consumption commitment — $ volume discount deals (Epic+Microsoft/OpenAI
     via Azure, Epic+Anthropic via Azure, Oracle Health+Cohere/OpenAI)
   - EHR-embedded/OEM partnership — model ships inside the EHR vendor's product;
     now the dominant clinical-workflow distribution path
   - On-prem/VPC/sovereign deployment — model runs inside the customer's own
     cloud tenant (Azure OpenAI in customer tenant, AWS Bedrock in customer VPC)
2. **"Direct contract vs. embedded access" comparison table** — most health
   systems interact with frontier models through their EHR vendor, not a
   direct lab contract; clarify what each path does and doesn't give the
   customer control over (model choice, data terms, audit rights).
3. **Why a BAA ≠ a ZDR agreement** — the single most common point of
   confusion; worth its own callout box.
4. **Cross-links** — into `/directory` (company pages), `/dashboard/deals`
   (once FM-2 ships, filtered to the 4 enterprise-deal types), and
   `/claims/methodology`.
5. **Disclaimer block** (same pattern as `/liability`'s disclaimer, per
   LT-2) — this page describes publicly announced arrangement *types* in
   general terms; it is not legal or procurement advice, and actual contract
   terms are confidential and vary per deal.

---

## Implementation

**No new domain/port/entity.** This is a static Thymeleaf page served by a
thin controller, following the `PrivacyController`/`privacy.html` pattern
(static content, no DB-backed dynamic data) rather than the
`ClaimTrackerController`/`claims-methodology.html` pattern (which pulls live
stats) — there's no live stat to pull yet since FM-2 doesn't exist. Once
FM-2 ships, this page can be revisited to add a live count of tracked
enterprise deals by type, matching how `claims-methodology.html` shows live
verdict counts.

- New controller: `FrontierAgreementsController` → `GET /frontier-models/enterprise-agreements`
- New template: `frontier-agreements-explainer.html`
- Add to Thymeleaf UI table in `docs/architecture.md`
- Add to public nav/footer where other explainer-type pages (`/claims/methodology`,
  `/liability`) are linked

No API surface change needed — purely a web-layer addition.

### Testing

`@WebMvcTest` slice test confirming the page renders 200 and contains the
five section headings. No AI calls, no persistence involved — fast and cheap.

---

## Plan / Sequencing

1. Draft the five explainer sections + comparison table + disclaimer as
   content (writing task, not code — can be done standalone, reviewed by
   user before templating).
2. Scaffold controller + template once content is approved.
3. Add nav/footer link + architecture.md entry.
4. One MockMvc slice test.

**Effort estimate:** ~30-45 min once content is approved (content drafting
itself is the larger of the two costs, not the code).

**Open question for user:** Do you want this written in your own
physician-AI voice per `project_social_post_personal_voice` memory, or kept
neutral/reference-style like `/claims/methodology`? Reference-style is
recommended since this page's job is to be cited/linked, not to persuade.
