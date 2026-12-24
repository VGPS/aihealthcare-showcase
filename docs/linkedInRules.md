# LinkedIn Post and Newsletter Rules — AIHealthcare / BigSkyLabs

> Referenced by CLAUDE.md. All LinkedIn drafting must follow these rules exactly.
> Last updated: 2026-11-28 | Extracted from CLAUDE.md LinkedIn Group Post Convention.

---

## API Cost Rule (HIGHEST PRIORITY)

**NO API CHARGES shall be incurred when generating LinkedIn post or newsletter content**
unless explicitly overridden by the user in the prompt. This means:

- Use `WebSearch` (Claude Code built-in tool) for current-week sourcing — no cost.
- Do NOT call Perplexity, Anthropic, OpenAI, or Gemini APIs to generate body content.
- The Anti-Slop lint check (see below) is deterministic/zero-LLM — always safe to run.
- Applying these rules to `/dashboard/social` is **deferred** — the agent prompt
  (`social-post-agent.txt`) cannot absorb full rule set without increasing per-generation
  token cost. Revisit only when user explicitly overrides the NO API CHARGES rule.

---

## Anti-Slop Lint Requirement

All generated Post and Newsletter body content **must be run through the SlopLinter
before the output file is written.** Use `lintWiki()` mode (7 rules) — not `lint()` —
because newsletter and post content uses prose/URL attribution, not `[S#]` citation tags.

**Pass criteria:** score >= 80 AND zero BLOCK findings.

**Known structural conflict — Rule 8 (em-dash-heavy):**
The required Data Provenance format `Source description — Anchor text (URL)` uses em-dashes
as structural separators. The linter counts all em-dashes, so newsletters will always
trigger a Rule 8 WARN. This is accepted and documented here. It does not constitute a
failure — Rule 8 is WARN severity, not BLOCK.

**Complete banned phrase list (Rule 1 — BLOCK):**
delve, delving, tapestry, navigate the complexities, in today's rapidly evolving,
ever-evolving, game-changer, game-changing, revolutionize, revolutionizing, transformative,
paradigm shift, unlock the potential, unleash, harness the power, it's important to note,
it is worth noting, it's worth mentioning, notably, importantly, in conclusion, in summary,
overall, ultimately, at the end of the day, plays a crucial role, plays a pivotal role,
crucial, pivotal, vital, robust, seamless, seamlessly, cutting-edge, state-of-the-art,
leverage, synergy, holistic, multifaceted, a testament to, stands as, serves as a,
not only, moreover, furthermore, additionally, embark, foster

---

## Output File Format

### Combined output files (new standard as of 2026-11-15)

All 3 options go in **one combined file** per content type:
- `C:/workspaces/MiscFiles/linkedin-posts/text/YYYY-MM-DD-<slug>-newsletter.txt` — all 3 newsletter options
- `C:/workspaces/MiscFiles/linkedin-posts/text/YYYY-MM-DD-<slug>-post.txt` — all 3 post options

Each combined file must begin with:
1. A header block naming the pipeline processes used to produce the content
2. A lint results summary showing PASS/WARN/BLOCK status for each option
3. Options clearly delimited with `=====` separators

Each option must be independently pasteable (under 8,000 characters for newsletters).

**Previous rule (superseded):** Each option in its own file (`-option-a.txt`, etc.).
The combined-file format replaces this.

---

## Feed Post Rules

### First Comment — required content and ORDER

**Reordered 2026-12-21** — "More from the app" now leads instead of the subscribe pitch, and
an **"App Data" field** (added same day) leads *that*, so the very first thing a viewer sees
is a link to the live page the attached screenshot illustrates.
**Every link below is its own distinct line**, format `<Feature>: <URL>` — never merge
two links onto one line.

