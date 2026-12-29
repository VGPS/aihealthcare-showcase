/**
 * Tier tour: for every nav page captures (1) the menu with the item highlighted, then
 * (2) the page as a FREE account sees it and (3) as a SUBSCRIBER (or Enterprise) sees it,
 * each with a tier badge burned into the caption. Public pages and pages open to every
 * signed-in tier get just the menu slide and one page slide.
 *
 * Output: frames-tier/NNN-<slug>-<view>.png and output/narration-tier.txt (same block
 * format as narration.txt, so tools/add_voice.py --frames frames-tier --narration ... works).
 * Also writes output/tier-check-report.txt listing any page whose real Free behaviour
 * disagrees with the tier map below (a map error must be fixed, not shipped).
 *
 * Accounts (from .env): SLIDESHOW_EMAIL/PASSWORD (subscriber), SLIDESHOW_FREE_EMAIL/PASSWORD (free),
 * E2E_ADMIN_EMAIL/PASSWORD (enterprise-tier; admin nav hidden). Sessions are fresh each run.
 *
 * Usage: BASE_URL=https://app.bigskylabs.ai node tier-tour.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-28
 */
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
try { require('dotenv').config(); } catch (_) {}

const BASE_URL = process.env.BASE_URL || 'http://localhost:8080';
const FRAMES_DIR = path.join(__dirname, 'frames-tier');
const OUTPUT_DIR = process.env.OUTPUT_DIR || path.join(__dirname, 'output');

// Reuse the per-page descriptions already written for the original tour.
const src = fs.readFileSync(path.join(__dirname, 'slideshow.js'), 'utf8');
const capBlock = src.slice(src.indexOf('const CAPTIONS = {'), src.indexOf('const PAGES = ['));
// eslint-disable-next-line no-new-func
const CAPTIONS = new Function(capBlock.replace('const CAPTIONS =', 'var CAPTIONS =') + '; return CAPTIONS;')();

const TIERS = {
  P: { badge: 'PUBLIC — no login needed', color: '#16a34a',
       menu: 'This page is public. No login is needed.' },
  A: { badge: 'ALL SIGNED-IN TIERS', color: '#0d9488',
       menu: 'Available to every signed-in account, including Free.' },
  L: { badge: 'FREE: LIMITED  ·  SUBSCRIBER+: FULL', color: '#d97706',
       menu: 'Free accounts get a limited view. Subscribers and above get the full page.' },
  S: { badge: 'SUBSCRIBER AND ABOVE', color: '#2563eb',
       menu: 'Subscriber and above. Free accounts are sent to the Pricing page.' },
  E: { badge: 'ENTERPRISE ONLY', color: '#7c3aed',
       menu: 'Enterprise accounts only.' },
};
const VIEW_CHIP = {
  free: { text: 'FREE ACCOUNT VIEW', color: '#d97706' },
  paid: { text: 'SUBSCRIBER VIEW', color: '#2563eb' },
  ent:  { text: 'ENTERPRISE VIEW', color: '#7c3aed' },
  any:  { text: '', color: '' },
};

