/**
 * Walks every top-level nav menu page as a SUBSCRIBER-tier demo account,
 * screenshots each one, and (if ffmpeg is installed) stitches the
 * screenshots into an MP4 slideshow. Output lives alongside other
 * marketing/social assets in linkedin-posts/, and gets copied manually into
 * application/src/main/resources/static/videos/app-walkthrough.mp4 — the
 * file actually served by the public /tour page — after a successful run.
 *
 * Deliberately NOT the admin account — this captures what a paying
 * SUBSCRIBER sees, since the resulting video is meant for prospects. Keeps
 * its own saved Playwright session (.auth/subscriber.json under this
 * folder) so it's fully self-contained and doesn't depend on the e2e/ test
 * suite. That session file is gitignored (linkedin-posts/misc/slideshow/.auth/
 * in .gitignore) — it holds a live cookie for whatever BASE_URL it was last
 * run against, so it must never be committed. It's a disposable local cache:
 * delete it any time and the script re-logs-in and regenerates it.
 *
 * Page list is hand-maintained from templates/fragments/nav.html — update
 * both together when the nav changes.
 *
 * Usage (run from repo root):
 *   npx playwright install chromium   (one-time, if not already installed)
 *   node linkedin-posts/misc/slideshow/slideshow.js                            # localhost:8080
 *   BASE_URL=https://app.bigskylabs.ai node linkedin-posts/misc/slideshow/slideshow.js
 *   SLIDE_SECONDS=4 node linkedin-posts/misc/slideshow/slideshow.js            # slower pacing
 *
 * Requires SLIDESHOW_EMAIL / SLIDESHOW_PASSWORD in .env (falls back to
 * SLIDESHOW_EMAIL=showcase-subscriber@bigskylabs.ai if unset).
 * ffmpeg is optional — if it's not on PATH, screenshots are still produced
 * and the script prints the ffmpeg command to run manually later.
 *
 * @author  Bill Blackmon
 * @since   2026-09-25
 * @updated 2026-11-16 — synced PAGES against nav.html (added Claim Tracker,
 *          Claims Methodology, Liability Registry, Post Drafts); fixed stale
 *          doc comment (wrong path, wrong account/env vars); fixed the
 *          .gitignore entry for .auth/ which had the wrong path (missing
 *          "misc/") and had never actually been excluding anything —
 *          untracked .auth/admin.json, .auth/subscriber.json, and
 *          frames/concat-list.txt from git as a result
 * @updated 2026-12-13 — added the Enterprise nav group (Data Console only —
 *          the Intelligence link is ADMIN-only per nav.html and stays
 *          excluded like the other admin tooling). Data Console requires
 *          ENTERPRISE tier, which the SUBSCRIBER demo account doesn't have,
 *          so that one page captures under a second session using
 *          E2E_ADMIN_EMAIL/E2E_ADMIN_PASSWORD (already ENTERPRISE-tier per
 *          data.sql, already used for e2e tests) with the admin-only nav
 *          hidden before the screenshot, same pattern as
 *          e2e/capture-roi-watch.js.
 */
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');

try { require('dotenv').config(); } catch (_) {}

const BASE_URL = process.env.BASE_URL || 'http://localhost:8080';
const SLIDE_SECONDS = Number(process.env.SLIDE_SECONDS || 6);
const STORAGE_STATE = path.join(__dirname, '.auth', 'subscriber.json');
const ENTERPRISE_STORAGE_STATE = path.join(__dirname, '.auth', 'enterprise.json');
const FRAMES_DIR = path.join(__dirname, 'frames');
const OUTPUT_DIR = process.env.OUTPUT_DIR || path.join(__dirname, 'output');
const OUTPUT_FILE = path.join(OUTPUT_DIR, 'app-walkthrough.mp4');