1. **"App Data" field FIRST — permanent, conditional entry.** A single line,
   `App Data: <Title> — <URL>`, linking to the exact public page this post's mandatory
   Playwright screenshot (see Public Page Deep Links rule above) illustrates — e.g.
   `App Data: AI Healthcare Intelligence Workforce Displacement Watch — https://app.bigskylabs.ai/workforce-displacement`.
   This is a standing field in every post's First Comment template, but it only **displays**
   when this post actually has a screenshotted/illustrated reference page. If the topic has
   no matching public page (no screenshot was captured), omit the field entirely — do not
   leave a blank placeholder line.
2. **"More from the app" block SECOND** — 3 rotating links per the Public Page Directory
   Footer rule below, each on its own line, format `<Feature>: <URL>`.
   Skip any entry here that duplicates the App Data link above (see duplicate-link guard
   below).
3. **Subscribe links THIRD, each on its own line:**
   `Free weekly AI Healthcare Intelligence digest: https://app.bigskylabs.ai/register`
   `Subscribe to the LinkedIn Newsletter: https://www.linkedin.com/newsletters/ai-in-healthcare-intel-7514083468184805377/`

No exceptions. This applies to every feed post and every group post.

### Post Body rules

- **Never put a URL in the Post Body.** LinkedIn suppresses reach for posts containing URLs.
- **Include the positioning statement verbatim** somewhere in the Post Body:
  *"AI in healthcare is history being written right now. I'm building the archive. Everything updates daily."*
- **Include a pointer to the First Comment** near the end of the body, before the optional
  closing question: `👉 Link in the first comment.`
- **No hashtags in the Post Body** (clarified 2026-12-21) — hashtags are a documented
  mechanism for Newsletters only (structured field + body hashtags, see Newsletter Hashtags
  rule below). Feed Posts have no hashtag field and real posted precedent doesn't use them;
  don't add them.
- **Optional closing discussion question** after the First Comment pointer — a deliberate
  comment-driving hook (e.g. "Should X count as Y, or is it Z?"). Writer's discretion, not a
  required template field — use it for debate-style options, skip it for others.
- If the post references a specific app feature or page, the link to that feature goes
  in the First Comment — not the body.

### Post template — 4-part structure

Every feed post draft must use this exact structure:

```
===== POST BODY =====
[content]

===== FIRST COMMENT =====
[App Data field first — "App Data: <Title> — <URL>" — ONLY if this post has a
 screenshotted/illustrated reference page; omit entirely otherwise]
[More from the app block second — each feature on its own line, "<Feature>: <URL>"]
[Subscribe links third — digest and LinkedIn Newsletter, each on its own line]

===== POSTING INSTRUCTIONS =====
[1-2 groups max per sitting, 5-10 min delay before First Comment]

===== STRATEGY NOTES =====
[Data Provenance with links, Group Relevance, viral potential notes]
```

### Data Provenance and Group Relevance

Every generated Post option must include both:
- **Data Provenance** — links to source articles/studies in the Strategy Notes section
  (not in the post body). Format: `Source description — URL`
- **Group Relevance** — one sentence describing the target professional audience.

### Publishing Cadence

- **The 3 drafted options are alternatives, not a sequence.** Pick ONE per publishing
  cycle. They are designed for rotation across weeks or A/B testing over time — not
  simultaneous posting.
- **Maximum 1 feed post per day.** LinkedIn's algorithm suppresses accounts that
  over-post. Multiple posts in one day compete for the same audience slot — reach is
  throttled, not multiplied. Best practice is 3–5 feed posts per week total.
- **Rotation strategy for a 3-option batch:** post Option A this week, Option B the
  following week if the story remains relevant, hold Option C as a reserve. Compare
  engagement across weeks to identify which angle performs best with your audience.

### Pacing (anti-spam discipline)

- Post to no more than **1–2 groups per sitting.**
- Rapid cross-posting across many groups triggered LinkedIn spam-detection (2026-10-29).
  Do not draft/post an 8-group burst in one sitting again.
