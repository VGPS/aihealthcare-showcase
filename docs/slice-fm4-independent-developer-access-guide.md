# FM-4: Independent Developer Access Guide

> **Status:** Proposed — not started
> **Created:** 2026-12-11
> **Prerequisite:** FM-3 (explainer page) recommended but not required —
> this page stands alone, FM-3 just gives it something to contrast against
> **Goal:** A public reference page answering "how does an independent
> developer get access to Claude/GPT/Gemini and test them against healthcare
> use cases, and what's actually different about the enterprise deals FM-2
> tracks?" — positioned as a companion to FM-3, not a duplicate.

---

## Motivation

The user asked specifically: "How do independent developers like myself gain
access to their tools and test models?" The honest answer is that API access
itself is *not* the gated part — any developer can sign up for Anthropic,
OpenAI, or Google API access today and build against the same underlying
models health systems use. What's gated is: BAA execution (needed before
touching real PHI, not needed for synthetic/test data), volume pricing,
embedded distribution, and audit/compliance tooling. This page should say
that plainly — it's a differentiator for this app to be the place that
de-mystifies the access question instead of implying frontier models are
locked behind enterprise sales, which they aren't.

This directly serves the app's stated historical-reference mission
(`project_historical_mission` memory) — documenting not just what happened,
but how the technology itself is actually accessed, for readers who are
builders rather than just observers.

---

## Content Outline

1. **What's open today, no contract needed:**
   - Self-serve API signup (Anthropic Console, OpenAI Platform, Google AI
     Studio/Vertex) — same frontier models, pay-as-you-go, no sales call
   - Rate limits and tier levels on self-serve (useful context: this app
     itself runs on self-serve API keys, not an enterprise agreement —
     worth saying so as a concrete example)
   - Using synthetic/de-identified data for healthcare prototyping — no BAA
     required because no real PHI is involved; BAA only becomes necessary
     when real patient data enters the pipeline
2. **What actually requires an enterprise conversation:**
   - A BAA — needed the moment real PHI is in scope, gates on business/
     enterprise tier at all 3 labs
   - Zero-data-retention terms
   - Volume discounts / committed-spend pricing
   - SLAs, dedicated support, audit rights
3. **A practical path for an independent developer building a healthcare-AI
   prototype** (concrete, numbered steps):
   - Start on self-serve API tier with synthetic data
   - Validate the use case and model fit before any procurement conversation
   - Know which gate (BAA vs ZDR vs volume pricing) actually matters for your
     specific use case before approaching a lab's enterprise team
   - Reference this app itself as a worked example (self-serve Anthropic API
     key, admin-only pipelines, OPS-1 failure alerting) — *as much detail as
     the user wants exposed; flag clearly before including real cost figures,
     since some of that lives in CLAUDE.local.md as deal-sensitive*
4. **Cross-link to FM-3** (arrangement types) and FM-2's tracker once it
   exists, framed as "here's what it looks like when an organization
   graduates from self-serve to enterprise."

---

## Implementation

Same shape as FM-3: static Thymeleaf page, no domain/persistence changes.

- New controller method on `FrontierAgreementsController` (from FM-3) or a
  second controller — prefer adding a second `GET` method to the same
  controller if FM-3 ships first, since both pages are the same kind of
  static reference content; avoids a one-method controller class.
- New template: `frontier-developer-access-guide.html`
- Route: `GET /frontier-models/developer-access`

### Testing

Same as FM-3 — one `@WebMvcTest` slice test for 200 + section headings.

---

## Plan / Sequencing

1. Draft content — flag explicitly during drafting whether any real
   cost/usage figures from this app should be included, and if so confirm
   they don't cross into anything marked sale-sensitive in
   `docs/Acquire_notes.md` or `CLAUDE.local.md` before publishing (active
   Acquire.com deal is still open — same caution class that originally
   parked PAY-1).
2. Scaffold controller/template.
3. Cross-link FM-3 ↔ FM-4 both directions once both exist.
4. One MockMvc slice test.

**Effort estimate:** ~30-45 min once content is approved, same cost shape as FM-3.

**Open question for user:** should this page reference AIHealthcare's own
API usage as the worked example (concrete, credible, but exposes operational
detail while the Acquire.com deal is active), or stay fully generic/
third-party? Given the active deal, generic is the safer default unless you
say otherwise.