// group = nav dropdown label (null = standalone nav link). menu:false = not in nav.
// free = what Free sees (overrides the default sentence).
const PAGES = [
  { group: 'Enterprise', label: 'Data Console', path: '/enterprise/data', t: 'E' },
  { group: null, label: 'Dashboard', path: '/dashboard', t: 'L',
    free: 'A Free account sees headlines and trending topics. Watchlist alerts and personalised items are for Subscribers.' },

  { group: 'Content', label: 'Claim Tracker', path: '/dashboard/claims', t: 'L',
    free: 'A Free account sees only the 5 most recent claims. Filters and CSV export need a Subscriber account.' },
  { group: 'Content', label: 'Claims Methodology', path: '/claims/methodology', t: 'P' },
  { group: 'Content', label: 'Deal Signals', path: '/dashboard/deals', t: 'L',
    free: 'A Free account sees the 10 most recent deal signals with no paging. Subscribers get paging and the cross-referenced detail pages.' },
  { group: 'Content', label: 'Market Digest', path: '/dashboard/market', t: 'L',
    free: 'A Free account sees only the top 3 ranked entries of each digest. Subscribers see them all.' },
  { group: 'Content', label: 'Market Enrichment', path: '/dashboard/market/enrichment', t: 'L',
    free: 'A Free account sees 3 of the 97 regulatory trackers, with an upgrade link for the rest.' },
  { group: 'Content', label: 'Market History', path: '/dashboard/market/history', t: 'L',
    free: 'A Free account sees the 7 most recent digests. The full archive is for Subscribers.' },
  { group: 'Content', label: 'News Listing', path: '/dashboard/news', t: 'L',
    free: 'A Free account sees articles from the last 7 days; Subscribers see the full archive.' },
  { group: 'Content', label: 'FDA AI Devices', path: '/fda-ai', t: 'S' },
  { group: 'Content', label: 'Registry Feeds', path: '/feeds', t: 'S' },
  { group: 'Content', label: 'ROI Watch', path: '/dashboard/roi', t: 'L',
    free: 'A Free account sees the top 5 of 10 companies. Full ROI Watch access is for Subscribers.' },
  { group: 'Content', label: 'Trend History', path: '/dashboard/trends/history', t: 'L',
    free: 'A Free account sees the last 4 snapshots. The full history is for Subscribers.' },
  { group: 'Content', label: 'Trends', path: '/dashboard/trends', t: 'L',
    free: 'A Free account sees the top 5 rising topics. Subscribers see the full list.' },

  { group: 'Research', label: 'AI Search', path: '/research/ai-search', t: 'L',
    free: 'A Free account sees an upgrade banner instead of the search box.' },
  { group: 'Research', label: 'Find Articles', path: '/dashboard/search', t: 'L',
    free: 'A Free account can search the last 7 days; Subscribers search the full archive.' },
  { group: 'Research', label: 'Framework Analysis', path: '/dashboard/frameworks', t: 'L',
    free: 'A Free account can open the comparison page, which the app marks as an Enterprise feature. Company detail pages need a paid account.' },
  { group: 'Research', label: 'Intel Reports', path: '/research/intel', t: 'L',
    free: 'A Free account sees a Subscriber Feature notice with a View Plans button instead of the report form.' },
  { group: 'Research', label: 'Research Runs', path: '/research/runs', t: 'A' },
  { group: 'Research', label: 'Vendor Compare', path: '/research/vendors', t: 'A' },

  { group: 'Legal', label: 'Legal Timeline', path: '/dashboard/legal', t: 'L',
    free: 'A Free account sees the last 30 days of events. Full archive access is for Subscribers.' },
  { group: 'Legal', label: 'Legal Trends', path: '/dashboard/legal/trends', t: 'L',
    free: 'A Free account sees the top 3 rising legal trends. Subscribers see the full list.' },
  { group: 'Legal', label: 'Regulatory', path: '/dashboard/regulatory', t: 'L',
    free: 'A Free account sees the 5 most recent events. Full monitoring with watchlist alerts is for Subscribers.' },
  { group: 'Legal', label: 'Legislation', path: '/legislation', t: 'L',
    free: 'A Free account can open up to five law detail pages; Subscribers have no limit.' },
  { group: 'Legal', label: 'Liability Registry', path: '/liability', t: 'P' },
  { group: 'Legal', label: 'Workforce Displacement', path: '/workforce-displacement', t: 'P' },
  { group: null, label: 'Payer Litigation', path: '/payer-litigation', t: 'P', menu: false },

  { group: 'Reference', label: 'Clinical Trials', path: '/dashboard/clinical-trials', t: 'L',
    free: 'A Free account sees 5 trials. Subscribers see the full list.' },
  { group: 'Reference', label: 'Companies', path: '/dashboard/companies', t: 'A' },
  { group: 'Reference', label: 'Company Directory', path: '/directory', t: 'P' },
  { group: null, label: 'Company Profile', path: '/directory/oracle-health', t: 'P', menu: false },
  { group: 'Reference', label: 'Relationships', path: '/dashboard/relationships', t: 'A' },
  { group: 'Reference', label: 'Sentiment & Risk', path: '/dashboard/risk', t: 'L',
    free: 'A Free account sees the company sentiment scores. Article-level detail pages are for Subscribers.' },
  { group: 'Reference', label: 'Wiki', path: '/wiki', t: 'P' },
  { group: null, label: 'Wiki Page', path: '/wiki/community-health-network-oracle-health-digital-chief', t: 'L',
    free: 'A Free account reads the page summary. A lock then asks them to subscribe for the full wiki analysis.', menu: false },

  { group: 'Account', label: 'Social Posts', path: '/dashboard/social', t: 'L',
    free: 'A Free account sees a Subscriber Feature notice instead of the post generator.' },
  { group: 'Account', label: 'Post Drafts', path: '/dashboard/social/drafts', t: 'L',
    free: 'A Free account sees a Subscriber Feature notice. Saved drafts are for Subscribers.' },
  { group: 'Account', label: 'Weekly Roundup', path: '/dashboard/weekly-roundup', t: 'P' },
  { group: 'Account', label: 'Profile', path: '/profile', t: 'A' },
  { group: 'Account', label: 'Developer', path: '/developer', t: 'P' },
  { group: 'Account', label: 'Watchlist', path: '/watchlist', t: 'S' },
  { group: 'Account', label: 'Notes', path: '/notes', t: 'S' },
  { group: 'Account', label: 'Webhooks', path: '/settings/webhooks', t: 'A' },
  { group: 'Account', label: 'Pricing', path: '/pricing', t: 'P' },
  { group: 'Account', label: 'About', path: '/about', t: 'P' },
];