- Wait **5–10 minutes** after publishing before pasting the First Comment.
  Do not paste it instantly.

### File naming

Feed post drafts: `<group_slug>_option<N>_<YYYY-MM-DD>.txt`
Combined post file: `YYYY-MM-DD-<slug>-post.txt`
Unposted drafts: `C:/workspaces/MiscFiles/linkedin-posts/text/`
Posted drafts: move to `C:/workspaces/MiscFiles/linkedin-posts/posted/` with `STATUS: POSTED`, strip Posting Instructions.

---

## Newsletter (Long-Form Article) Rules

### Publishing Cadence

- **The 3 drafted options are alternatives, not a sequence.** Pick ONE per publishing
  cycle. They are designed for rotation across weeks or A/B testing over time — not
  simultaneous posting.
- **Maximum 1 newsletter edition per day** — LinkedIn enforces a minimum interval between
  editions (generally 24 hours). Subscribers receive a notification for each edition;
  multiple editions in one day generates unsubscribes.
- **Best practice cadence: weekly or bi-weekly.** Use Option A one week, Option B the
  following week if the story remains relevant, hold Option C as a reserve.

### Format

- Plain `.txt` files — LinkedIn Newsletter composer is a WYSIWYG editor that does not
  render pasted HTML. Raw HTML pastes as literal text.
- Bold section headings and hyperlink Data Provenance sources **manually** in the LinkedIn
  editor toolbar after pasting.
- **Maximum 8,000 characters per option.** Verify with `wc -c` before pasting.
- Each newsletter option must be independently pasteable from the combined file.

### Links in newsletters

- **Links go directly in the newsletter body** — LinkedIn does not suppress long-form
  article reach for containing URLs.
- Do NOT use a "First Comment" section for links in newsletters.
- Do NOT include `👉 Links in the first comment.` in the newsletter body.
- Place these links at the **bottom** of the pasteable body, after the hashtags and the
  `---` separator, in this order (**reordered 2026-12-21** — "More from the app" leads,
  Data Provenance now trails at the very bottom instead of living earlier in the body).
  **Every link is its own distinct line**, format `<Feature>: <URL>` — never merge two
  links onto one line:
  1. "More from the app" block FIRST — 3 rotating links per the Public Page Directory
     Footer rule below, each on its own line.
  2. **Subscribe links SECOND, each on its own line:**
     `Free weekly AI Healthcare Intelligence digest: https://app.bigskylabs.ai/register`
     `Subscribe to the LinkedIn Newsletter: https://www.linkedin.com/newsletters/ai-in-healthcare-intel-7514083468184805377/`
  3. **Data Provenance THIRD, at the very bottom of the footer** — see Data Provenance
     rule below. It is still part of the pasteable body and counts toward the 8,000-char cap.

### Hashtags

LinkedIn newsletters have two distinct hashtag mechanisms:

**1. Structured hashtag field (max 3)** — LinkedIn's dedicated tag field shown at publish
time. These carry the most algorithmic weight for discovery. Choose the 3 most important
tags for this field. Add these to the EDITING NOTES block so the publisher knows which
3 to enter.

**2. Body hashtags (3–5)** — Hashtags written directly in the article body are clickable
and serve as reader-facing signals, but carry less algorithmic weight than the structured
field. Add these at the bottom of the pasteable body, immediately above the `---` footer
separator.

Always include `#AIHealthcare` in both locations. Add others relevant to the specific content.

```
#AIHealthcare #HealthcareAI #PatientSafety #AILiability #HealthcareLaw

---

More from the app:
Claims Methodology (vendor hype vs. reality): https://app.bigskylabs.ai/claims/methodology
Wiki Reversal Watch (AI claims that got walked back): https://app.bigskylabs.ai/wiki/contradictions
Trend Analysis (rising/fading this week): https://app.bigskylabs.ai/trends

Free weekly AI Healthcare Intelligence digest: https://app.bigskylabs.ai/register
Subscribe to the LinkedIn Newsletter: https://www.linkedin.com/newsletters/ai-in-healthcare-intel-7514083468184805377/

Source description — Anchor text (URL)
Source description — Anchor text (URL)
```