// Mirrors templates/fragments/nav.html, in visual left-to-right / dropdown order.
const CAPTIONS = {
  "/enterprise/data": [
    "Enterprise Data Console",
    "Ask for data in plain English or pick a feed. Async export jobs run with live progress, a log tail and a downloadable artifact. Schedules deliver exports by email on a cron."
  ],
  "/dashboard": [
    "Dashboard",
    "One-screen overview: article volume, pipeline runs, evaluation scores and trend charts across every source the platform harvests."
  ],
  "/dashboard/claims": [
    "Frontier Claim Tracker",
    "LLM-extracted claims by AI vendors, each tagged with a verdict (verified, hype, contradicted), a severity and a deployment context, linked to the source article."
  ],
  "/claims/methodology": [
    "Claims Methodology",
    "How claims are extracted and judged: verdict definitions, live counts and the rules behind each label. Public, no login."
  ],
  "/dashboard/roi": [
    "ROI Watch",
    "Longitudinal ROI claims per company: what each vendor said it would deliver, how claims escalated over time, and how much was verified."
  ],
  "/dashboard/deals": [
    "Deal Signals",
    "Funding rounds, acquisitions and partnerships detected from the news, cross-referenced with sentiment, regulatory and framework data."
  ],
  "/dashboard/market": [
    "Market Digest",
    "Daily ranked digest of market-moving AI-in-healthcare news, with affected tickers and impact direction."
  ],
  "/dashboard/market/enrichment": [
    "Market Enrichment",
    "Price and guidance context attached to each digest entry."
  ],
  "/dashboard/market/history": [
    "Market History",
    "Browse any past digest by date range."
  ],
  "/dashboard/news": [
    "News Listing",
    "Every harvested article grouped by topic, with a three-sentence AI summary per topic."
  ],
  "/dashboard/trends/history": [
    "Trend History",
    "Multi-line chart of how keyword momentum moved week over week."
  ],
  "/dashboard/trends": [
    "Trends",
    "Weekly keyword analysis: what is rising, fading or new in AI-in-healthcare coverage."
  ],
  "/fda-ai": [
    "FDA AI Devices",
    "The FDA's own list of AI-enabled medical devices, searchable by company, panel, pathway and year. Each device links to its FDA record. Subscriber and above."
  ],
  "/feeds": [
    "Registry Feeds",
    "Atom feeds for the liability, payer litigation and workforce registries. Create a personal feed link to follow new records in your own reader. Subscriber and above."
  ],
  "/research/ai-search": [
    "AI Search",
    "Ask a question and pick the models to query: Claude, GPT, Gemini, Perplexity, Perplexity Deep Research or Amazon/AWS. Each returns an independent cited answer from the article archive."
  ],
  "/dashboard/search": [
    "Find Articles",
    "Multi-field search over the archive by keyword, source, topic and date."
  ],
  "/dashboard/frameworks": [
    "Framework Analysis",
    "Six-dimension LLM scoring of each frontier-model company, shown as a radar chart."
  ],
  "/research/intel": [
    "Intel Reports",
    "Generated intelligence reports on companies and themes, with citations."
  ],
  "/research/runs": [
    "Research Runs",
    "Audit trail of every research run: query, mode, sources and citations."
  ],
  "/research/vendors": [
    "Vendor Compare",
    "Side-by-side vendor assessment: strengths, weaknesses and relevance."
  ],
  "/dashboard/legal": [
    "Legal Timeline",
    "Legal articles, regulatory events and payer litigation merged into one chronological view."
  ],
  "/dashboard/legal/trends": [
    "Legal Trends",
    "Which legal themes are growing: privacy, liability, payer denials."
  ],
  "/dashboard/regulatory": [
    "Regulatory Alerts",
    "FDA 510(k) and De Novo clearances plus CMS rules, matched against subscriber watchlists."
  ],
  "/legislation": [
    "State Legislation",
    "Searchable registry of state AI-in-healthcare laws with sources and change tracking."
  ],
  "/liability": [
    "AI Liability Registry",
    "Public registry of AI harm and liability incidents, from court filings and from FDA MAUDE device reports that need no lawsuit. A floor, not a ceiling."
  ],
  "/payer-litigation": [
    "Payer Litigation",
    "Cases over insurer and utilization-review AI, such as nH Predict and PxDx denials, with status and defendant type."
  ],
  "/workforce-displacement": [
    "Workforce Displacement",
    "Layoffs, offshoring and AI-automation job cuts, each linked to its sources. H-1B filing data from the Department of Labor adds neutral context."
  ],
  "/dashboard/clinical-trials": [
    "Clinical Trials",
    "AI clinical trials being tracked."
  ],
  "/dashboard/companies": [
    "Companies",
    "Company discovery results awaiting review."
  ],
  "/directory": [
    "Company Directory",
    "Public directory of AI healthcare companies with sector filters, signal scores and sourced profiles."
  ],
  "/dashboard/relationships": [
    "Relationships",
    "Company relationship graph: partnerships, investments and acquisitions, with evidence articles."
  ],
  "/dashboard/risk": [
    "Sentiment and Risk",
    "LLM sentiment and risk scoring per company, built from recent coverage."
  ],
  "/wiki": [
    "Wiki",
    "A knowledge base compiled by an LLM from the archive. Every live page cites a source article with real text and shows how it was checked."
  ],
  "/wiki/contradictions": [
    "Reversal Watch",
    "Where new reporting contradicts an earlier claim, both versions are shown side by side with their sources."
  ],
  "/dashboard/social": [
    "Social Posts",
    "Generates LinkedIn and Facebook posts from the market digest."
  ],
  "/dashboard/social/drafts": [
    "Post Drafts",
    "Saved drafts ready to edit and publish."
  ],
  "/dashboard/weekly-roundup": [
    "Weekly Roundup",
    "A weekly narrative of the biggest stories."
  ],
  "/about": [
    "About",
    "What the platform is and how it is built."
  ],
  "/notes": [
    "Notes",
    "Analyst notes and release notes."
  ],
  "/pricing": [
    "Pricing",
    "Tier comparison with Stripe checkout."
  ],
  "/watchlist": [
    "Watchlist",
    "Track companies, keywords and topics; matches surface from every harvest."
  ],
  "/developer": [
    "Developer",
    "API keys and REST documentation."
  ],
  "/profile": [
    "Profile",
    "Tier, usage meter and billing portal."
  ],
  "/settings/webhooks": [
    "Webhooks",
    "Push alerts to your own systems."
  ]
};