const slug = (s) => s.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/(^-|-$)/g, '');
const clean = (s) => s.replace(/&/g, 'and');

async function login(browser, email, password, name) {
  if (!email || !password) { console.warn(`  ${name}: credentials missing`); return null; }
  const ctx = await browser.newContext({ viewport: { width: 1920, height: 1080 } });
  const p = await ctx.newPage();
  await p.goto(`${BASE_URL}/login`);
  await p.fill('input[name="username"]', email);
  await p.fill('input[name="password"]', password);
  await p.click('button[type="submit"]');
  await p.waitForURL((u) => !u.pathname.startsWith('/login'), { timeout: 15000 });
  await p.close();
  console.log(`  logged in: ${name}`);
  return ctx;
}

async function caption(page, tierKey, view, title, detail) {
  const t = TIERS[tierKey];
  const chip = VIEW_CHIP[view];
  await page.evaluate(({ badge, color, chipText, chipColor, title, detail }) => {
    document.getElementById('__cap')?.remove();
    const bar = document.createElement('div');
    bar.id = '__cap';
    Object.assign(bar.style, { position: 'fixed', left: '0', right: '0', bottom: '0', background: 'rgba(15,23,42,0.92)',
      color: '#fff', padding: '12px 28px 14px', zIndex: 2147483647, font: '400 23px -apple-system, Segoe UI, sans-serif', lineHeight: '1.35' });
    const row = document.createElement('div');
    Object.assign(row.style, { display: 'flex', alignItems: 'center', gap: '12px', marginBottom: '4px' });
    const mk = (txt, bg) => { const s = document.createElement('span'); s.textContent = txt;
      Object.assign(s.style, { background: bg, color: '#fff', font: '700 18px -apple-system, Segoe UI, sans-serif',
        padding: '3px 12px', borderRadius: '999px', letterSpacing: '0.04em' }); return s; };
    const h = document.createElement('span'); h.textContent = title;
    Object.assign(h.style, { font: '700 28px -apple-system, Segoe UI, sans-serif', color: '#7dd3fc' });
    row.appendChild(h); row.appendChild(mk(badge, color));
    if (chipText) row.appendChild(mk(chipText, chipColor));
    const d = document.createElement('div'); d.textContent = detail;
    bar.appendChild(row); bar.appendChild(d); document.body.appendChild(bar);
  }, { badge: t.badge, color: t.color, chipText: chip.text, chipColor: chip.color, title, detail });
}

async function hideAdminNav(page) {
  await page.evaluate(() => {
    document.querySelectorAll('button').forEach((b) => {
      if (b.textContent.includes('Admin')) { const g = b.closest('.nav-group-right') || b.parentElement; if (g) g.style.display = 'none'; }
    });
  });
}