The EDITING NOTES block must specify the 3 structured field tags separately:

```
===== EDITING NOTES (NOT FOR PASTING) =====
Hyperlink each Data Provenance anchor text to its URL in the LinkedIn Newsletter
editor after pasting.

Structured hashtag field (enter at publish time, max 3): #AIHealthcare #AILiability #PatientSafety

Group Relevance: [audience note]
```

### Data Provenance — required format

Every newsletter option must include a Data Provenance section, placed at the **very bottom
of the pasteable body** — after the "More from the app" block and the subscribe links (see
Links in newsletters above). Format each entry as:

```
Source description — Anchor text (URL)
```

The URL is visible in the `.txt` file so it can be hyperlinked manually in the LinkedIn
WYSIWYG editor. This applies to every newsletter option in every batch.
The hyperlink instruction belongs in the EDITING NOTES block (see below), not the pasteable body.

**Data Provenance is part of the pasteable body and counts toward the 8,000-char cap.**
External source URLs (news articles, studies) are often long and can push an option over the
cap on their own. When a Data Provenance URL is long enough to risk the cap:

- **Shorten it** using TinyURL's free, no-signup legacy endpoint — zero cost, no API key:
  `curl "http://tinyurl.com/api-create.php?url=<long-URL>"` returns a short redirect URL.
  **Verify it actually redirects to the right page** (`curl -I <short-url>`, check the
  `location` header) before using it — never paste an unverified short link.
- Only shorten **external source URLs** this way. Never shorten the app's own
  `https://app.bigskylabs.ai/...` links, the LinkedIn Newsletter subscribe link, or any link
  in "More from the app" — those stay as full, recognizable, branded URLs.
- Note the original full URL in the EDITING NOTES block (not pasteable) alongside the short
  link, so the source is still auditable later even though the pasteable line only shows the
  short form.

### EDITING NOTES block — not pasteable

Each newsletter option must end with a clearly-marked block containing editor instructions
and audience metadata. This block is **NOT** part of the pasteable newsletter content.

```
===== EDITING NOTES (NOT FOR PASTING) =====
Hyperlink each Data Provenance anchor text to its URL in the LinkedIn Newsletter
editor after pasting.

Group Relevance: [one sentence describing the target professional audience]
```

Group Relevance is strategy metadata for the publisher — it is never pasted into LinkedIn.

### File naming

Combined newsletter file: `YYYY-MM-DD-<slug>-newsletter.txt`

---

## Subscriber Email Rules

Subscriber emails are **lightly-formatted HTML files** (`.html` extension):
- Inline CSS only — no `<style>` blocks.
- Structure: dark navy header bar (`#1a1a2e`), Georgia serif body, anchor-text hyperlinks,
  positioning statement in a left-border blockquote, sign-off, footer with LinkedIn
  Newsletter subscribe link.
- Reference `C:/workspaces/MiscFiles/linkedin-posts/text/2026-11-09-subscriber-email-app-invite.html` as the
  established template.

---

## Content Rules (all post and newsletter types)

- **Never put a link (URL) in a Feed Post Body.** Only in First Comment.
- **Positioning statement** must appear verbatim in every Post Body:
  *"AI in healthcare is history being written right now. I'm building the archive. Everything updates daily."*
- **Every generated option must include Data Provenance and Group Relevance.** No exceptions.
- **Newsletter articles:** all links in the body — no First Comment for links.
- **Feed posts:** all links in the First Comment — no links in the body.

---

## Public Page Deep Links + Screenshot Illustration (MANDATORY)

When the topic of a Post or Newsletter is relevant to one of the app's publicly accessible
pages, you **MUST**:

