# Daily LinkedIn Post Checkup

Run the daily morning data check across all 5 BigSkyLabs data sources. Identify the strongest
narrative hook, generate a LinkedIn-ready infographic HTML + a Post text file + a Newsletter
text file, and open the result for SnagIt screenshot.

## Step 1 — Pull data from all 5 sources

Fetch data from the live app at `https://app.bigskylabs.ai`. If endpoints redirect to login
(authenticated), try the local app at `http://localhost:8080`. If neither is available, tell
the user to start the app first.

Check these sources in this order (same as the content calendar's "5-minute routine"):

1. **Regulatory** — `GET /api/v1/legislation/state-laws` + `GET /dashboard/regulatory` — any new FDA clearances, CMS rules, or legislation changes?
2. **Deal Signals** — `GET /api/v1/deals` — any new M&A, funding, or partnership flagged? Check amounts and counterparties.
3. **Trends** — `GET /api/v1/trends/latest` — check rising/fading columns. Anything moved significantly?
4. **Wiki Contradictions** — `GET /wiki/contradictions` (public) — any new reversals?
5. **Company Directory** — `GET /directory` (public) — any notable new companies or signal changes?
6. **Market Digest** — `GET /api/v1/market-digest/latest` — today's market-moving headlines?

For public pages (`/directory`, `/wiki/contradictions`, `/legislation`), use WebFetch.
For authenticated API endpoints, try curl against localhost.

## Step 2 — Evaluate what's worth posting

Apply the content calendar day-mapping as a starting suggestion:
- **Monday** — Regulatory signal (FDA or CMS angle)
- **Tuesday** — Deal flow pattern (trend across deals, not a single company)
- **Wednesday** — Fading keyword (contrarian angle)
- **Thursday** — Deal flow or trend data point
- **Friday** — Company directory spotlight or reversal watch

But OVERRIDE the day suggestion if a stronger story exists. The deciding factors (in order):
1. **Surprising pattern** — a stat that contradicts conventional wisdom (e.g., "92% convergence")
2. **Quantified trend** — a measurable shift with a before/after (e.g., "+N% in 90 days")
3. **Notable single event** — a major FDA clearance, large funding round (>$50M), M&A deal
4. **Reversal/contradiction** — new evidence contradicting prior consensus (strongest engagement)

If NOTHING has a narrative hook today, say so. Skipping a day is better than a weak post.
The content calendar says 3-4/week, not 7.

## Step 3 — Present findings to user

Report what was found across all sources in a brief summary:
- What's new since yesterday
- Which angle is strongest and why
- Recommended post type (data infographic, text-only, or skip today)

Wait for user approval before generating.

## Step 4 — Generate the infographic

Use the **approved BigSkyLabs infographic template**. The reference implementation is at:
`linkedin-posts/legislation-convergence.html`

### Design spec (LOCKED — do not deviate)

**Page dimensions:** 1400px wide, auto height (landscape, SnagIt-friendly)
**Background:** `#ffffff` (white)
**Font:** Inter (Google Fonts import), weights 400/500/600/700/800
**Layout:** Horizontal flow — left-to-right, then new row. NOT top-down stacking.

**Brand block (top-left, REQUIRED on every infographic):**
- Brand icon: use `src="/images/brand-icon.png"` (absolute path — works when served by the app)
- For the local screenshot copy, use `src="brand-icon.png"` (relative — copy `brand-icon.png` to `linkedin-posts/` if not already there)
- Size: 84×84px, 10px border-radius
- Brand name: "AI in Healthcare" — Inter 27px weight 700, color `#64748b`
- Icon + name in a flex row with 14px gap

**Row 1 — Header:**
- Left: brand block, eyebrow (12px, uppercase, `#94a3b8`, 2.5px letter-spacing), h1 (48px, weight 800, `#0f172a`), subtitle (18px, `#64748b`)
- Right: 2-3 hero stat numbers (48px weight 800) with labels (12px uppercase `#94a3b8`)
- Separated by `border-bottom: 1px solid #e2e8f0`

**Row 2 — Data cards (2-4 cards in a CSS grid row):**
- Card background: `#f8fafc`, border-radius 12px, border `1px solid #e2e8f0`
- Each card has a colored top border (4px) — use blue `#2563eb`, purple `#7c3aed`, cyan `#0891b2`
- Big percentage/number: 52px weight 800, colored to match the top border
- Supporting count: 15px weight 500, `#94a3b8`
- Label: 18px weight 700, `#1e293b`
- Optional progress bar: 10px track `#e2e8f0`, filled with gradient of the card color

**Row 3 — Callout + Quote (2-column grid):**
- Left: callout card — background `#fffbeb`, border-left 4px `#f59e0b`, amber chips (`#fef3c7` bg, `#92400e` text, `1px solid #fde68a`)
- Right: quote card — background `#f8fafc`, border `1px solid #e2e8f0`, quote mark 40px `#cbd5e1`, quote text 18px weight 600 italic `#334155`

**Footer:**
- `border-top: 1px solid #e2e8f0`
- Left: `BigSkyLabs` (16px weight 700, "BigSky" in `#2563eb`, "Labs" in `#94a3b8`)
- Right: source name + URL + date (13px, `#64748b` / `#94a3b8`)

### Adapting the template to different topics

The layout is fixed. What changes per post:
- **Eyebrow text** — the data source name (e.g., "Deal Signal Tracker", "Trend Detection", "Regulatory Monitor")
- **h1 title** — the narrative hook (e.g., "The Series B Gap", "Ambient Documentation Surge")
- **Hero stats** — 2-3 headline numbers relevant to the topic
- **Data cards** — 2-4 cards with the key metrics. Adjust `grid-template-columns` if using 2 or 4 cards instead of 3
- **Callout** — the "so what" insight. Can be a list of entities (state chips, company names) or a single bold statement
- **Quote** — the pull-quote for the LinkedIn post text
- **Footer source** — the relevant app page URL

## Step 5 — Generate the post text file

Save all post content to `linkedin-posts/text/YYYY-MM-DD-{topic-slug}-post.txt`.
The file contains FOUR sections separated by `---` lines. The user copy-pastes from each
section into the appropriate platform.

### Section 1: LINKEDIN POST BODY

Write the LinkedIn post:
- 1-3 punchy lines above the fold (the hook)
- 2-4 lines of data/context
- One closing question or observation
- **ONE link at the very end** — the live infographic page with explanatory text

The link MUST have explanatory text telling the reader what they get when they click.
Format — two lines, pointing-hand emoji + description on line 1, bare URL on line 2:
```
👉 See the full analysis with trend charts, deal signals, and company tracking — updated daily from 57+ sources:
https://app.bigskylabs.ai/insights/YYYY-MM-DD-{topic-slug}.html
```
Adapt the description to match the specific data sources used in that day's infographic.
Do NOT put any other links in the post body — LinkedIn deprioritizes posts with multiple links.

**REQUIRED — "Links in the first comment" pointer (every post, no exceptions):** immediately
after the insights link, add one more pointing-hand line directing readers to the first comment,
since that's where the newsletter subscribe link and other resource links live. This is text
only — no URL — so it does not violate the "one link in the body" rule:
```
👉 Links in the first comment — including my newsletter, the free company directory, and the AI-compiled wiki.
```
This line was missed on the 2026-10-30 post and the user caught it — don't drop it again.

### Section 2: LINKEDIN FIRST COMMENT

Post immediately after publishing. Contains:
1. One-line intro: "This data is pulled daily from BigSkyLabs AI in Healthcare — an intelligence platform tracking 318 companies across 57+ data sources."
2. **LinkedIn Newsletter subscribe link** (REQUIRED, every post, page AND group) — a line like
   "📰 Subscribe to my LinkedIn Newsletter — AI in Healthcare Intel:" followed by the bare URL
   `https://www.linkedin.com/newsletters/ai-in-healthcare-intel-7514083468184805377/` on its own
   line so LinkedIn auto-linkifies it (LinkedIn comments don't support custom anchor-text HTML
   links — a bare URL on its own line is the closest to an "inline link" LinkedIn allows).
3. **Free directory link** — `https://app.bigskylabs.ai/directory` (always — free, no signup)
4. **Free wiki link** — `https://app.bigskylabs.ai/wiki` (always — free, no signup, LLM-compiled knowledge base)
5. **Signup CTA** — `https://app.bigskylabs.ai/pricing` (always last — names the gated features)

**NEVER link to dashboard pages** (`/dashboard/market`, `/dashboard/trends`, `/dashboard/deals`, etc.)
in the first comment. Those pages require login — a new visitor hits a login wall. Always
link to `/pricing` instead and name the features in the link text.

### Section 3: POSTING INSTRUCTIONS

Always include these instructions at the bottom of the file:

```
POSTING INSTRUCTIONS:

1. IMAGE: Attach linkedin-posts/shots/YYYY-MM-DD-{topic-slug}.png

2. LINKEDIN POST BODY: Copy everything above the first "---" line.
   - The insights page link is the ONLY link in the post body.
   - Do NOT put any other links in the post body.

3. LINKEDIN FIRST COMMENT: Post the "FIRST COMMENT" section immediately after publishing.
   - Newsletter subscribe link is first, then /directory (free) and /pricing (signup).
   - No dashboard links — those pages require login.

4. REPLACE existing posts: Delete any earlier version of this post and repost
   with this updated text. The image is unchanged.
```

## Step 5b — Generate the newsletter text file

Save to `linkedin-posts/text/YYYY-MM-DD-{topic-slug}-newsletter.txt` — a single pasteable
LinkedIn Newsletter edition (long-form article), not a sequence of alternative options.
Follow the **Newsletter (Long-Form Article) Rules** in `docs/linkedInRules.md` exactly:

- Plain text, max 8,000 characters (verify with `wc -c`), links go directly in the body
  (no First Comment section for newsletters).
- Must include: Data Provenance (`Source description — Anchor text (URL)`), a deep link to
  the relevant public app page, the positioning statement, body hashtags (3-5, `#AIHealthcare`
  always included), and an `EDITING NOTES (NOT FOR PASTING)` block at the end naming the
  3 structured hashtag-field tags and the Group Relevance audience note.
- End with the app register link and LinkedIn Newsletter subscribe link on their own lines
  after the hashtags and a `---` footer separator.
- Run the SlopLinter (`lintWiki()` mode) before writing the file — score >= 80, zero BLOCK.

### Link rules summary (NEVER violate)

| Destination | Where it appears | Why |
|-------------|-----------------|-----|
| `/insights/YYYY-MM-DD-{slug}.html` | LinkedIn post body (only link) | Public page, no login |
| LinkedIn Newsletter (`linkedin.com/newsletters/ai-in-healthcare-intel-7514083468184805377`) | First comment, every post (page + groups) | Grow newsletter subscribers |
| `/directory` | First comment + CTA bottom row | Public, free, no signup |
| `/wiki` | First comment + CTA card + CTA bottom row | Public, free, no signup |
| `/pricing` | First comment + 3 gated CTA cards + CTA bottom row | Signup funnel |
| `/dashboard/*` | **NOWHERE** | Requires login — dead end for new visitors |

## Step 6 — Screenshot with Playwright

Playwright + Chromium are installed. Take an automatic screenshot — no SnagIt needed.

```bash
npx playwright screenshot \
  --viewport-size="1400,900" \
  --full-page \
  --wait-for-timeout=5000 \
  "file:///C:/workspaces/SpringAIClaude/AIHealthcare/linkedin-posts/YYYY-MM-DD-{topic-slug}.html" \
  "C:/workspaces/SpringAIClaude/AIHealthcare/linkedin-posts/shots/YYYY-MM-DD-{topic-slug}.png"
```

- `--viewport-size="1400,900"` matches the body width
- `--full-page` captures the entire page height
- `--wait-for-timeout=5000` waits 5s for Google Fonts to load
- Timeout the command at 60s (`timeout: 60000`)

After the screenshot:
1. Read the PNG to visually verify it rendered correctly (icon present, no broken layout)
2. Open the PNG for the user: `start "" "<path>.png"`

## Step 7 — Present all copy-paste content to user

Display each section of the post and newsletter text files as separate, clearly labeled
code blocks the user can copy-paste directly into LinkedIn. Format:

1. **IMAGE** — state the file path
2. **LINKEDIN POST BODY** — in a code block (everything above the first `---`)
3. **LINKEDIN FIRST COMMENT** — in a code block
4. **POSTING INSTRUCTIONS** — the numbered checklist
5. **LINKEDIN NEWSLETTER** — the full pasteable newsletter body, in a code block
6. **EDITING NOTES** — structured hashtag field tags + Group Relevance, from the
   newsletter file's `EDITING NOTES` block

The user should be able to copy each block without editing. No placeholder text — every
link and number must be final.

## File naming

All outputs use the same `YYYY-MM-DD-{topic-slug}` convention — date is the differentiator.

**Two copies of the infographic HTML are generated:**

1. **Live hosted copy** (served by the app — this is the version LinkedIn viewers see):
   `application/src/main/resources/static/insights/YYYY-MM-DD-{topic-slug}.html`
   - Uses `src="/images/brand-icon.png"` (absolute path, works when served by Spring Boot)
   - Live URL: `https://app.bigskylabs.ai/insights/YYYY-MM-DD-{topic-slug}.html`
   - `/insights/**` is public (no login required)
   - **MUST be responsive** — LinkedIn traffic is heavily mobile. Key differences from screenshot copy:
     - `<meta name="viewport" content="width=device-width, initial-scale=1"/>`
     - `body { max-width: 1400px; width: 100%; margin: 0 auto; }` (NOT `width: 1400px`)
     - Media queries for `@media (max-width: 900px)` and `@media (max-width: 500px)` to stack cards/columns
   - **MUST include CTA section** between the bottom-row and footer — card grid with
     descriptions explaining what each link offers. Use absolute URLs (`https://app.bigskylabs.ai/...`).
     - **GATED pages (dashboards) MUST link to `/pricing`, NEVER to the dashboard URL.**
       Unauthenticated LinkedIn visitors would hit a login wall.
     Always include these links:
     - 4 CTA cards (2x2 grid): feature descriptions with icon + title + 1-line description.
       - Market Digest → `/pricing` (gated)
       - Trend Detection → `/pricing` (gated)
       - Deal Signals → `/pricing` (gated)
       - AI Healthcare Wiki → `/wiki` (PUBLIC — free, no login)
     - Bottom row: `/directory` (free) + `/wiki` (free) + `/pricing` (signup CTA)
   - Use the CTA section CSS/HTML pattern from the reference infographic:
     `application/src/main/resources/static/insights/2026-09-15-ehr-ai-race.html`

2. **Local screenshot copy** (used only for Playwright screenshot — NO CTA bar):
   `linkedin-posts/YYYY-MM-DD-{topic-slug}.html`
   - Uses `src="brand-icon.png"` (relative path, works with local `file://` URLs)
   - Does NOT include the CTA bar (keeps the screenshot clean for LinkedIn image)
   - Ensure `linkedin-posts/brand-icon.png` exists (copy from `application/src/main/resources/static/images/brand-icon.png` if missing)

- Screenshot PNG: `linkedin-posts/shots/YYYY-MM-DD-{topic-slug}.png`
- Post text: `linkedin-posts/text/YYYY-MM-DD-{topic-slug}-post.txt`

**IMPORTANT:** The live hosted copy must be committed and deployed via `/goremote` before the
LinkedIn post goes live. The live URL won't work until the next deploy.

## Content calendar reference

Full calendar at: `C:\workspaces\SpringAIClaude\market-analysis-v2\LinkedInTemplates\LinkedIn Content Calendar — 2 Weeks.md`

## Standing templates (use when day-mapped topic has no data)

- **New FDA clearance** — 3 things to watch format (coverage path, De Novo vs predicate, competitor count)
- **HuggingFace model observation** — new healthcare LLMs by category
- **Sentiment/risk observation** — distribution across company corpus
- **Company directory spotlight** — free resource framing, link in body OK
- **Wiki reversal/contradiction** — when `/wiki/contradictions` has a genuinely surprising reversal
  (new evidence contradicts prior consensus). Frame as "What the data said then vs. now."
  Link to `/wiki/contradictions` in the post body (it's public). Strongest engagement driver
  when the reversal is counterintuitive. Also works as a platform showcase: "We built an
  AI knowledge base that tracks when its own sources contradict each other."
- **Wiki knowledge base showcase** — total page count, topic breadth, revision depth, provenance
  tracking. Frame as "How we built a self-updating AI knowledge base from 57+ sources."
  Good for positioning the platform as a research tool, not just a newsletter.