(async () => {
  fs.rmSync(FRAMES_DIR, { recursive: true, force: true });
  fs.mkdirSync(FRAMES_DIR, { recursive: true });
  fs.mkdirSync(OUTPUT_DIR, { recursive: true });
  const browser = await chromium.launch();
  const sub = await login(browser, process.env.SLIDESHOW_EMAIL, process.env.SLIDESHOW_PASSWORD, 'subscriber');
  const free = await login(browser, process.env.SLIDESHOW_FREE_EMAIL, process.env.SLIDESHOW_FREE_PASSWORD, 'free');
  const ent = await login(browser, process.env.E2E_ADMIN_EMAIL, process.env.E2E_ADMIN_PASSWORD, 'enterprise');
  if (!sub || !free) throw new Error('subscriber and free logins are required');
  const subP = await sub.newPage(); const freeP = await free.newPage(); const entP = ent ? await ent.newPage() : null;
  [subP, freeP, entP].forEach((p) => p && p.setDefaultTimeout(20000));

  let n = 0; const narration = []; const report = []; const skipped = [];
  const save = async (page, label, view, group, title, text, p) => {
    n += 1;
    const file = path.join(FRAMES_DIR, `${String(n).padStart(3, '0')}-${slug(label)}-${view}.png`);
    await page.screenshot({ path: file, fullPage: false });
    narration.push(`Slide ${n} - ${group || 'Page'}: ${clean(title)}  (${p})\n${text}\n`);
    console.log(`  OK ${n} ${p} ${view}`);
  };

  for (const item of PAGES) {
    const T = TIERS[item.t];
    const desc = (CAPTIONS[item.path] || [item.label, ''])[1];
    const menuAcct = item.t === 'E' ? entP : subP;
    if (!menuAcct) { skipped.push(item.path + ' (no enterprise login)'); continue; }
    const where = item.group ? `${item.group} ▸ ${item.label}` : item.label;
    try {
      // 1. menu slide
      if (item.menu !== false) {
        await menuAcct.goto(`${BASE_URL}/dashboard`, { waitUntil: 'domcontentloaded' });
        await menuAcct.waitForTimeout(800);
        if (item.t === 'E') await hideAdminNav(menuAcct);
        if (item.group) {
          const btn = menuAcct.locator('button.nav-group-btn', { hasText: item.group }).first();
          await btn.hover(); await menuAcct.waitForTimeout(400);
        }
        const link = menuAcct.locator(`nav a[href$="${item.path}"]`).first();
        if (await link.count()) {
          await link.hover();
          await link.evaluate((el) => { el.style.outline = '3px solid #facc15'; el.style.outlineOffset = '2px'; el.style.background = 'rgba(250,204,21,0.25)'; });
        }
        await caption(menuAcct, item.t, 'any', `Menu: ${where}`, `Click ${item.label}. ${T.menu}`);
        await save(menuAcct, item.label, 'menu', item.group, `Menu - ${where}`,
          `From the ${item.group ? item.group + ' menu' : 'top menu'}, choose ${clean(item.label)}. ${T.menu}`, item.path);
      }
      // 2. Free view (limited and subscriber-only pages)
      if (item.t === 'L' || item.t === 'S') {
        const resp = await freeP.goto(`${BASE_URL}${item.path}`, { waitUntil: 'domcontentloaded' });
        await freeP.waitForTimeout(1200);
        const landed = new URL(freeP.url()).pathname;
        const redirected = landed !== item.path;
        const txt = (await freeP.locator('body').innerText().catch(() => '')).toLowerCase();
        const upgradeShown = /upgrade|subscribe to|subscriber|view plans/.test(txt);
        if (item.t === 'S' && !redirected && !upgradeShown) report.push(`MISMATCH ${item.path}: mapped S but Free saw the page without redirect/upgrade text`);
        if (item.t === 'L' && redirected) report.push(`NOTE ${item.path}: mapped L but Free was redirected to ${landed}`);
        if (item.t === 'L' && !redirected && !upgradeShown) report.push(`CHECK ${item.path}: mapped L, Free view shows no upgrade/subscriber text; confirm it is really limited`);
        report.push(`${item.path}: free status=${resp ? resp.status() : 0} landed=${landed} upgradeText=${upgradeShown}`);
        let ftext = item.free || (item.t === 'S'
          ? 'A Free account cannot open this page and is sent to the Pricing page.'
          : 'A Free account sees a limited or teaser version of this page, with an upgrade prompt.');
        if (item.t === 'S' && redirected) ftext = `A Free account cannot open this page and is sent to ${landed === '/pricing' ? 'the Pricing page' : landed}.`;
        await caption(freeP, item.t, 'free', `${where}`, ftext);
        await save(freeP, item.label, 'free', item.group, `${item.label} - Free view`, `Free account view. ${ftext}`, item.path);
      }
      // 3. paid / public / any view
      const acct = item.t === 'E' ? entP : subP;
      const r = await acct.goto(`${BASE_URL}${item.path}`, { waitUntil: 'domcontentloaded' });
      await acct.waitForTimeout(1500);
      const body = await acct.locator('body').innerText().catch(() => '');
      if ((r && r.status() >= 400) || acct.url().includes('/login') || body.includes('Whitelabel Error Page')) {
        skipped.push(`${item.path} (status ${r ? r.status() : 0})`); n = n; continue;
      }
      if (item.t === 'E') await hideAdminNav(acct);
      const view = item.t === 'L' || item.t === 'S' ? 'paid' : item.t === 'E' ? 'ent' : 'any';
      await caption(acct, item.t, view, where, desc);
      const lead = view === 'paid' ? 'Subscriber view. ' : view === 'ent' ? 'Enterprise view. ' : '';
      await save(acct, item.label, view, item.group, `${item.label}${view === 'paid' ? ' - Subscriber view' : ''}`, `${lead}${desc}`, item.path);
    } catch (e) {
      console.warn(`  SKIP ${item.path}: ${e.message.split('\n')[0]}`);
      skipped.push(`${item.path} (${e.message.split('\n')[0]})`);
    }
  }
  fs.writeFileSync(path.join(OUTPUT_DIR, 'narration-tier.txt'), narration.join('\n'));
  fs.writeFileSync(path.join(OUTPUT_DIR, 'tier-check-report.txt'), report.join('\n') + '\n\nSKIPPED:\n' + skipped.join('\n') + '\n');
  await browser.close();
  console.log(`\n${n} frames. Skipped: ${skipped.length}`);
})();
