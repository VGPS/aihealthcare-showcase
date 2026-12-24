/**
 * Captures the public wiki page /wiki/general-purpose-llm-vs-fda-clinical-ai
 * for the 2026-12-24 "Reversal Watch correction" newsletter. Public page, no login
 * required; shows the page title, the "0 sources" badge and the AI-synthesis disclaimer.
 *
 * Outputs:
 *   linkedin-posts/shots/YYYY-MM-DD-wiki-fda-llm-raw.png  (viewport, uncropped)
 *
 * Usage:
 *   node e2e/capture-wiki-fda-llm.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-24
 */

const { chromium } = require('@playwright/test');
const path = require('path');

const BASE_URL = process.env.BASE_URL || 'https://app.bigskylabs.ai';
const SLUG     = 'general-purpose-llm-vs-fda-clinical-ai';
const TODAY    = new Date().toLocaleDateString('en-CA');

const SHOTS_DIR = path.resolve('C:/workspaces/MiscFiles/linkedin-posts/shots');

(async () => {
    const browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const page    = await context.newPage();

    console.log(`[Step 1] Wiki page: /wiki/${SLUG}`);
    await page.goto(`${BASE_URL}/wiki/${SLUG}`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1000);

    // Optional suffix (node e2e/capture-wiki-fda-llm.js corrected) so a re-run never overwrites an earlier capture.
    const suffix   = process.argv[2] || 'raw';
    const shotFile = path.join(SHOTS_DIR, `${TODAY}-wiki-fda-llm-${suffix}.png`);
    await page.screenshot({ path: shotFile, fullPage: false });
    console.log(`  Screenshot (viewport) -> ${path.basename(shotFile)}`);

    await browser.close();
    console.log('\n=== Done ===');
})();