CAPTIONS['/directory/oracle-health'] = ['Company Profile with H-1B Filing Activity', 'A sourced company profile with clickable citations. The H-1B panel shows Department of Labor filing counts as neutral context, not as a displacement claim.'];
CAPTIONS['/wiki/community-health-network-oracle-health-digital-chief'] = ['Wiki Page with Source Check', 'Each wiki page names its source article and states how it was checked: grounded in the source, or beyond it. Pages that cannot be traced to a real article are removed.'];

const PAGES = [
    // Enterprise group is leftmost in nav (ENTERPRISE tier or ADMIN only).
    // Data Console is the only customer-facing page in this group — the
    // Intelligence link is ADMIN-only and stays excluded, same as the other
    // admin tooling below. Captured under the E2E admin account (see
    // ensureEnterpriseLoggedIn) since the SUBSCRIBER demo account isn't
    // ENTERPRISE-tier.
    { group: 'Enterprise', label: 'Data Console', path: '/enterprise/data', account: 'enterprise' },

    { group: 'Dashboard', label: 'Dashboard', path: '/dashboard' },

    { group: 'Content', label: 'Claim Tracker', path: '/dashboard/claims' },
    { group: 'Content', label: 'ROI Watch', path: '/dashboard/roi' },
    { group: 'Content', label: 'Claims Methodology', path: '/claims/methodology' },
    { group: 'Content', label: 'Deal Signals', path: '/dashboard/deals' },
    { group: 'Content', label: 'Market Digest', path: '/dashboard/market' },
    { group: 'Content', label: 'Market Enrichment', path: '/dashboard/market/enrichment' },
    { group: 'Content', label: 'Market History', path: '/dashboard/market/history' },
    { group: 'Content', label: 'News Listing', path: '/dashboard/news' },
    { group: 'Content', label: 'Trend History', path: '/dashboard/trends/history' },
    { group: 'Content', label: 'Trends', path: '/dashboard/trends' },
    { group: 'Content', label: 'FDA AI Devices', path: '/fda-ai' },
    { group: 'Content', label: 'Registry Feeds', path: '/feeds' },

    { group: 'Research', label: 'AI Search', path: '/research/ai-search' },
    { group: 'Research', label: 'Find Articles', path: '/dashboard/search' },
    { group: 'Research', label: 'Framework Analysis', path: '/dashboard/frameworks' },
    { group: 'Research', label: 'Intel Reports', path: '/research/intel' },
    { group: 'Research', label: 'Research Runs', path: '/research/runs' },
    { group: 'Research', label: 'Vendor Compare', path: '/research/vendors' },

    { group: 'Legal', label: 'Legal Timeline', path: '/dashboard/legal' },
    { group: 'Legal', label: 'Legal Trends', path: '/dashboard/legal/trends' },
    { group: 'Legal', label: 'Regulatory', path: '/dashboard/regulatory' },
    { group: 'Legal', label: 'Legislation', path: '/legislation' },
    { group: 'Legal', label: 'Liability Registry', path: '/liability' },
    { group: 'Legal', label: 'Payer Litigation', path: '/payer-litigation' },
    { group: 'Legal', label: 'Workforce Displacement', path: '/workforce-displacement' },

    { group: 'Reference', label: 'Clinical Trials', path: '/dashboard/clinical-trials' },
    { group: 'Reference', label: 'Companies', path: '/dashboard/companies' },
    { group: 'Reference', label: 'Company Directory', path: '/directory' },
    { group: 'Reference', label: 'Company Profile', path: '/directory/oracle-health' },
    { group: 'Reference', label: 'Relationships', path: '/dashboard/relationships' },
    { group: 'Reference', label: 'Sentiment & Risk', path: '/dashboard/risk' },
    { group: 'Reference', label: 'Wiki', path: '/wiki' },
    { group: 'Reference', label: 'Wiki Page', path: '/wiki/community-health-network-oracle-health-digital-chief' },
    { group: 'Reference', label: 'Reversal Watch', path: '/wiki/contradictions' },

    { group: 'Account', label: 'Social Posts', path: '/dashboard/social' },
    { group: 'Account', label: 'Post Drafts', path: '/dashboard/social/drafts' },
    { group: 'Account', label: 'Weekly Roundup', path: '/dashboard/weekly-roundup' },
    { group: 'Account', label: 'About', path: '/about' },
    { group: 'Account', label: 'Notes', path: '/notes' },
    { group: 'Account', label: 'Pricing', path: '/pricing' },
    { group: 'Account', label: 'Watchlist', path: '/watchlist' },
    { group: 'Account', label: 'Developer', path: '/developer' },
    { group: 'Account', label: 'Profile', path: '/profile' },
    { group: 'Account', label: 'Webhooks', path: '/settings/webhooks' },
    // Admin-only pages (Pipelines, Admin, Newsletter Runs, Document Library,
    // Wiki Gaps, SSO Providers) are intentionally excluded — a SUBSCRIBER
    // account never sees them in nav, and a customer-facing demo shouldn't
    // show internal ops tooling.
];