1. **Include a full URL deep link** to the relevant page so the reader can view the live data.
   Use the production URL (`https://app.bigskylabs.ai/...`), not localhost.

2. **Capture a Playwright screenshot** of the page and include it with the Post as an
   illustration image. The screenshot must show **current data** — navigate to the page and
   screenshot it live.

3. **Exception:** If the prompt includes a no-tokens-spent or NO API CHARGES instruction,
   the screenshot may show whatever data is currently displayed (no pipeline refresh needed),
   but you must still capture it live from the running app — do not reuse old screenshots.

**Where to place the link:**
- **Feed Posts:** The deep link goes in the **First Comment**, as the **"App Data" field —
  now FIRST** in the comment (reordered 2026-12-21; see First Comment order above), labeled
  `App Data: <Title> — <URL>` so it leads the viewer straight to the live page the attached
  screenshot illustrates. Never in the post body — LinkedIn suppresses reach for body URLs.
- **Newsletters:** The deep link goes **directly in the newsletter body** as a hyperlinked
  anchor (newsletters allow inline URLs without reach penalty).

**Where to save the screenshot:**
- Save to `C:/workspaces/MiscFiles/linkedin-posts/shots/YYYY-MM-DD-<slug>.png`
- Reference the screenshot filename in the POSTING INSTRUCTIONS or EDITING NOTES block so
  the publisher knows which image to attach.

