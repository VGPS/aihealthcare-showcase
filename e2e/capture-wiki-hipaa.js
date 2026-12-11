/**
 * Captures the public wiki page on unauthorized AI agents / shadow AI in
 * healthcare (/wiki/unauthorized-ai-agents-healthcare-emerging-risk-2026)
 * for LinkedIn post + newsletter use. Public page, no login required.
 *
 * Outputs:
 *   linkedin-posts/shots/YYYY-MM-DD-hipaa-wiki-raw.png
 *     Full-page screenshot.
 *
 * Usage:
 *   node e2e/capture-wiki-hipaa.js
 *
 * @author  Bill Blackmon
 * @since   2026-12-11
 */

const { chromium } = require('@playwright/test');
const path = require('path');

const BASE_URL = process.env.BASE_URL || 'https://app.bigskylabs.ai';
const SLUG     = 'unauthorized-ai-agents-healthcare-emerging-risk-2026';
const TODAY    = new Date().toLocaleDateString('en-CA');

const SHOTS_DIR = path.resolve(__dirname, '../linkedin-posts/shots');

(async () => {
    const browser = await chromium.launch({ headless: true });
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    const page    = await context.newPage();

    console.log(`[Step 1] Wiki page: /wiki/${SLUG}`);
    await page.goto(`${BASE_URL}/wiki/${SLUG}`, { waitUntil: 'networkidle', timeout: 30_000 });
    await page.waitForTimeout(1000);

    const shotFile = path.join(SHOTS_DIR, `${TODAY}-hipaa-wiki-raw.png`);
    await page.screenshot({ path: shotFile, fullPage: false });
    console.log(`  Screenshot (viewport) -> ${path.basename(shotFile)}`);

    const fullShotFile = path.join(SHOTS_DIR, `${TODAY}-hipaa-wiki-fullpage.png`);
    await page.screenshot({ path: fullShotFile, fullPage: true });
    console.log(`  Screenshot (full page) -> ${path.basename(fullShotFile)}`);

    await browser.close();
    console.log('\n=== Done ===');
})();