function slugify(label) {
    return label.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/(^-|-$)/g, '');
}

async function ensureLoggedIn(browser) {
    if (fs.existsSync(STORAGE_STATE)) {
        // Validate the saved session is still alive before trusting it.
        // A stale session causes silent redirects to /login on every page.
        console.log(`Validating saved session: ${STORAGE_STATE}`);
        const ctx = await browser.newContext({ storageState: STORAGE_STATE, viewport: { width: 1920, height: 1080 } });
        const probe = await ctx.newPage();
        await probe.goto(`${BASE_URL}/dashboard`, { waitUntil: 'domcontentloaded' });
        const isLoggedIn = !probe.url().includes('/login');
        await probe.close();
        if (isLoggedIn) {
            console.log('Session still valid — reusing.');
            return ctx;
        }
        console.log('Session expired — logging in fresh...');
        await ctx.close();
        fs.rmSync(STORAGE_STATE, { force: true });
    }

    // Deliberately NOT the admin account — this captures what a paying
    // SUBSCRIBER sees, since the resulting video is meant for prospects.
    const email = process.env.SLIDESHOW_EMAIL || 'showcase-subscriber@bigskylabs.ai';
    const password = process.env.SLIDESHOW_PASSWORD;
    if (!password) {
        throw new Error(
            'No saved session and SLIDESHOW_PASSWORD is not set.\n' +
            'Add SLIDESHOW_PASSWORD=<subscriber password> to your .env file (quote it if it contains "#").'
        );
    }

    console.log('No saved session found — logging in fresh...');
    const context = await browser.newContext({ viewport: { width: 1920, height: 1080 } });
    const page = await context.newPage();
    await page.goto(`${BASE_URL}/login`);
    await page.fill('input[name="username"]', email);
    await page.fill('input[name="password"]', password);
    await page.click('button[type="submit"]');
    await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 10_000 });
    await page.close();

    fs.mkdirSync(path.dirname(STORAGE_STATE), { recursive: true });
    await context.storageState({ path: STORAGE_STATE });
    console.log(`Session saved: ${STORAGE_STATE}`);
    return context;
}