**Screenshot Cropping (MANDATORY):**
All screenshots saved to `C:/workspaces/MiscFiles/linkedin-posts/shots/` **must be cropped to 1200x628 pixels**
(LinkedIn's optimal 1.91:1 landscape ratio) before being considered ready for posting.

- Use Pillow (`PIL.Image`) to crop and resize after Playwright capture.
- Crop from the **top** of the full-page screenshot (the header/nav/above-fold data is the
  most visually useful region). Take a horizontal slice at the image's full width, with
  height = `width / 1.91`, then resize the result to exactly 1200x628 using `LANCZOS`.
- This step is **not optional.** The publisher should never have to crop manually. Every
  screenshot in `shots/` must already be at 1200x628 when the output files reference it.
- LinkedIn does not provide a pop-out/zoom for single-image posts — the image displays at
  a fixed size in the feed card. Cropping to the correct ratio ensures the screenshot fills
  the card cleanly without letterboxing or compression artifacts.

**Public pages eligible for deep linking** (all `permitAll()` — no login required):

| Page | URL | Relevant topics |
|------|-----|-----------------|
| AI Liability Registry | `https://app.bigskylabs.ai/liability` | Lawsuits, FDA actions, patient harm, AI safety |
| Claims Methodology | `https://app.bigskylabs.ai/claims/methodology` | Vendor hype, marketing claims, evidence ratings |
| Claim Tracker | `https://app.bigskylabs.ai/dashboard/claims` | Vendor claims (requires login — link methodology page instead) |
| State Legislation | `https://app.bigskylabs.ai/legislation` | AI regulation, state laws, compliance |
| Company Directory | `https://app.bigskylabs.ai/directory` | AI healthcare companies, market landscape |
| Wiki | `https://app.bigskylabs.ai/wiki` | Longitudinal AI healthcare knowledge base |
| Wiki Contradictions | `https://app.bigskylabs.ai/wiki/contradictions` | Reversal watch, vendor claim reversals |
| Trend Analysis | `https://app.bigskylabs.ai/trends` | Rising/fading keywords, market signals |
| Market Digest | `https://app.bigskylabs.ai/dashboard/market` | Daily market news (requires login — omit) |

**Why this rule exists:** Posts and newsletters that discuss a topic without linking the
app's data page are content marketing without a funnel. The deep link gives readers a reason
to visit. The screenshot proves the data exists and shows them what they'll get — it's visual
proof, not just a claim. Every post should drive traffic to the application.

---

## Public Page Directory Footer (MANDATORY — added 2026-12-13)

Every generated Post First Comment and every generated Newsletter option must include a short
"More from the app" directory of 3 public pages, in addition to the required links above
(Newsletter subscribe link, app register link, topic deep link). This is separate from the
topic-specific deep link rule above — it surfaces the app's breadth, not just the one page
relevant to this week's story.

**Ground truth:** only pages actually in `SecurityConfig`'s `permitAll()` block are eligible —
verify against the live file, not this doc, if it has been a while since last checked.

**The 6-page rotation pool** (selected 2026-12-13 for broad "everyday reader" appeal and
discovery value — narrative/browsable pages over static/institutional ones):

| # | Title | URL |
|---|-------|-----|
| 1 | AI Liability Registry | `https://app.bigskylabs.ai/liability` |
| 2 | Payer AI Litigation Registry | `https://app.bigskylabs.ai/payer-litigation` |
| 3 | Company Directory | `https://app.bigskylabs.ai/directory` |
| 4 | Claims Methodology (vendor hype vs. reality) | `https://app.bigskylabs.ai/claims/methodology` |
| 5 | Wiki Reversal Watch (AI claims that got walked back) | `https://app.bigskylabs.ai/wiki/contradictions` |
| 6 | Trend Analysis (rising/fading this week) | `https://app.bigskylabs.ai/trends` |

**Rotation rule:** show 3 of the 6 per footer, picked by day-of-month parity so the footer
stays skimmable instead of a 6-link wall, while every page still surfaces every other day:

- **Odd day-of-month** → #1, #2, #3 (Liability, Payer Litigation, Directory)
- **Even day-of-month** → #4, #5, #6 (Claims Methodology, Reversal Watch, Trends)

**Duplicate-link guard:** if the post/newsletter's own topic deep link (from the rule above)
is already one of that day's 3 rotated pages, drop it from the footer list and promote the
next unused page in the full 6-item order (wrapping from #6 back to #1) so the footer never
repeats a link the reader already saw higher up.

**Placement (reordered 2026-12-21 — "More from the app" now leads instead of trailing, and
the conditional "App Data" field leads *that* when this post has a screenshotted page):**
- **Feed Posts:** First Comment order is App Data (conditional) → `More from the app:` block →
  subscribe links (see First Comment order above).
- **Newsletters:** lead the bottom-of-body footer with this block, labeled
  `More from the app:`, followed by the subscribe links (app register + Newsletter subscribe
  — see Links in newsletters above). Newsletters allow inline body links freely, so no
  first-comment workaround is needed here.

**Every line in this footer is distinct — never merge two features/links onto one line.**
Format each entry `<Feature>: <URL>` (colon separator, not em-dash).

**Format (both contexts):**
```
More from the app:
<Title>: <URL>
<Title>: <URL>
<Title>: <URL>
```

---

## Pipeline Data Sources (for content generation)

When generating content, use these app pipeline sources in order of recency/relevance.
All are NO API COST (data already harvested by the app's scheduled pipelines):

1. Market Digest (`/dashboard/market`) — daily AI healthcare market news, ranked
2. Deal Signals (`/dashboard/deals`) — M&A, funding, partnership alerts
3. Regulatory Events (`/dashboard/regulatory`) — FDA/CMS actions
4. Trend Detection (`/dashboard/trends`) — rising/fading keyword signals
5. Wiki (`/wiki`) — compiled longitudinal context and contradiction tracking
6. Articles (`/dashboard/news`) — raw harvested articles by topic
7. AI Liability Registry (`/liability`) — structured incident tracker for AI healthcare lawsuits, FDA flags, and sanctions
8. `WebSearch` (Claude Code built-in) — current-week stories, NO API COST

Do NOT call Perplexity, Anthropic, OpenAI, or Gemini APIs for content generation
unless the user explicitly overrides the NO API CHARGES rule in the prompt.