// Logs in as the E2E admin account, which is ENTERPRISE-tier per data.sql —
// needed for the one customer-facing Enterprise page (Data Console) that the
// SUBSCRIBER demo account can't see. Reuses a saved session the same way
// ensureLoggedIn() does for the subscriber account. Returns null (not thrown)
// when credentials aren't configured, so a missing .env entry just skips the
// Enterprise page instead of failing the whole run.
async function ensureEnterpriseLoggedIn(browser) {
    const email = process.env.E2E_ADMIN_EMAIL;
    const password = process.env.E2E_ADMIN_PASSWORD;
    if (!email || !password) {
        console.warn('  E2E_ADMIN_EMAIL/E2E_ADMIN_PASSWORD not set — skipping Enterprise pages.');
        return null;
    }

    if (fs.existsSync(ENTERPRISE_STORAGE_STATE)) {
        console.log(`Validating saved enterprise session: ${ENTERPRISE_STORAGE_STATE}`);
        const ctx = await browser.newContext({ storageState: ENTERPRISE_STORAGE_STATE, viewport: { width: 1920, height: 1080 } });
        const probe = await ctx.newPage();
        await probe.goto(`${BASE_URL}/enterprise/data`, { waitUntil: 'domcontentloaded' });
        const isLoggedIn = !probe.url().includes('/login');
        await probe.close();
        if (isLoggedIn) {
            console.log('Enterprise session still valid — reusing.');
            return ctx;
        }
        console.log('Enterprise session expired — logging in fresh...');
        await ctx.close();
        fs.rmSync(ENTERPRISE_STORAGE_STATE, { force: true });
    }

    console.log('No saved enterprise session found — logging in fresh...');
    const context = await browser.newContext({ viewport: { width: 1920, height: 1080 } });
    const page = await context.newPage();
    await page.goto(`${BASE_URL}/login`);
    await page.fill('input[name="username"]', email);
    await page.fill('input[name="password"]', password);
    await page.click('button[type="submit"]');
    await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 10_000 });
    await page.close();

    fs.mkdirSync(path.dirname(ENTERPRISE_STORAGE_STATE), { recursive: true });
    await context.storageState({ path: ENTERPRISE_STORAGE_STATE });
    console.log(`Enterprise session saved: ${ENTERPRISE_STORAGE_STATE}`);
    return context;
}

async function captureFrames(context, enterpriseContext) {
    fs.rmSync(FRAMES_DIR, { recursive: true, force: true });
    fs.mkdirSync(FRAMES_DIR, { recursive: true });

    const page = await context.newPage();
    page.setDefaultTimeout(20_000);
    const enterprisePage = enterpriseContext ? await enterpriseContext.newPage() : null;
    if (enterprisePage) enterprisePage.setDefaultTimeout(20_000);

    let frame = 0;
    const skipped = [];
    const narration = [];

    for (const item of PAGES) {
        const activePage = (item.account === 'enterprise' && enterprisePage) ? enterprisePage : page;
        if (item.account === 'enterprise' && !enterprisePage) {
            console.warn(`  SKIP  ${item.path}  (no enterprise session available)`);
            skipped.push({ ...item, status: 'no-session' });
            continue;
        }
        try {
            const response = await activePage.goto(`${BASE_URL}${item.path}`, { waitUntil: 'domcontentloaded' });
            await activePage.waitForTimeout(1200); // let charts/Alpine/Chart.js settle

            const status = response ? response.status() : 0;
            const currentUrl = activePage.url();
            const bodyText = await activePage.locator('body').innerText().catch(() => '');
            const looksBroken = status >= 400
                || currentUrl.includes('/login')
                || bodyText.includes('Whitelabel Error Page')
                || bodyText.includes('There was an unexpected error');

            if (looksBroken) {
                console.warn(`  SKIP  ${item.path}  (status=${status})`);
                skipped.push({ ...item, status });
                continue;
            }

            if (item.account === 'enterprise') {
                // The E2E admin account also carries ADMIN — hide the
                // Admin-only nav entry so the frame still reads as a
                // customer (ENTERPRISE subscriber) view, same pattern as
                // e2e/capture-roi-watch.js.
                await activePage.evaluate(() => {
                    document.querySelectorAll('button').forEach((btn) => {
                        if (btn.textContent.includes('Admin')) {
                            const group = btn.closest('.nav-group-right') || btn.parentElement;
                            if (group) group.style.display = 'none';
                        }
                    });
                });
            }

            await activePage.evaluate(({ title, detail }) => {
                const bar = document.createElement('div');
                Object.assign(bar.style, {
                    position: 'fixed', left: '0', right: '0', bottom: '0',
                    background: 'rgba(15,23,42,0.90)', color: '#fff',
                    padding: '14px 28px 16px', zIndex: 2147483647,
                    font: '400 24px -apple-system, Segoe UI, sans-serif', lineHeight: '1.35',
                });
                const h = document.createElement('div');
                h.textContent = title;
                Object.assign(h.style, { font: '700 28px -apple-system, Segoe UI, sans-serif', color: '#7dd3fc', marginBottom: '4px' });
                const d = document.createElement('div');
                d.textContent = detail;
                bar.appendChild(h); bar.appendChild(d);
                document.body.appendChild(bar);
            }, { title: `${item.group} — ${(CAPTIONS[item.path] || [item.label, ''])[0]}`, detail: (CAPTIONS[item.path] || [item.label, ''])[1] });

            narration.push({ n: frame + 1, group: item.group, title: (CAPTIONS[item.path] || [item.label, ''])[0], path: item.path, text: (CAPTIONS[item.path] || [item.label, ''])[1] });
            frame += 1;
            const file = path.join(FRAMES_DIR, `${String(frame).padStart(3, '0')}-${slugify(item.label)}.png`);
            await activePage.screenshot({ path: file, fullPage: false });
            console.log(`  OK    ${item.path}  -> ${path.basename(file)}`);
        } catch (err) {
            console.warn(`  SKIP  ${item.path}  (${err.message.split('\n')[0]})`);
            skipped.push({ ...item, status: 'error' });
        }
    }

    await page.close();
    if (enterprisePage) await enterprisePage.close();
    fs.mkdirSync(OUTPUT_DIR, { recursive: true });
    // narration.generated.txt is rewritten on every capture. narration.txt is the
    // hand-editable copy used by tools/add_voice.py; it is only created if missing,
    // so a re-capture never overwrites your edits.
    const narrationText = narration.map((n) => `Slide ${n.n} - ${n.group}: ${n.title}  (${n.path})\n${n.text}\n`).join('\n');
    fs.writeFileSync(path.join(OUTPUT_DIR, 'narration.generated.txt'), narrationText);
    const editablePath = path.join(OUTPUT_DIR, 'narration.txt');
    if (!fs.existsSync(editablePath)) fs.writeFileSync(editablePath, narrationText);
    return { captured: frame, total: PAGES.length, skipped };
}

function buildVideo() {
    fs.mkdirSync(OUTPUT_DIR, { recursive: true });
    try {
        execFileSync('ffmpeg', ['-version'], { stdio: 'ignore' });
    } catch (_) {
        console.log('\nffmpeg not found on PATH — skipping video assembly.');
        console.log('Install it (e.g. `winget install ffmpeg` or `choco install ffmpeg`), then run:');
        console.log(`  ffmpeg -y -framerate 1/${SLIDE_SECONDS} -i "${FRAMES_DIR}\\%03d-*.png" -vf "scale=1920:1080,format=yuv420p" -r 30 "${OUTPUT_FILE}"`);
        console.log('(ffmpeg\'s %03d pattern needs a plain numeric glob — see note below the summary.)');
        return false;
    }

    // ffmpeg's image2 demuxer needs a strict numeric pattern, not a glob with
    // the label suffix, so build a concat list instead — works with any filenames.
    const files = fs.readdirSync(FRAMES_DIR).filter((f) => f.endsWith('.png')).sort();
    const listPath = path.join(FRAMES_DIR, 'concat-list.txt');
    const lines = files.map((f) => `file '${path.join(FRAMES_DIR, f).replace(/'/g, "'\\''")}'\nduration ${SLIDE_SECONDS}`);
    // ffmpeg concat demuxer requires the last file listed twice (duration of last entry is otherwise ignored)
    if (files.length > 0) lines.push(`file '${path.join(FRAMES_DIR, files[files.length - 1]).replace(/'/g, "'\\''")}'`);
    fs.writeFileSync(listPath, lines.join('\n'));

    console.log('\nAssembling MP4 with ffmpeg...');
    execFileSync('ffmpeg', [
        '-y', '-f', 'concat', '-safe', '0', '-i', listPath,
        '-vf', 'scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2,format=yuv420p',
        '-r', '30', OUTPUT_FILE,
    ], { stdio: 'inherit' });

    console.log(`\nSlideshow written to: ${OUTPUT_FILE}`);
    return true;
}

(async () => {
    // SKIP_CAPTURE=1 re-encodes the video from already-captured frames
    // (e.g. after changing SLIDE_SECONDS) without re-scraping every page.
    if (process.env.SKIP_CAPTURE) {
        console.log('SKIP_CAPTURE set — re-encoding existing frames only.\n');
        buildVideo();
        return;
    }

    console.log(`Base URL: ${BASE_URL}`);
    console.log(`Pages to capture: ${PAGES.length}\n`);

    const browser = await chromium.launch();
    const context = await ensureLoggedIn(browser);
    const enterpriseContext = await ensureEnterpriseLoggedIn(browser);

    const result = await captureFrames(context, enterpriseContext);
    await browser.close();

    console.log(`\nCaptured ${result.captured}/${result.total} pages.`);
    if (result.skipped.length > 0) {
        console.log('Skipped:');
        for (const s of result.skipped) console.log(`  - ${s.path} (${s.status})`);
    }

    buildVideo();
})().catch((err) => {
    console.error('\nslideshow.js failed:', err.message);
    process.exit(1);
});
